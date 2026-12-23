package com.komainu.moxia.vdm;

import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * Los canales R, G y B de una imagen OpenEXR, leídos sin bibliotecas. Vale lo que exportan Blender y ZBrush para un
 * VDM: por líneas, de 16 o 32 bits con decimales, sin comprimir o con RLE, ZIPS o ZIP. Lo demás (PIZ, DWA, teselas,
 * varias partes) se rechaza diciendo cómo guardarlo.
 *
 * <p>Lee bloque a bloque y va reduciendo: una imagen de 4096 × 4096 no pasa entera por la memoria. Todo lo que dice la
 * cabecera se comprueba antes de reservar nada, así que un archivo dañado solo da un {@link IOException}.</p>
 */
public record ExrImage(int width, int height, float[] red, float[] green, float[] blue) {
    public static final int MAX_SIDE = 4096;
    private static final int MAGIC = 0x01312F76;
    private static final int MAX_HEADER = 1 << 20;
    private static final int HALF = 1;
    private static final int FLOAT = 2;
    private static final String[] COMPRESSIONS = {"sin comprimir", "RLE", "ZIPS", "ZIP", "PIZ", "PXR24", "B44", "B44A",
            "DWAA", "DWAB"};
    /** Un número mayor no es un desplazamiento: es un archivo dañado. Es lo más que cabe en 16 bits. */
    private static final float LIMIT = 65_504.0F;

    /** Un canal de la cabecera: el orden de los datos es el de la lista. */
    private record Channel(String name, int type) {
        int bytes() {
            return type == HALF ? 2 : 4;
        }
    }

    /**
     * @param maxSide lado mayor de lo que se devuelve: una imagen más grande se reduce con la media de cada cuadro
     * @throws IOException con un mensaje para el jugador si no es un EXR de los que se leen o está dañado
     */
    public static ExrImage read(SeekableByteChannel file, int maxSide) throws IOException {
        try {
            return new Reader(file).read(maxSide);
        } catch (EOFException exception) {
            throw new IOException("el EXR está cortado", exception);
        }
    }

    private static final class Reader {
        private final SeekableByteChannel file;
        private final List<Channel> channels = new ArrayList<>();
        private int compression = -1;
        private int left;
        private int top;
        private int width;
        private int height;

        Reader(SeekableByteChannel file) {
            this.file = file;
        }

        ExrImage read(int maxSide) throws IOException {
            header();
            int[] wanted = wanted();
            int linesPerBlock = compression == 3 ? 16 : 1;
            int rowBytes = 0;
            for (Channel channel : channels) {
                rowBytes += channel.bytes() * width;
            }
            int blocks = (height + linesPerBlock - 1) / linesPerBlock;
            ByteBuffer offsets = bytes(blocks * 8);
            int factor = Math.max(1, (Math.max(width, height) + maxSide - 1) / maxSide);
            int outWidth = (width + factor - 1) / factor;
            int outHeight = (height + factor - 1) / factor;
            float[][] sums = new float[3][outWidth * outHeight];
            boolean[] seen = new boolean[blocks];
            byte[] unpacked = new byte[rowBytes * linesPerBlock];
            byte[] scratch = new byte[unpacked.length];
            for (int block = 0; block < blocks; block++) {
                long offset = offsets.getLong();
                if (offset <= 0 || offset >= file.size()) {
                    throw new EOFException();
                }
                file.position(offset);
                ByteBuffer head = bytes(8);
                long line = (long) head.getInt() - top;
                int size = head.getInt();
                if (line < 0 || line >= height || line % linesPerBlock != 0) {
                    throw new IOException("el EXR está dañado (línea fuera de la imagen)");
                }
                int lines = (int) Math.min(linesPerBlock, height - line);
                int expected = lines * rowBytes;
                if (size < 0 || size > expected + 1024) {
                    throw new IOException("el EXR está dañado (bloque de tamaño imposible)");
                }
                if (seen[(int) line / linesPerBlock]) {
                    throw new IOException("el EXR está dañado (línea repetida)");
                }
                seen[(int) line / linesPerBlock] = true;
                unpack(bytes(size).array(), size, unpacked, scratch, expected);
                accumulate(unpacked, (int) line, lines, wanted, factor, outWidth, sums);
            }
            average(sums, factor, outWidth, outHeight);
            return new ExrImage(outWidth, outHeight, sums[0], sums[1], sums[2]);
        }

        // ------------------------------------------------------------------------------------------ Cabecera

        private void header() throws IOException {
            ByteBuffer start;
            try {
                file.position(0);
                start = bytes(8);
            } catch (EOFException exception) {
                throw new IOException("no es un EXR", exception);
            }
            if (start.getInt() != MAGIC) {
                throw new IOException("no es un EXR");
            }
            int version = start.getInt();
            if ((version & 0x200) != 0) {
                throw new IOException("es un EXR por teselas; guárdalo por líneas (en Blender, «OpenEXR» normal)");
            }
            if ((version & 0x1800) != 0) {
                throw new IOException("es un EXR de varias partes; guárdalo como «OpenEXR» normal, no multicapa");
            }
            ByteBuffer header = headerBytes();
            boolean window = false;
            while (true) {
                String name = text(header);
                if (name.isEmpty()) {
                    break;
                }
                text(header);
                int size = need(header, 4).getInt();
                if (size < 0) {
                    throw new IOException("el EXR está dañado (cabecera)");
                }
                ByteBuffer value = need(header, size).slice(header.position(), size).order(ByteOrder.LITTLE_ENDIAN);
                switch (name) {
                    case "channels" -> channels(value);
                    case "compression" -> compression = need(value, 1).get() & 0xFF;
                    case "dataWindow" -> {
                        window(need(value, 16));
                        window = true;
                    }
                    default -> {
                    }
                }
                header.position(header.position() + size);
            }
            if (!window || compression < 0 || channels.isEmpty()) {
                throw new IOException("el EXR está dañado (le falta la cabecera)");
            }
            if (compression > 3) {
                throw new IOException("está comprimido con " + (compression < COMPRESSIONS.length
                        ? COMPRESSIONS[compression] : "un método desconocido")
                        + "; guárdalo con ZIP (en Blender: OpenEXR, códec ZIP)");
            }
            file.position(8L + header.position());
        }

        /** Lo que haya hasta el final o hasta un tope: la cabecera acaba antes. */
        private ByteBuffer headerBytes() throws IOException {
            int size = (int) Math.min(MAX_HEADER, file.size() - 8);
            return bytes(size);
        }

        private void window(ByteBuffer value) throws IOException {
            left = value.getInt();
            top = value.getInt();
            long right = value.getInt();
            long bottom = value.getInt();
            long wide = right - left + 1;
            long high = bottom - top + 1;
            if (wide < 1 || high < 1) {
                throw new IOException("el EXR está dañado (tamaño imposible)");
            }
            if (wide > MAX_SIDE || high > MAX_SIDE) {
                throw new IOException("mide " + wide + " × " + high + "; el máximo es " + MAX_SIDE + " × "
                        + MAX_SIDE);
            }
            width = (int) wide;
            height = (int) high;
        }

        private void channels(ByteBuffer value) throws IOException {
            channels.clear();
            while (true) {
                String name = text(value);
                if (name.isEmpty()) {
                    return;
                }
                need(value, 16);
                int type = value.getInt();
                value.getInt();
                int stepX = value.getInt();
                int stepY = value.getInt();
                if (type < 0 || type > FLOAT || channels.size() >= 256) {
                    throw new IOException("el EXR está dañado (canales)");
                }
                if (stepX != 1 || stepY != 1) {
                    throw new IOException("tiene canales a media resolución; guárdalo como RGB");
                }
                channels.add(new Channel(name, type));
            }
        }

        /** Qué canal de la lista es cada uno de los tres: {@code R}, o el primero que acabe en {@code .R}. */
        private int[] wanted() throws IOException {
            String[] letters = {"R", "G", "B"};
            int[] found = {-1, -1, -1};
            String layer = null;
            for (Channel channel : channels) {
                if (channel.name.equals("R")) {
                    layer = "";
                    break;
                }
                if (layer == null && channel.name.endsWith(".R")) {
                    layer = channel.name.substring(0, channel.name.length() - 1);
                }
            }
            for (int index = 0; layer != null && index < channels.size(); index++) {
                for (int letter = 0; letter < 3; letter++) {
                    if (channels.get(index).name.equals(layer + letters[letter])
                            && channels.get(index).type != 0) {
                        found[letter] = index;
                    }
                }
            }
            if (found[0] < 0 || found[1] < 0 || found[2] < 0) {
                throw new IOException("no tiene los canales R, G y B con decimales (un VDM guarda en ellos hacia dónde"
                        + " se mueve cada punto)");
            }
            return found;
        }

        // ------------------------------------------------------------------------------------------ Píxeles

        private void unpack(byte[] packed, int size, byte[] out, byte[] scratch, int expected) throws IOException {
            if (compression == 0 || size == expected) {
                if (size != expected) {
                    throw new IOException("el EXR está dañado (bloque incompleto)");
                }
                System.arraycopy(packed, 0, out, 0, expected);
                return;
            }
            if (compression == 1) {
                runs(packed, size, scratch, expected);
            } else {
                inflate(packed, size, scratch, expected);
            }
            // Deshacer la diferencia con el byte anterior y volver a intercalar las dos mitades.
            for (int index = 1; index < expected; index++) {
                scratch[index] = (byte) (scratch[index - 1] + scratch[index] - 128);
            }
            int half = (expected + 1) / 2;
            for (int index = 0; index < expected; index++) {
                out[index] = scratch[(index & 1) == 0 ? index >> 1 : half + (index >> 1)];
            }
        }

        private static void inflate(byte[] packed, int size, byte[] out, int expected) throws IOException {
            Inflater inflater = new Inflater();
            try {
                inflater.setInput(packed, 0, size);
                int done = 0;
                while (done < expected) {
                    int count = inflater.inflate(out, done, expected - done);
                    if (count == 0) {
                        throw new IOException("el EXR está dañado (bloque ZIP incompleto)");
                    }
                    done += count;
                }
            } catch (DataFormatException exception) {
                throw new IOException("el EXR está dañado (bloque ZIP)", exception);
            } finally {
                inflater.end();
            }
        }

        private static void runs(byte[] packed, int size, byte[] out, int expected) throws IOException {
            int done = 0;
            int index = 0;
            while (index < size) {
                int count = packed[index++];
                int length = count < 0 ? -count : count + 1;
                int needed = count < 0 ? length : 1;
                if (done + length > expected || index + needed > size) {
                    throw new IOException("el EXR está dañado (bloque RLE)");
                }
                for (int step = 0; step < length; step++) {
                    out[done++] = packed[count < 0 ? index + step : index];
                }
                index += needed;
            }
            if (done != expected) {
                throw new IOException("el EXR está dañado (bloque RLE incompleto)");
            }
        }

        private void accumulate(byte[] data, int line, int lines, int[] wanted, int factor, int outWidth,
                                float[][] sums) {
            ByteBuffer values = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
            int position = 0;
            for (int row = 0; row < lines; row++) {
                int target = (line + row) / factor * outWidth;
                for (int index = 0; index < channels.size(); index++) {
                    Channel channel = channels.get(index);
                    int bytes = channel.bytes();
                    for (int component = 0; component < 3; component++) {
                        if (wanted[component] != index) {
                            continue;
                        }
                        float[] sum = sums[component];
                        for (int x = 0; x < width; x++) {
                            float value = channel.type == HALF
                                    ? Float.float16ToFloat(values.getShort(position + x * 2))
                                    : values.getFloat(position + x * 4);
                            if (Math.abs(value) <= LIMIT) {
                                sum[target + x / factor] += value;
                            }
                        }
                    }
                    position += bytes * width;
                }
            }
        }

        private void average(float[][] sums, int factor, int outWidth, int outHeight) {
            if (factor == 1) {
                return;
            }
            for (int y = 0; y < outHeight; y++) {
                int rows = Math.min(factor, height - y * factor);
                for (int x = 0; x < outWidth; x++) {
                    int count = rows * Math.min(factor, width - x * factor);
                    for (float[] sum : sums) {
                        sum[y * outWidth + x] /= count;
                    }
                }
            }
        }

        // ------------------------------------------------------------------------------------------ Bytes

        private ByteBuffer bytes(int size) throws IOException {
            if (size < 0 || size > file.size() - file.position()) {
                throw new EOFException();
            }
            ByteBuffer buffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
            while (buffer.hasRemaining()) {
                if (file.read(buffer) < 0) {
                    throw new EOFException();
                }
            }
            return buffer.flip();
        }

        private static ByteBuffer need(ByteBuffer buffer, int size) throws EOFException {
            if (buffer.remaining() < size) {
                throw new EOFException();
            }
            return buffer;
        }

        /** Texto acabado en cero (255 letras como mucho). */
        private static String text(ByteBuffer buffer) throws IOException {
            int start = buffer.position();
            for (int length = 0; length < 256; length++) {
                if (need(buffer, 1).get() == 0) {
                    return new String(buffer.array(), buffer.arrayOffset() + start, length,
                            StandardCharsets.ISO_8859_1);
                }
            }
            throw new IOException("el EXR está dañado (nombre sin fin)");
        }
    }
}

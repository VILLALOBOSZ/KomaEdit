package com.komainu.moxia.vdm;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** EXR de prueba: los de {@code src/test/resources/vdm} (hechos con la biblioteca oficial) y otros a mano. */
final class ExrFixtures {
    private ExrFixtures() {
    }

    static byte[] resource(String name) throws IOException {
        try (InputStream input = ExrFixtures.class.getResourceAsStream("/vdm/" + name)) {
            if (input == null) {
                throw new IOException("Falta el recurso " + name);
            }
            return input.readAllBytes();
        }
    }

    static ExrImage read(byte[] bytes, int maxSide) throws IOException {
        Path file = Files.createTempFile("komaedit", ".exr");
        try {
            Files.write(file, bytes);
            try (SeekableByteChannel channel = Files.newByteChannel(file)) {
                return ExrImage.read(channel, maxSide);
            }
        } finally {
            Files.delete(file);
        }
    }

    /** Un punto de la imagen: los tres canales. */
    interface Pixels {
        float at(int channel, int x, int y);
    }

    /** EXR de 32 bits sin comprimir, con la ventana de datos empezando en {@code (left, top)}. */
    static byte[] floats(int left, int top, int width, int height, Pixels pixels) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        integer(out, 0x01312F76);
        integer(out, 2);
        ByteArrayOutputStream channels = new ByteArrayOutputStream();
        for (String name : new String[]{"B", "G", "R"}) {
            text(channels, name);
            integer(channels, 2);
            integer(channels, 0);
            integer(channels, 1);
            integer(channels, 1);
        }
        channels.write(0);
        attribute(out, "channels", "chlist", channels.toByteArray());
        attribute(out, "compression", "compression", new byte[]{0});
        ByteArrayOutputStream window = new ByteArrayOutputStream();
        integer(window, left);
        integer(window, top);
        integer(window, left + width - 1);
        integer(window, top + height - 1);
        attribute(out, "dataWindow", "box2i", window.toByteArray());
        attribute(out, "displayWindow", "box2i", window.toByteArray());
        attribute(out, "lineOrder", "lineOrder", new byte[]{0});
        out.write(0);
        long first = out.size() + 8L * height;
        int row = width * 12;
        for (int y = 0; y < height; y++) {
            long offset = first + (long) y * (row + 8);
            integer(out, (int) offset);
            integer(out, (int) (offset >>> 32));
        }
        for (int y = 0; y < height; y++) {
            integer(out, top + y);
            integer(out, row);
            for (int channel = 2; channel >= 0; channel--) {
                for (int x = 0; x < width; x++) {
                    integer(out, Float.floatToRawIntBits(pixels.at(channel, x, y)));
                }
            }
        }
        return out.toByteArray();
    }

    /** Cambia un entero de 32 bits detrás del atributo {@code name} (a {@code skip} bytes del principio del valor). */
    static byte[] patch(byte[] exr, String name, int skip, int value) {
        byte[] result = exr.clone();
        byte[] key = (name + "\0").getBytes(StandardCharsets.US_ASCII);
        for (int start = 8; start < result.length - key.length; start++) {
            boolean found = true;
            for (int index = 0; index < key.length; index++) {
                found &= result[start + index] == key[index];
            }
            if (found) {
                int type = start + key.length;
                while (result[type] != 0) {
                    type++;
                }
                ByteBuffer.wrap(result).order(ByteOrder.LITTLE_ENDIAN).putInt(type + 1 + 4 + skip, value);
                return result;
            }
        }
        throw new IllegalArgumentException("No está el atributo " + name);
    }

    static InputStream stream(byte[] bytes) {
        return new ByteArrayInputStream(bytes);
    }

    private static void attribute(ByteArrayOutputStream out, String name, String type, byte[] value) {
        text(out, name);
        text(out, type);
        integer(out, value.length);
        out.writeBytes(value);
    }

    private static void text(ByteArrayOutputStream out, String value) {
        out.writeBytes(value.getBytes(StandardCharsets.US_ASCII));
        out.write(0);
    }

    private static void integer(ByteArrayOutputStream out, int value) {
        out.write(value);
        out.write(value >>> 8);
        out.write(value >>> 16);
        out.write(value >>> 24);
    }
}

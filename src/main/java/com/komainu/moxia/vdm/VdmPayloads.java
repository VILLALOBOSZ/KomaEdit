package com.komainu.moxia.vdm;

import com.komainu.moxia.KomaEditMod;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Los paquetes de los VDM del servidor para la galería del Studio: qué hay en su carpeta y cada uno en pequeño, del que
 * el cliente pinta la miniatura estampándolo como los de serie.
 */
public final class VdmPayloads {
    public static final int MAX_NAMES = 512;
    private static final int MAX_NAME = 64;

    private VdmPayloads() {
    }

    /** Del cliente: pide la lista (con el nombre vacío) o un VDM en pequeño. */
    public record VdmRequest(String name) implements CustomPayload {
        public static final Id<VdmRequest> ID = new Id<>(Identifier.of(KomaEditMod.MOD_ID, "vdm_request"));
        public static final PacketCodec<PacketByteBuf, VdmRequest> CODEC = PacketCodec.ofStatic(
                (buffer, request) -> buffer.writeString(request.name(), MAX_NAME),
                buffer -> new VdmRequest(buffer.readString(MAX_NAME)));

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Del servidor: los EXR de su carpeta. */
    public record VdmNames(List<VdmCatalog.Entry> entries) implements CustomPayload {
        public static final Id<VdmNames> ID = new Id<>(Identifier.of(KomaEditMod.MOD_ID, "vdm_names"));
        public static final PacketCodec<PacketByteBuf, VdmNames> CODEC = PacketCodec.ofStatic(
                VdmNames::write, VdmNames::read);

        public VdmNames {
            entries = List.copyOf(entries.subList(0, Math.min(entries.size(), MAX_NAMES)));
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }

        private static void write(PacketByteBuf buffer, VdmNames names) {
            buffer.writeVarInt(names.entries().size());
            for (VdmCatalog.Entry entry : names.entries()) {
                buffer.writeString(entry.name(), MAX_NAME);
                buffer.writeLong(entry.version());
            }
        }

        private static VdmNames read(PacketByteBuf buffer) {
            int size = buffer.readVarInt();
            if (size < 0 || size > MAX_NAMES) {
                throw new IllegalArgumentException("Lista de VDM no válida");
            }
            List<VdmCatalog.Entry> entries = new ArrayList<>(size);
            for (int index = 0; index < size; index++) {
                entries.add(new VdmCatalog.Entry(buffer.readString(MAX_NAME), buffer.readLong()));
            }
            return new VdmNames(entries);
        }
    }

    /**
     * Del servidor: un VDM en pequeño, o por qué no se puede leer.
     *
     * @param values derecha, arriba y fuera de cada punto, de {@code -MAX_REACH} a {@code MAX_REACH} en 16 bits
     */
    public record VdmPreview(String name, long version, String problem, int width, int height, short[] values)
            implements CustomPayload {
        public static final Id<VdmPreview> ID = new Id<>(Identifier.of(KomaEditMod.MOD_ID, "vdm_preview"));
        public static final PacketCodec<PacketByteBuf, VdmPreview> CODEC = PacketCodec.ofStatic(
                VdmPreview::write, VdmPreview::read);
        /** Lado mayor de la copia: el doble de los bloques de ancho que tiene en la miniatura. */
        private static final int SIDE = 40;
        private static final int MAX_PROBLEM = 256;

        static VdmPreview of(String name, long version, VdmMap map) {
            int width = Math.max(4, (int) Math.round(SIDE * map.halfWidth()));
            int height = Math.max(4, (int) Math.round(SIDE * map.halfHeight()));
            short[] values = new short[width * height * 3];
            double[] point = new double[3];
            for (int row = 0; row < height; row++) {
                double v = (1.0 - (row + 0.5) / height * 2.0) * map.halfHeight();
                for (int column = 0; column < width; column++) {
                    double u = ((column + 0.5) / width * 2.0 - 1.0) * map.halfWidth();
                    map.sample(u, v, 2.0 * map.halfWidth() / width, point);
                    for (int axis = 0; axis < 3; axis++) {
                        // Truncado, no redondeado: ningún punto puede pasar de MAX_REACH y encogerlo todo al llegar.
                        values[(row * width + column) * 3 + axis] = (short) Math.clamp(
                                (long) (point[axis] / VdmMap.MAX_REACH * Short.MAX_VALUE), -Short.MAX_VALUE,
                                Short.MAX_VALUE);
                    }
                }
            }
            return new VdmPreview(name, version, "", width, height, values);
        }

        static VdmPreview unreadable(String name, long version, String problem) {
            String text = problem == null || problem.isBlank() ? "no se puede leer" : problem;
            return new VdmPreview(name, version, text.substring(0, Math.min(text.length(), MAX_PROBLEM)), 0, 0,
                    new short[0]);
        }

        /** El VDM en pequeño, o {@code null} si no se pudo leer o no mueve nada. */
        public VdmMap map() {
            if (values.length == 0) {
                return null;
            }
            float[][] axes = new float[3][width * height];
            for (int index = 0; index < values.length; index++) {
                axes[index % 3][index / 3] = (float) (values[index] * VdmMap.MAX_REACH / Short.MAX_VALUE);
            }
            try {
                return VdmMap.of(name, width, height, axes[0], axes[1], axes[2]);
            } catch (IllegalArgumentException nothing) {
                return null;
            }
        }

        int bytes() {
            return values.length * 2 + 128;
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }

        private static void write(PacketByteBuf buffer, VdmPreview preview) {
            buffer.writeString(preview.name(), MAX_NAME);
            buffer.writeLong(preview.version());
            buffer.writeString(preview.problem(), MAX_PROBLEM);
            buffer.writeVarInt(preview.width());
            buffer.writeVarInt(preview.height());
            for (short value : preview.values()) {
                buffer.writeShort(value);
            }
        }

        private static VdmPreview read(PacketByteBuf buffer) {
            String name = buffer.readString(MAX_NAME);
            long version = buffer.readLong();
            String problem = buffer.readString(MAX_PROBLEM);
            int width = buffer.readVarInt();
            int height = buffer.readVarInt();
            if (width < 0 || height < 0 || width > SIDE || height > SIDE) {
                throw new IllegalArgumentException("Miniatura de VDM no válida");
            }
            short[] values = new short[width * height * 3];
            for (int index = 0; index < values.length; index++) {
                values[index] = buffer.readShort();
            }
            return new VdmPreview(name, version, problem, width, height, values);
        }
    }
}

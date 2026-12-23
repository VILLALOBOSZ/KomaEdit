package com.komainu.moxia.vdm;

import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VdmPayloadsTest {
    private static <T> T roundTrip(PacketCodec<PacketByteBuf, T> codec, T value) {
        PacketByteBuf buffer = new PacketByteBuf(Unpooled.buffer());
        codec.encode(buffer, value);
        T read = codec.decode(buffer);
        assertFalse(buffer.isReadable(), "no sobra nada");
        return read;
    }

    /** El VDM en pequeño que llega al Studio mueve los puntos casi igual que el entero. */
    @Test
    void theSmallCopyKeepsTheShape() {
        for (String name : VdmLibrary.names()) {
            VdmMap map = VdmLibrary.get(name);
            VdmPayloads.VdmPreview read = roundTrip(VdmPayloads.VdmPreview.CODEC,
                    VdmPayloads.VdmPreview.of(name, 77L, map));
            assertEquals(name, read.name());
            assertEquals(77L, read.version());
            assertEquals("", read.problem());
            VdmMap small = read.map();
            assertEquals(map.halfWidth(), small.halfWidth(), 0.05);
            double[] expected = new double[3];
            double[] actual = new double[3];
            double error = 0.0;
            int count = 0;
            for (double v = -0.9; v <= 0.9; v += 0.1) {
                for (double u = -0.9; u <= 0.9; u += 0.1) {
                    map.sample(u, v, 0.05, expected);
                    small.sample(u, v, 0.05, actual);
                    for (int axis = 0; axis < 3; axis++) {
                        error += Math.abs(expected[axis] - actual[axis]);
                        count++;
                    }
                }
            }
            assertTrue(error / count < 0.03, name + ": " + error / count);
        }
    }

    @Test
    void anUnreadableOneTravelsWithItsReason() {
        VdmPayloads.VdmPreview read = roundTrip(VdmPayloads.VdmPreview.CODEC,
                VdmPayloads.VdmPreview.unreadable("rota", 3L, "va comprimido con PIZ"));
        assertEquals("va comprimido con PIZ", read.problem());
        assertEquals(null, read.map());
    }

    @Test
    void theCatalogAndTheRequestTravel() {
        List<VdmCatalog.Entry> entries = List.of(new VdmCatalog.Entry("roca", 12L), new VdmCatalog.Entry("a-b_c", -3L));
        assertEquals(entries, roundTrip(VdmPayloads.VdmNames.CODEC, new VdmPayloads.VdmNames(entries)).entries());
        assertEquals("roca", roundTrip(VdmPayloads.VdmRequest.CODEC, new VdmPayloads.VdmRequest("roca")).name());
        List<VdmCatalog.Entry> many = new ArrayList<>();
        for (int index = 0; index < 2 * VdmPayloads.MAX_NAMES; index++) {
            many.add(new VdmCatalog.Entry("r" + index, index));
        }
        assertEquals(VdmPayloads.MAX_NAMES, new VdmPayloads.VdmNames(many).entries().size());
    }

    /** Un paquete de un cliente o servidor tramposo no reserva memoria sin fin. */
    @Test
    void refusesAbsurdSizes() {
        PacketByteBuf names = new PacketByteBuf(Unpooled.buffer());
        names.writeVarInt(Integer.MAX_VALUE);
        assertThrows(IllegalArgumentException.class, () -> VdmPayloads.VdmNames.CODEC.decode(names));
        PacketByteBuf preview = new PacketByteBuf(Unpooled.buffer());
        preview.writeString("roca");
        preview.writeLong(1L);
        preview.writeString("");
        preview.writeVarInt(60_000);
        preview.writeVarInt(60_000);
        assertThrows(IllegalArgumentException.class, () -> VdmPayloads.VdmPreview.CODEC.decode(preview));
    }
}

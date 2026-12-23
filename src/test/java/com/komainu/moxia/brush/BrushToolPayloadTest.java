package com.komainu.moxia.brush;

import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.registry.DynamicRegistryManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** El clic dice si es una pulsación nueva, y las versiones de antes y las de ahora se siguen entendiendo. */
class BrushToolPayloadTest {
    private static RegistryByteBuf buffer() {
        return new RegistryByteBuf(Unpooled.buffer(), DynamicRegistryManager.EMPTY);
    }

    @Test
    void theClickSaysWhetherItIsANewPress() {
        for (BrushInput input : BrushInput.values()) {
            for (boolean pressed : new boolean[]{true, false}) {
                RegistryByteBuf buffer = buffer();
                BrushToolPayload.CODEC.encode(buffer, new BrushToolPayload(input, pressed));
                assertEquals(1, buffer.readableBytes(), "un byte, como siempre");
                // Un servidor de antes: floorMod(byte, 6).
                assertEquals(input, BrushInput.values()[Math.floorMod(buffer.getByte(0), 6)]);
                assertEquals(new BrushToolPayload(input, pressed), BrushToolPayload.CODEC.decode(buffer));
            }
        }
    }

    @Test
    void theClicksOfOlderClientsAreRead() {
        for (BrushInput input : BrushInput.values()) {
            RegistryByteBuf buffer = buffer();
            buffer.writeByte(input.ordinal());
            assertEquals(new BrushToolPayload(input, false), BrushToolPayload.CODEC.decode(buffer),
                    "no se sabe si es una pulsación nueva");
        }
        RegistryByteBuf garbage = buffer();
        garbage.writeByte(-100);
        BrushToolPayload.CODEC.decode(garbage);
    }

    @Test
    void aHeldButtonIsOnePress() {
        PressEdge edge = new PressEdge();
        assertTrue(edge.take());
        edge.seen(true);
        assertFalse(edge.take(), "la repetición al mantenerlo");
        edge.seen(true);
        edge.seen(false);
        edge.seen(true);
        assertTrue(edge.take(), "soltado un fotograma y vuelto a pulsar");
        assertFalse(edge.take());
    }
}

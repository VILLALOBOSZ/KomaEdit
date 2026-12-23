package com.komainu.moxia.studio.net;

import com.komainu.moxia.progress.ProgressLine;
import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.registry.DynamicRegistryManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** El nombre de un trabajo sale de lo que escribe el jugador: un paquete que no se puede escribir lo expulsa. */
class JobStatusPayloadTest {
    private static JobStatusPayload travel(String title) {
        RegistryByteBuf buffer = new RegistryByteBuf(Unpooled.buffer(), DynamicRegistryManager.EMPTY);
        JobStatusPayload.CODEC.encode(buffer, JobStatusPayload.of(new ProgressLine(title, ProgressLine.Phase.PLACING, 1L,
                2L, 3L, null), 4L));
        return JobStatusPayload.CODEC.decode(buffer);
    }

    @Test
    void aLongTitleIsCutInsteadOfKickingThePlayer() {
        String nineStops = "Sombrear · " + "minecraft:polished_blackstone_bricks,".repeat(9);
        JobStatusPayload received = travel(nineStops);
        assertEquals(JobStatusPayload.MAX_TITLE, received.title().length());
        assertTrue(received.title().endsWith("…"), received.title());
        assertTrue(nineStops.startsWith(received.title().substring(0, received.title().length() - 1)));
        assertEquals(2L, received.total());
    }

    @Test
    void aTitleThatFitsArrivesWhole() {
        String title = "x".repeat(JobStatusPayload.MAX_TITLE);
        assertEquals(title, travel(title).title());
    }

    /** Un emoji son dos letras de Java: cortado por la mitad, el texto ya no se puede escribir. */
    @Test
    void theCutNeverSplitsASymbol() {
        for (int lead = 0; lead < 2; lead++) {
            String received = travel("x".repeat(lead) + "🏰".repeat(100)).title();
            assertTrue(received.length() <= JobStatusPayload.MAX_TITLE);
            assertTrue(Character.isLowSurrogate(received.charAt(received.length() - 2)), received);
        }
    }
}

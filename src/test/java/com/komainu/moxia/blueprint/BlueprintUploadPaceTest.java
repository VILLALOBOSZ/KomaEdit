package com.komainu.moxia.blueprint;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * El freno de las subidas de esquemas. El cliente manda dos trozos por tick, pero al servidor le llegan todos juntos
 * después de un tirón (del servidor o de la red): contados por tick, un tirón de un cuarto de segundo cortaba la subida
 * con «llega demasiado deprisa» y la cuota ya estaba gastada.
 */
class BlueprintUploadPaceTest {
    private static final long TICK = 50_000_000L;

    /** Lo que ha mandado un cliente en {@code ticks} ticks. */
    private static final int PER_TICK = 2;

    @Test
    void aHiccupDoesNotCutTheUpload() {
        for (int hiccup : new int[]{5, 40, 200}) {
            UUID player = UUID.randomUUID();
            long now = 1_000_000_000L;
            for (int tick = 0; tick < 20; tick++, now += TICK) {
                for (int chunk = 0; chunk < PER_TICK; chunk++) {
                    assertFalse(BlueprintTransfers.tooFast(player, now), "al ritmo del cliente, tick " + tick);
                }
            }
            now += hiccup * TICK;
            for (int chunk = 0; chunk < hiccup * PER_TICK; chunk++) {
                assertFalse(BlueprintTransfers.tooFast(player, now), "tras un tirón de " + hiccup
                        + " ticks, el trozo " + chunk);
            }
        }
    }

    @Test
    void aFloodIsStillCut() {
        UUID player = UUID.randomUUID();
        long now = 5_000_000_000L;
        int accepted = 0;
        boolean cut = false;
        // Un cliente modificado que manda 64 trozos por tick, 32 veces lo normal.
        for (int tick = 0; tick < 100 && !cut; tick++, now += TICK) {
            for (int chunk = 0; chunk < 64 && !cut; chunk++) {
                cut = BlueprintTransfers.tooFast(player, now);
                accepted += cut ? 0 : 1;
            }
        }
        assertTrue(cut, "64 trozos por tick durante cinco segundos: " + accepted + " aceptados");
        assertTrue(accepted < FileChunks.MAX_CHUNKS, "se corta antes de que quepa un archivo entero: " + accepted);
    }
}

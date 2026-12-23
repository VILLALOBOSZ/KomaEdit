package com.komainu.moxia.feedback;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsLayoutTest {
    private static final int ROWS = 8;

    /** 240 es lo más bajo que deja la escala «Auto»; 180, una ventana de 720 a escala 4 (con la fuente Unicode). */
    @Test
    void everyRowFitsOnEveryScreen() {
        for (int height = 180; height <= 1080; height++) {
            SettingsLayout layout = SettingsLayout.fit(height, ROWS);
            assertTrue(layout.footer() + layout.button() <= height, "Hecho se sale con " + height + ": " + layout);
            assertTrue(layout.title() >= 4 && layout.title() + 9 <= layout.top(), "título con " + height);
            assertTrue(layout.button() >= 14 && layout.button() <= layout.step(), "botones con " + height);
            assertTrue(layout.row(ROWS - 1) + layout.button() <= layout.footer(), "pie con " + height);
        }
    }

    @Test
    void whereItAlreadyFittedNothingMoves() {
        assertEquals(new SettingsLayout(14, 36, 24, 20, 252), SettingsLayout.fit(360, ROWS));
        assertEquals(new SettingsLayout(56, 78, 24, 20, 294), SettingsLayout.fit(540, ROWS));
    }
}

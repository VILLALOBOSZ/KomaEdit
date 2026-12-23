package com.komainu.moxia.path;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PathCardTest {
    @Test
    void everyPointGoesInsideTheCardAndOnItsOwnLine() {
        for (int points = 0; points <= PathManager.MAX_POINTS; points++) {
            PathCard card = new PathCard(points);
            Set<Integer> places = new HashSet<>();
            for (int index = 0; index < points; index++) {
                assertTrue(card.column(index) < card.columns(), points + " puntos, el " + index);
                assertTrue(card.row(index) < card.rows(),
                        "con " + points + " puntos, el " + (index + 1) + " se sale de la tarjeta");
                assertTrue(places.add(card.column(index) * 100 + card.row(index)), points + " puntos, el " + index);
            }
            // 7 de margen arriba: la pantalla más baja de la escala «Auto» tiene 240.
            assertTrue(7 + card.height() <= 240, points + " puntos");
        }
    }

    @Test
    void aFullColumnReadsTopToBottom() {
        PathCard card = new PathCard(PathManager.MAX_POINTS);
        assertEquals(15, card.row(15));
        assertEquals(0, card.column(15));
        assertEquals(0, card.row(16));
        assertEquals(1, card.column(16));
    }
}

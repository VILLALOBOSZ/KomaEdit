package com.komainu.moxia.terrain;

import org.junit.jupiter.api.Test;

import java.util.function.IntPredicate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Capturar un sello en el Nether guardaba el techo de bedrock (el mapa de alturas de una dimensión con techo), no el
 * suelo de la caverna seleccionada.
 */
class StampCeilingTest {
    private static final int ROOF = 127;

    /** La roca de una columna del Nether: hasta {@code floor}, y desde {@code ceiling} hasta el techo. */
    private static IntPredicate cavern(int floor, int ceiling) {
        return y -> y > floor && y < ceiling;
    }

    /** El suelo que se lee: se baja desde donde dice hasta la primera roca. */
    private static int ground(int selectionTop, IntPredicate open) {
        int y = StampCeiling.from(ROOF, selectionTop, 0, open);
        while (y > 0 && open.test(y)) {
            y--;
        }
        return y;
    }

    @Test
    void theFloorOfTheCavernIsReadNotTheRoof() {
        assertEquals(40, ground(60, cavern(40, 100)), "la selección acaba en el aire de la caverna");
        assertEquals(40, ground(40, cavern(40, 100)), "o justo en el suelo, con dos clics en él");
    }

    @Test
    void aHillTallerThanTheSelectionIsNotCut() {
        assertEquals(71, ground(45, cavern(71, 100)));
    }

    @Test
    void aSelectionUpToTheRoofSkipsIt() {
        assertEquals(40, ground(255, cavern(40, 100)), "con //expand vert");
        assertEquals(40, ground(ROOF, cavern(40, 100)));
    }

    @Test
    void solidRockUpToTheRoofIsCutAtTheSelection() {
        assertEquals(60, ground(60, y -> false), "un pilar hasta el techo no sube el sello hasta la bedrock");
        assertEquals(ROOF, ground(255, y -> false));
    }
}

package com.komainu.moxia.placement;

import com.komainu.moxia.shape.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * El tope de 256 letras del chat lo pone el cliente: uno modificado manda 32 000. Con miles de paréntesis, de signos o
 * de sumandos, leer la dirección agotaba la pila del hilo del servidor y lo paraba.
 */
class DirectionExprDepthTest {
    @Test
    void thousandsOfLevelsAreRefusedWithAMessage() {
        for (String deep : List.of("(".repeat(10_000) + "x" + ")".repeat(10_000), "(".repeat(20_000),
                "-".repeat(20_000) + "x", "+".repeat(20_000) + "x", "x" + "+x".repeat(15_000),
                "2" + "*2".repeat(15_000) + "*x")) {
            IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                    () -> DirectionExpr.parse(deep), deep.substring(0, 8));
            assertTrue(refused.getMessage().length() < 200, "y sin repetir entera la dirección");
        }
    }

    @Test
    void whatSomeoneWritesByHandStillWorks() {
        assertEquals(new Vec3(1, 0, 0), DirectionExpr.parse("((((((((((x))))))))))").evaluate(
                DirectionExpr.Context.NONE));
        assertEquals(new Vec3(1, 0, 0), DirectionExpr.parse("----x").evaluate(DirectionExpr.Context.NONE));
        assertEquals(new Vec3(60, 0, 0), DirectionExpr.parse("x" + "+x".repeat(59)).evaluate(
                DirectionExpr.Context.NONE));
    }
}

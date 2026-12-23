package com.komainu.moxia.brush.paint;

import com.komainu.moxia.brush.paint.PaintHold.Next;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * El botón de pintar mantenido, con los clics que manda Minecraft (uno cada 4 ticks). Al llegar a {@code //limit} el
 * trazo se paraba, pero con el botón aún apretado se cerraba a los 6 ticks y el clic siguiente empezaba otro, con otro
 * límite entero: se seguía pintando. Y dos toques seguidos se unían con una línea.
 */
class PaintHoldTest {
    @Test
    void holdingTheButtonIsOneStroke() {
        PaintHold hold = new PaintHold(0, true);
        for (int tick = 4; tick <= 40; tick += 4) {
            assertEquals(Next.CONTINUE, hold.input(tick, false));
            assertFalse(hold.released(tick + 4));
        }
        assertTrue(hold.released(40 + PaintHold.GAP_TICKS + 1));
    }

    @Test
    void aStoppedStrokeStaysStoppedWhileTheButtonIsHeld() {
        for (boolean marks : List.of(true, false)) {
            PaintHold hold = new PaintHold(0, marks);
            hold.stop();
            for (int tick = 4; tick <= 200; tick += 4) {
                assertEquals(Next.IGNORE, hold.input(tick, false));
                assertFalse(hold.released(tick + 4), "sigue apretado: no se abre otro trazo con otro límite");
            }
            assertTrue(hold.released(200 + PaintHold.GAP_TICKS + 1), "al soltarlo sí se cierra");
        }
    }

    @Test
    void anotherPressAfterStoppingStartsOver() {
        PaintHold hold = new PaintHold(0, true);
        hold.stop();
        assertEquals(Next.RESTART, hold.input(3, true));
    }

    /** El Studio no repite el clic con el cursor quieto: solo una pulsación nueva vuelve a pintar. */
    @Test
    void withAClientThatMarksPressesOnlyAPressPaintsAgain() {
        PaintHold hold = new PaintHold(0, true);
        assertFalse(hold.waitsForPress());
        hold.stop();
        assertTrue(hold.waitsForPress());
        PaintHold vanilla = new PaintHold(0, false);
        vanilla.stop();
        assertFalse(vanilla.waitsForPress(), "sin el mod no se sabe: vale con soltar");
    }

    @Test
    void quickTouchesAreNotJoined() {
        PaintHold hold = new PaintHold(0, true);
        assertEquals(Next.LIFT, hold.input(3, true), "otra pulsación a los 3 ticks: otro toque");
        assertEquals(Next.CONTINUE, hold.input(7, false), "y se puede arrastrar desde él");
        // Aún escribiendo lo anterior (el trazo no se ha cerrado), pero el botón lleva rato suelto.
        PaintHold slow = new PaintHold(0, false);
        assertEquals(Next.LIFT, slow.input(PaintHold.GAP_TICKS + 4, false));
    }

    @Test
    void aLiftedStrokeTouchesOnlyWhereItLands() {
        PaintStroke stroke = new PaintStroke(4, 0.5, 1L, false, 0);
        stroke.add(0.5, 64.5, 0.5);
        stroke.lift();
        List<PaintPainter.Dab> second = stroke.add(40.5, 64.5, 0.5);
        assertEquals(1, second.size(), "un toque, no una línea");
        assertEquals(40.5, second.getFirst().x());
        assertEquals(2, stroke.counter(), "la cuenta de toques sigue: el segundo sale distinto");
        assertEquals(1, stroke.add(42.5, 64.5, 0.5).size(), "y desde ahí se arrastra");
    }
}

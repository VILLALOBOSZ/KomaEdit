package com.komainu.moxia.vdm;

import com.komainu.moxia.brush.ez.BrushOptions;
import com.komainu.moxia.brush.ez.EzBrushType;
import com.komainu.moxia.sculpt.model.VdmStroke;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VdmBrushTest {
    private static VdmBrush.Config parse(String text) {
        return VdmBrush.parse(EzBrushType.VDM.options(text));
    }

    private static VdmStroke stroke(VdmBrush.Config config, int ny, float yaw, int quarter, long seed, int click) {
        return VdmBrush.stroke(config, VdmLibrary.get("seta"), 10, 64, -5, ny == 0 ? 1 : 0, ny, 0, yaw, quarter, seed,
                click, false);
    }

    @Test
    void theNameIsEnough() {
        VdmBrush.Config config = parse("Peñasco");
        assertEquals("penasco", config.name());
        assertEquals(12, config.radius());
        assertEquals(1.0, config.strength());
        assertEquals(0.6, config.blend());
        assertNull(config.palette());
        assertNull(config.mask());
        assertFalse(config.locked());
        assertEquals(EzBrushType.VDM, EzBrushType.byId("voladizo"));
    }

    @Test
    void readsEverySetting() {
        VdmBrush.Config config = parse("arco 20 150 mesa -f 35 -r 90 -x 0 -s 7 -k -m stone,dirt -p");
        assertEquals(20, config.radius());
        assertEquals(1.5, config.strength());
        assertEquals("mesa", config.palette());
        assertEquals(0.35, config.blend());
        assertEquals(VdmBrush.Rotation.FIXED, config.rotation());
        assertEquals(90.0, config.angleDegrees());
        assertEquals(0.0, config.variation().amount());
        assertEquals(7, config.seed());
        assertTrue(config.locked());
        assertEquals("stone,dirt", config.mask());
        assertEquals("natural,cumbre:snow_block@70%", parse("arco natural,cumbre:snow_block@70% 20").palette());
        assertNull(parse("arco 20 auto").palette());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "arco 2", "arco 33", "arco 12 5", "arco 12 301", "arco 12 100 50", "arco -f 101",
            "arco -f", "arco -r norte", "arco -s -3", "arco mesa natural", "../arco"})
    void saysNoToWhatMakesNoSense(String text) {
        assertThrows(IllegalArgumentException.class, () -> parse(text));
    }

    @Test
    void eachClickVariesUnlessTheSeedIsLocked() {
        VdmBrush.Config free = parse("seta -s 5");
        assertNotEquals(stroke(free, 1, 0, 0, 5, 0), stroke(free, 1, 0, 0, 5, 1));
        assertEquals(stroke(free, 1, 0, 0, 5, 1), stroke(free, 1, 0, 0, 5, 1));
        VdmBrush.Config locked = parse("seta -s 5 -k");
        assertEquals(stroke(locked, 1, 0, 0, 5, 0), stroke(locked, 1, 0, 0, 5, 9));
        VdmStroke exact = stroke(parse("seta 14 -x 0"), 1, 180, 0, 1, 3);
        assertEquals(14.0, exact.radius());
        assertFalse(exact.mirrored());
        assertEquals(0.0, exact.detail());
    }

    /** En el suelo gira con la mirada; en una pared se queda derecho; F lo gira de noventa en noventa. */
    @Test
    void turnsWithTheLookOnTheFloorAndStaysUprightOnWalls() {
        VdmBrush.Config config = parse("seta -x 0");
        assertEquals(-1.0, stroke(config, 1, 180, 0, 1, 0).frame().upB(), 1.0E-9);
        assertEquals(1.0, stroke(config, 1, 0, 0, 1, 0).frame().upB(), 1.0E-9);
        for (float yaw : new float[]{0, 77, 180}) {
            assertEquals(1.0, stroke(config, 0, yaw, 0, 1, 0).frame().upB(), 1.0E-9);
        }
        assertEquals(0.0, stroke(config, 0, 0, 1, 1, 0).frame().upB(), 1.0E-9);
        assertEquals(-1.0, stroke(config, 0, 0, 2, 1, 0).frame().upB(), 1.0E-9);
        // Un giro escrito no depende de la mirada.
        VdmBrush.Config fixed = parse("seta -x 0 -r 90");
        assertEquals(stroke(fixed, 1, 0, 0, 1, 0), stroke(fixed, 1, 133, 0, 1, 0));
    }

    @Test
    void theBiggestBrushFitsInWhatOneStrokeCanRead() {
        for (String name : VdmLibrary.names()) {
            for (int ny : new int[]{1, 0}) {
                for (int click = 0; click < 12; click++) {
                    int[] box = VdmBrush.stroke(parse(name + " 32 -f 100"), VdmLibrary.get(name), 0, 0, 0,
                            ny == 0 ? 1 : 0, ny, 0, 37, 0, 3, click, false).box();
                    long side = Math.max(box[3] - box[0], box[5] - box[2]) + 2L;
                    long volume = side * side * (box[4] - box[1] + 2L);
                    assertTrue(volume < 4_000_000L, name + " lee " + volume);
                }
            }
        }
    }

    @Test
    void saysHowItIsUsed() {
        String text = VdmBrush.controls(parse("arco -f 40 -k -s 9"), 9, 1);
        assertTrue(text.contains("arco") && text.contains("40 %") && text.contains("semilla 9 bloqueada")
                && text.contains("90°") && text.contains("clic izquierdo"), text);
    }
}

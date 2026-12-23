package com.komainu.moxia.vdm;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VdmMapTest {
    private static final double FINE = 1.0E-6;

    private static VdmMap constant(int width, int height, float x, float y, float z) {
        float[] a = new float[width * height];
        float[] b = new float[width * height];
        float[] c = new float[width * height];
        Arrays.fill(a, x);
        Arrays.fill(b, y);
        Arrays.fill(c, z);
        return VdmMap.of("prueba", width, height, a, b, c);
    }

    private static double[] at(VdmMap map, double u, double v) {
        double[] out = new double[3];
        map.sample(u, v, FINE, out);
        return out;
    }

    @Test
    void theImageReachesItsBorderAndNoFurther() {
        VdmMap map = constant(64, 64, 0.1F, -0.2F, 0.5F);
        for (double[] point : new double[][]{{0.3, -0.4}, {0.999, 0.999}, {-0.999, 0.2}}) {
            assertEquals(0.1, at(map, point[0], point[1])[0], 1.0E-6);
            assertEquals(-0.2, at(map, point[0], point[1])[1], 1.0E-6);
            assertEquals(0.5, at(map, point[0], point[1])[2], 1.0E-6);
        }
        assertEquals(0.0, at(map, 1.01, 0.0)[2]);
        assertEquals(0.0, at(map, 0.0, -7.0)[0]);
        assertEquals(0.0, at(map, Double.NaN, 0.0)[0]);
    }

    @Test
    void theFirstRowIsTheTop() {
        int side = 32;
        float[] zero = new float[side * side];
        float[] z = new float[side * side];
        for (int x = 0; x < side; x++) {
            z[4 * side + x] = 1.0F;
        }
        VdmMap map = VdmMap.of("arriba", side, side, zero, zero, z);
        assertTrue(at(map, 0.0, 0.72)[2] > 0.9, "la fila 4 de 32 está arriba");
        assertEquals(0.0, at(map, 0.0, -0.72)[2]);
    }

    @Test
    void aWideImageKeepsItsProportions() {
        VdmMap map = constant(64, 32, 0.0F, 0.0F, 0.5F);
        assertEquals(1.0, map.halfWidth());
        assertEquals(0.5, map.halfHeight());
        assertEquals(0.5, at(map, 0.8, 0.0)[2], 1.0E-6);
        assertEquals(0.0, at(map, 0.0, 0.6)[2]);
    }

    @Test
    void aCoarseSampleAveragesInsteadOfSkipping() {
        int side = 128;
        float[] zero = new float[side * side];
        float[] z = new float[side * side];
        for (int index = 0; index < z.length; index++) {
            z[index] = (index % side) % 2 == 0 ? 1.0F : 0.0F;
        }
        VdmMap map = VdmMap.of("rayas", side, side, zero, zero, z);
        double[] out = new double[3];
        for (double u = -0.5; u < 0.5; u += 0.013) {
            map.sample(u, 0.1, 0.25, out);
            assertEquals(0.5, out[2], 0.02, "rayas finas leídas de lejos en " + u);
        }
    }

    @Test
    void valuesInOtherUnitsAreBroughtToTheRadius() {
        VdmMap map = constant(32, 32, 0.0F, 0.0F, 250.0F);
        assertTrue(map.rescaled());
        assertEquals(1.0, at(map, 0.0, 0.0)[2], 1.0E-6);
        assertFalse(constant(32, 32, 0.0F, 0.0F, 2.5F).rescaled());
        assertEquals(2.5, at(constant(32, 32, 0.0F, 0.0F, 2.5F), 0.0, 0.0)[2], 1.0E-6);
    }

    @Test
    void anImageThatMovesNothingIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> constant(32, 32, 0.0F, 0.0F, 0.0F));
        assertThrows(IllegalArgumentException.class, () -> constant(2, 2, 0.0F, 0.0F, 1.0F));
    }

    @Test
    void boundsCoverWhereEveryPointEnds() {
        VdmMap map = constant(64, 64, 0.5F, 0.0F, 1.5F);
        // Derecha = +a, arriba = +b, 10 bloques de radio.
        double[] bounds = map.bounds(1.0, 0.0, 0.0, 1.0, 10.0, 1.0);
        assertTrue(bounds[0] <= -9.0 && bounds[0] >= -10.5, "a mínima " + bounds[0]);
        assertTrue(bounds[1] >= 13.5 && bounds[1] <= 15.5, "a máxima " + bounds[1]);
        assertTrue(bounds[3] >= 9.0 && bounds[3] <= 10.5, "b máxima " + bounds[3]);
        assertEquals(0.0, bounds[4], 1.0E-6);
        assertEquals(15.0, bounds[5], 0.1);
    }

    @Test
    void anExrBecomesAMap() throws IOException {
        VdmMap map = VdmMap.of("oficial", ExrFixtures.read(ExrFixtures.resource("half_zip.exr"), VdmMap.MAX_SIDE));
        // Píxel (28, 10) de 40 × 36: R = 0,5, G = −1, B = 1,09. Llega a 5,3, así que se encoge entero.
        double u = ((28 + 0.5) / 40 * 2 - 1);
        double v = (1 - (10 + 0.5) / 36 * 2) * 0.9;
        double[] out = at(map, u, v);
        assertTrue(map.rescaled());
        assertEquals(-2.0, out[1] / out[0], 1.0E-4);
        assertEquals(280 / 128.0, out[2] / out[0], 1.0E-4);
        assertTrue(out[0] > 0.0);
    }
}

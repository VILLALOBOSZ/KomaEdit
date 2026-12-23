package com.komainu.moxia.vdm;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VdmLibraryTest {
    @Test
    void hasEightShapesWithADescription() {
        assertEquals(List.of("penasco", "seta", "colmillo", "arco", "cornisa", "ola", "estratos", "cueva"),
                VdmLibrary.names());
        for (String name : VdmLibrary.names()) {
            assertTrue(VdmLibrary.has(name));
            assertFalse(VdmLibrary.description(name).isBlank(), name);
            assertSame(VdmLibrary.get(name), VdmLibrary.get(name), "se genera una vez");
        }
        assertFalse(VdmLibrary.has("montana"));
        assertNull(VdmLibrary.description("montana"));
    }

    /** Todas se salen de lo que puede un mapa de alturas: dos puntos de la lámina caen sobre el mismo sitio. */
    @Test
    void everyShapeFoldsOverItself() {
        double[] out = new double[3];
        for (String name : VdmLibrary.names()) {
            VdmMap map = VdmLibrary.get(name);
            assertFalse(map.rescaled(), name);
            int folded = 0;
            int side = 160;
            double[][] px = new double[side][side];
            double[][] py = new double[side][side];
            for (int row = 0; row < side; row++) {
                for (int column = 0; column < side; column++) {
                    double u = (column + 0.5) / side * 2 - 1;
                    double v = 1 - (row + 0.5) / side * 2;
                    map.sample(u, v, 1.0E-6, out);
                    px[row][column] = u + out[0];
                    py[row][column] = v + out[1];
                }
            }
            for (int row = 1; row < side; row++) {
                for (int column = 1; column < side; column++) {
                    double area = (px[row][column] - px[row][column - 1]) * (py[row - 1][column] - py[row][column])
                            - (py[row][column] - py[row][column - 1]) * (px[row - 1][column] - px[row][column]);
                    if (area < -1.0E-7) {
                        folded++;
                    }
                }
            }
            assertTrue(folded > 100, name + " no tiene voladizo (" + folded + " cuadros vueltos)");
        }
    }

    @Test
    void theBorderStaysPut() {
        double[] out = new double[3];
        for (String name : VdmLibrary.names()) {
            for (double along = -1.0; along <= 1.0; along += 0.05) {
                for (double[] point : new double[][]{{1, along}, {-1, along}, {along, 1}, {along, -1}}) {
                    VdmLibrary.get(name).sample(point[0], point[1], 1.0E-6, out);
                    assertEquals(0.0, Math.abs(out[0]) + Math.abs(out[1]) + Math.abs(out[2]), 1.0E-4, name);
                }
            }
        }
    }
}

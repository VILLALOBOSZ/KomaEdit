package com.komainu.moxia.texture;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CancellationException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** La normal y la curvatura media de una superficie de bloques contra formas de las que se sabe el valor exacto. */
class SurfaceShapeTest {
    private static final int HALF = 24;

    private static SurfaceShape shape(int radius, SurfaceShape.Solid solid) {
        return SurfaceShape.of(-HALF, -HALF, -HALF, HALF, HALF, HALF, radius, solid, () -> { });
    }

    private static boolean exposed(SurfaceShape.Solid solid, int x, int y, int z) {
        return solid.at(x, y, z) && (!solid.at(x + 1, y, z) || !solid.at(x - 1, y, z) || !solid.at(x, y + 1, z)
                || !solid.at(x, y - 1, z) || !solid.at(x, y, z + 1) || !solid.at(x, y, z - 1));
    }

    /** Media y desviación de la curvatura en los bloques de superficie a menos de {@code reach} del origen. */
    private static double[] curvature(int radius, SurfaceShape.Solid solid, int reach) {
        SurfaceShape shape = shape(radius, solid);
        double total = 0.0;
        double squares = 0.0;
        int count = 0;
        for (int x = -reach; x <= reach; x++) {
            for (int y = -reach; y <= reach; y++) {
                for (int z = -reach; z <= reach; z++) {
                    if (exposed(solid, x, y, z)) {
                        double value = shape.curvature(x, y, z);
                        total += value;
                        squares += value * value;
                        count++;
                    }
                }
            }
        }
        double mean = total / count;
        return new double[]{mean, Math.sqrt(Math.max(0.0, squares / count - mean * mean))};
    }

    private static SurfaceShape.Solid ball(double radius) {
        return (x, y, z) -> x * x + y * y + z * z <= radius * radius;
    }

    @Test
    void aBallHasTheCurvatureOfItsRadius() {
        for (double radius : new double[]{8, 12, 20}) {
            double[] measured = curvature(3, ball(radius), HALF);
            assertEquals(1.0 / radius, measured[0], 0.2 / radius, "bola de radio " + radius);
            assertTrue(measured[1] < 0.04, "parecida en toda la bola: " + measured[1]);
        }
    }

    @Test
    void aHollowIsAsConcaveAsTheBallIsConvex() {
        SurfaceShape.Solid ball = ball(12);
        double[] hollow = curvature(3, (x, y, z) -> !ball.at(x, y, z), 14);
        assertEquals(-1.0 / 12.0, hollow[0], 0.2 / 12.0);
    }

    /** Lo que la medida de siempre no hace: una ladera lisa es llana con cualquier inclinación. */
    @Test
    void aSlopeIsFlatWhateverItsTilt() {
        double[][] planes = {{0, 1, 0}, {1, 1, 0}, {1, 1, 1}, {1, 2, 0}, {0.3, 1, 0.2}, {2, 1, 3}};
        for (double[] plane : planes) {
            SurfaceShape.Solid solid = (x, y, z) -> x * plane[0] + y * plane[1] + z * plane[2] <= 0.0;
            SurfaceShape shape = shape(3, solid);
            double[] direction = Vectors.direction(plane[0] + ";" + plane[1] + ";" + plane[2]);
            for (int x = -8; x <= 8; x++) {
                for (int y = -8; y <= 8; y++) {
                    for (int z = -8; z <= 8; z++) {
                        if (!exposed(solid, x, y, z)) {
                            continue;
                        }
                        String where = java.util.Arrays.toString(plane) + " en " + x + "," + y + "," + z;
                        assertEquals(0.5, shape.curvatureTone(x, y, z), 0.05, where);
                        assertEquals(0.0, shape.facingTone(x, y, z, direction, 0, 180), 0.03, "normal " + where);
                    }
                }
            }
        }
    }

    @Test
    void edgesGoToTheEndAndCornersToTheStart() {
        SurfaceShape edge = shape(3, (x, y, z) -> x <= 0 && y <= 0);
        assertTrue(edge.curvatureTone(0, 0, 0) > 0.75, "arista: " + edge.curvatureTone(0, 0, 0));
        assertEquals(0.5, edge.curvatureTone(-14, 0, 0), 0.02, "lejos de la arista, llano");
        SurfaceShape inner = shape(3, (x, y, z) -> x <= 0 || y <= 0);
        assertTrue(inner.curvatureTone(1, 0, 0) < 0.25, "rincón: " + inner.curvatureTone(1, 0, 0));
    }

    /** Las dos caras de un muro de un bloque son llanas; un bloque suelto y un poste, lo más convexo. */
    @Test
    void thinPiecesAreReadFaceByFace() {
        SurfaceShape wall = shape(3, (x, y, z) -> x == 0);
        assertEquals(0.5, wall.curvatureTone(0, 0, 0), 0.02);
        assertEquals(1.0, shape(3, (x, y, z) -> x == 0 && z == 0).curvatureTone(0, 0, 0), 1.0E-9);
        SurfaceShape single = shape(3, (x, y, z) -> x == 0 && y == 0 && z == 0);
        assertEquals(1.0, single.curvatureTone(0, 0, 0), 1.0E-9);
        double[] up = {0, 1, 0};
        assertEquals(0.0, single.facingTone(0, 0, 0, up, 0, 180), 0.02, "un bloque suelto también mira hacia arriba");
        assertEquals(0.5, wall.facingTone(0, 0, 0, up, 0, 180), 0.02, "un muro fino, no");
    }

    @Test
    void theToneOfTheNormalGoesFromFacingToBackwards() {
        SurfaceShape slab = shape(3, (x, y, z) -> y <= 0 && y >= -12 && x <= 0);
        double[] up = {0, 1, 0};
        assertEquals(0.0, slab.facingTone(-12, 0, 0, up, 0, 180), 0.02, "el suelo mira hacia arriba");
        assertEquals(1.0, slab.facingTone(-12, -12, 0, up, 0, 180), 0.02, "el techo, al revés");
        assertEquals(0.5, slab.facingTone(0, -6, 0, up, 0, 180), 0.02, "la pared, a 90°");
        assertEquals(1.0, slab.facingTone(0, -6, 0, up, 0, 90), 0.02, "con el intervalo hasta 90°, el último");
        assertEquals(0.0, slab.facingTone(-12, 0, 0, up, 45, 45), 1.0E-9, "un intervalo de un solo ángulo corta");
        assertEquals(1.0, slab.facingTone(0, -6, 0, up, 45, 45), 1.0E-9);
    }

    @Test
    void whatIsInsideHasNoShape() {
        SurfaceShape shape = shape(2, (x, y, z) -> y <= 0);
        assertTrue(Double.isNaN(shape.curvatureTone(0, -1, 0)));
        assertTrue(Double.isNaN(shape.facingTone(0, -1, 0, new double[]{0, 1, 0}, 0, 180)));
    }

    /** Lo que hay fuera de la caja medida cuenta: el borde de lo pedido no es una arista. */
    @Test
    void theBorderOfTheBoxIsNotAnEdge() {
        SurfaceShape shape = SurfaceShape.of(0, 0, 0, 3, 0, 3, 4, (x, y, z) -> y <= 0, () -> { });
        assertEquals(0.5, shape.curvatureTone(0, 0, 0), 1.0E-6);
        assertEquals(0.5, shape.curvatureTone(3, 0, 3), 1.0E-6);
        assertTrue(shape.measures(0, 0, 0) && shape.measures(3, 0, 3));
        assertTrue(!shape.measures(-1, 0, 0) && !shape.measures(4, 0, 0) && !shape.measures(0, 1, 0)
                && !shape.measures(0, -1, 0) && !shape.measures(0, 0, 4));
    }

    @Test
    void itNeverReadsBeyondItsMargin() {
        int margin = SurfaceShape.margin(5);
        SurfaceShape.of(0, 10, 20, 4, 12, 24, 5, (x, y, z) -> {
            assertTrue(x >= -margin && x <= 4 + margin && y >= 10 - margin && y <= 12 + margin && z >= 20 - margin
                    && z <= 24 + margin, x + "," + y + "," + z);
            return y <= 11;
        }, () -> { });
    }

    @Test
    void itCanBeCancelled() {
        assertThrows(CancellationException.class, () -> SurfaceShape.of(0, 0, 0, 9, 9, 9, 3, (x, y, z) -> true,
                () -> {
                    throw new CancellationException();
                }));
    }
}

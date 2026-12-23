package com.komainu.moxia.sculpt.model;

import com.komainu.moxia.vdm.VdmLibrary;
import com.komainu.moxia.vdm.VdmMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;

import static com.komainu.moxia.sculpt.model.ModelGrids.NO_CANCEL;
import static com.komainu.moxia.sculpt.model.ModelGrids.STONE;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VdmSculptorTest {
    private static final float NORTH = 180.0F;

    /** Un cubo de rejilla con masa en la mitad de detrás de la cara: el origen es el bloque pulsado. */
    static ModelGrid slab(int half, int nx, int ny, int nz) {
        ModelGrid grid = ModelGrid.create(-half, -half, -half, half * 2 + 1, half * 2 + 1, half * 2 + 1);
        for (int index = 0; index < grid.size(); index++) {
            int x = grid.x(index);
            int y = grid.y(index);
            int z = grid.z(index);
            if (x * nx + y * ny + z * nz <= 0) {
                grid.set(x, y, z, STONE);
            }
        }
        return grid;
    }

    private static VdmStroke stroke(VdmMap map, double radius, double blend, int nx, int ny, int nz, float yaw) {
        return new VdmStroke(map, 0, 0, 0, VdmFrame.of(nx, ny, nz, yaw, 0.0), radius, 1.0, blend, false, false, 0.0,
                0L);
    }

    private static VdmStroke floor(String shape, double radius, double blend) {
        return stroke(VdmLibrary.get(shape), radius, blend, 0, 1, 0, NORTH);
    }

    private static ModelSculptor.Result apply(ModelGrid grid, VdmStroke stroke) {
        return VdmSculptor.apply(grid, stroke, MaterialChooser.INHERIT, NO_CANCEL);
    }

    private static VdmMap map(int side, Field field) {
        float[][] values = new float[3][side * side];
        double[] out = new double[3];
        for (int row = 0; row < side; row++) {
            for (int column = 0; column < side; column++) {
                Arrays.fill(out, 0.0);
                field.at((column + 0.5) / side * 2 - 1, 1 - (row + 0.5) / side * 2, out);
                for (int component = 0; component < 3; component++) {
                    values[component][row * side + column] = (float) out[component];
                }
            }
        }
        return VdmMap.of("prueba", side, side, values[0], values[1], values[2]);
    }

    private interface Field {
        void at(double u, double v, double[] out);
    }

    /** Celdas con masa que tienen aire justo debajo (a lo largo de la cara). */
    private static int overhangs(ModelGrid grid, int nx, int ny, int nz) {
        int count = 0;
        for (int index = 0; index < grid.size(); index++) {
            int x = grid.x(index);
            int y = grid.y(index);
            int z = grid.z(index);
            if (grid.solid(x, y, z) && grid.contains(x - nx, y - ny, z - nz) && !grid.solid(x - nx, y - ny, z - nz)) {
                count++;
            }
        }
        return count;
    }

    private static int top(ModelGrid grid, int x, int z) {
        for (int y = grid.minimumY() + grid.sizeY() - 1; y >= grid.minimumY(); y--) {
            if (grid.solid(x, y, z)) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    @Test
    void aMushroomHasAirUnderItsCap() {
        ModelGrid grid = slab(26, 0, 1, 0);
        ModelSculptor.Result result = apply(grid, floor("seta", 14, 0.6));
        assertEquals(0, result.removed(), "en llano solo añade");
        assertTrue(result.added() > 1_000, "añade " + result.added());
        assertTrue(overhangs(result.grid(), 0, 1, 0) > 100, "voladizo: " + overhangs(result.grid(), 0, 1, 0));
        int height = top(result.grid(), 0, 0);
        assertTrue(height >= 11 && height <= 16, "altura " + height);
        assertEquals(1, ModelGrids.components(result.grid()), "todo pegado al suelo");
    }

    @Test
    void aDisplacementSmallerThanABlockChangesNothing() {
        ModelGrid grid = ModelRenderTest.hills(26, 40, 14);
        VdmMap tiny = map(64, (u, v, out) -> out[2] = 0.02 * Math.max(0.0, 0.5 - Math.hypot(u, v)));
        ModelSculptor.Result result = apply(grid, new VdmStroke(tiny, 0, ModelRenderTest.top(grid, 0, 0), 0,
                VdmFrame.of(0, 1, 0, NORTH, 0.0), 12, 1.0, 1.0, false, false, 0.0, 0L));
        assertEquals(0, result.changes());
    }

    @ParameterizedTest
    @ValueSource(strings = {"seta", "arco", "cueva", "ola"})
    void comesOutTheSameOnFloorWallAndCeiling(String shape) {
        int reference = -1;
        for (int[] normal : ModelGrid.Neighbors.FACES) {
            ModelGrid grid = slab(26, normal[0], normal[1], normal[2]);
            ModelSculptor.Result result = apply(grid, stroke(VdmLibrary.get(shape), 12, 0.5, normal[0], normal[1],
                    normal[2], NORTH));
            int changes = result.changes();
            assertTrue(changes > 300, shape + " en " + Arrays.toString(normal) + ": " + changes);
            if (reference < 0) {
                reference = changes;
            }
            assertEquals(reference, changes, reference * 0.03, shape + " en " + Arrays.toString(normal));
        }
    }

    /** Un bulto arriba a la derecha de la imagen, y dónde sale según la cara y hacia dónde se mira. */
    @Test
    void theImageIsSeenUprightFromWhereYouStand() {
        VdmMap corner = map(64, (u, v, out) -> out[2] = Math.max(0.0, 0.35 - Math.hypot(u - 0.5, v - 0.5)) * 2.0);
        assertBump(corner, new int[]{0, 1, 0}, 180.0F, 1, 0, -1);
        assertBump(corner, new int[]{0, 1, 0}, 0.0F, -1, 0, 1);
        assertBump(corner, new int[]{0, 1, 0}, -90.0F, 1, 0, 1);
        assertBump(corner, new int[]{0, -1, 0}, 180.0F, 1, 0, 1);
        // Paredes: la que mira al sur se ve mirando al norte, con el este a la derecha.
        assertBump(corner, new int[]{0, 0, 1}, 180.0F, 1, 1, 0);
        assertBump(corner, new int[]{0, 0, -1}, 0.0F, -1, 1, 0);
        assertBump(corner, new int[]{1, 0, 0}, 90.0F, 0, 1, -1);
        assertBump(corner, new int[]{-1, 0, 0}, -90.0F, 0, 1, 1);
    }

    private static void assertBump(VdmMap map, int[] normal, float yaw, int signX, int signY, int signZ) {
        ModelGrid grid = slab(20, normal[0], normal[1], normal[2]);
        ModelSculptor.Result result = apply(grid, stroke(map, 12, 0.0, normal[0], normal[1], normal[2], yaw));
        double x = 0;
        double y = 0;
        double z = 0;
        for (int index = 0; index < grid.size(); index++) {
            if (result.changed(index)) {
                x += grid.x(index);
                y += grid.y(index);
                z += grid.z(index);
            }
        }
        int count = result.changes();
        String where = Arrays.toString(normal) + " yaw " + yaw + ": " + x / count + " " + y / count + " " + z / count;
        assertTrue(count > 20, where);
        for (double[] axis : new double[][]{{signX, x / count, normal[0]}, {signY, y / count, normal[1]},
                {signZ, z / count, normal[2]}}) {
            if (axis[2] == 0) {
                assertTrue(axis[0] * axis[1] > 3.0, where);
            }
        }
    }

    @Test
    void turningAndMirroringMoveTheImage() {
        VdmMap corner = map(64, (u, v, out) -> out[2] = Math.max(0.0, 0.35 - Math.hypot(u - 0.5, v)) * 2.0);
        ModelGrid grid = slab(20, 0, 0, 1);
        // Derecha → abajo al girar 90° en el sentido del reloj.
        assertEquals(-6.0, centroid(grid, new VdmStroke(corner, 0, 0, 0, VdmFrame.of(0, 0, 1, NORTH, Math.PI / 2), 12,
                1.0, 0.0, false, false, 0.0, 0L))[1], 1.0);
        assertEquals(-6.0, centroid(grid, new VdmStroke(corner, 0, 0, 0, VdmFrame.of(0, 0, 1, NORTH, 0.0), 12, 1.0,
                0.0, false, true, 0.0, 0L))[0], 1.0);
    }

    private static double[] centroid(ModelGrid grid, VdmStroke stroke) {
        ModelSculptor.Result result = apply(grid, stroke);
        double[] sum = new double[3];
        for (int index = 0; index < grid.size(); index++) {
            if (result.changed(index)) {
                sum[0] += grid.x(index);
                sum[1] += grid.y(index);
                sum[2] += grid.z(index);
            }
        }
        return Arrays.stream(sum).map(value -> value / result.changes()).toArray();
    }

    @Test
    void invertedDigsTheSameShape() {
        ModelGrid grid = slab(26, 0, 1, 0);
        VdmStroke stroke = floor("seta", 12, 0.5);
        ModelSculptor.Result up = apply(grid, stroke);
        ModelSculptor.Result down = apply(grid, stroke.inverted());
        assertEquals(0, down.added());
        assertEquals(up.added(), down.removed(), up.added() * 0.03);
        assertTrue(overhangs(down.grid(), 0, 1, 0) > 60, "la cueva tiene techo");
    }

    /** Al hundir poco, la hierba baja con el suelo; el fondo de una cueva es de lo que hubiera. */
    @Test
    void theGrassGoesDownOnlyInShallowHollows() {
        ModelGrid grid = ModelGrids.plane(26, 40, 30);
        VdmStroke cave = new VdmStroke(VdmLibrary.get("cueva"), 0, 29, 0, VdmFrame.of(0, 1, 0, NORTH, 0.0), 14, 1.0, 0.0,
                false, false, 0.0, 0L);
        ModelGrid deep = apply(grid, cave).grid();
        ModelGrid shallow = apply(grid, cave.withStrength(0.2)).grid();
        int bottom = top(deep, 0, 0);
        assertTrue(bottom < 22, "fondo en " + bottom);
        assertEquals(STONE, deep.material(0, bottom, 0));
        assertTrue(top(shallow, 0, 0) < 29);
        assertEquals(ModelGrids.GRASS, shallow.material(0, top(shallow, 0, 0), 0));
    }

    @Test
    void treesCavesAndTheWallNextToItStayAsTheyWere() {
        ModelGrid grid = slab(26, 0, 1, 0);
        // Un árbol a un lado, una cueva debajo y un muro alto detrás.
        ModelGrids.box(grid, 5, 1, 2, 5, 9, 2, 7);
        ModelGrids.box(grid, 3, 7, 0, 7, 11, 4, 8);
        ModelGrids.box(grid, -6, -9, -6, 6, -5, 6, ModelGrid.FREE);
        ModelGrids.box(grid, -26, 1, -26, 26, 26, -9, 9);
        for (String shape : VdmLibrary.names()) {
            if (shape.equals("cueva")) {
                continue;
            }
            ModelSculptor.Result result = apply(grid, floor(shape, 12, 1.0));
            assertTrue(result.added() > 100, shape);
            for (int index = 0; index < grid.size(); index++) {
                int material = grid.materialAt(index);
                if (material >= 7) {
                    assertEquals(material, result.after()[index], shape + ": árbol o muro en " + grid.x(index) + ","
                            + grid.y(index) + "," + grid.z(index));
                }
                if (material == ModelGrid.FREE && grid.y(index) < 0) {
                    assertEquals(ModelGrid.FREE, result.after()[index], shape + ": la cueva se ha rellenado");
                }
            }
        }
    }

    @Test
    void atTheEdgeOfACliffItSticksOutInsteadOfFillingTheVoid() {
        ModelGrid grid = slab(26, 0, 1, 0);
        ModelGrids.box(grid, 4, -26, -26, 26, 0, 26, ModelGrid.FREE);
        ModelSculptor.Result result = apply(grid, floor("penasco", 14, 1.0));
        int beyond = 0;
        for (int index = 0; index < grid.size(); index++) {
            if (result.changed(index) && grid.x(index) >= 4) {
                beyond++;
                assertTrue(grid.y(index) >= -4, "rellena el vacío en y=" + grid.y(index));
            }
        }
        assertTrue(beyond > 50, "sale por encima del vacío: " + beyond);
    }

    /** Escalón más alto entre dos columnas vecinas. */
    private static int step(ModelGrid grid, int half) {
        int step = 0;
        for (int x = -half; x < half; x++) {
            for (int z = -half; z < half; z++) {
                step = Math.max(step, Math.max(Math.abs(top(grid, x, z) - top(grid, x + 1, z)),
                        Math.abs(top(grid, x, z) - top(grid, x, z + 1))));
            }
        }
        return step;
    }

    /** Un VDM con contenido hasta el borde: sin fundir queda un escalón; fundido, una cuesta. */
    @Test
    void blendingTurnsTheSeamIntoASlope() {
        VdmMap plateau = map(64, (u, v, out) -> out[2] = 0.6);
        ModelGrid grid = slab(30, 0, 1, 0);
        int hard = step(apply(grid, stroke(plateau, 14, 0.0, 0, 1, 0, NORTH)).grid(), 28);
        int half = step(apply(grid, stroke(plateau, 14, 0.5, 0, 1, 0, NORTH)).grid(), 28);
        int full = step(apply(grid, stroke(plateau, 14, 1.0, 0, 1, 0, NORTH)).grid(), 28);
        assertTrue(hard >= 6, "sin fundir " + hard);
        assertTrue(half < hard && half <= 4, "al 50 % " + half);
        assertTrue(full <= half && full <= 2, "al 100 % " + full);
        assertEquals(8, top(apply(grid, stroke(plateau, 14, 1.0, 0, 1, 0, NORTH)).grid(), 0, 0), 1,
                "el centro conserva su altura");
    }

    /** El detalle fino aguanta más cerca del borde que la forma grande: eso es fundir por bandas. */
    @Test
    void theBlendKeepsDetailWhereAPlainFadeLosesIt() {
        VdmMap ribbed = map(256, (u, v, out) -> out[2] = 0.5 + 0.12 * Math.sin(u * Math.PI * 7.0));
        ModelGrid grid = slab(44, 0, 1, 0);
        ModelGrid after = apply(grid, stroke(ribbed, 24, 1.0, 0, 1, 0, NORTH)).grid();
        // A cinco bloques del borde de abajo la meseta ya ha bajado, pero las costillas siguen.
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        double sum = 0;
        for (int x = -7; x <= 7; x++) {
            int height = top(after, x, 19);
            low = Math.min(low, height);
            high = Math.max(high, height);
            sum += height;
        }
        assertTrue(sum / 15 < 11.0, "la forma grande ya baja: " + sum / 15);
        assertTrue(high - low >= 4, "las costillas (de 5,8) siguen midiendo " + (high - low));
    }

    /** Fundir ensancha el pie de la forma y deja lo de arriba como estaba; hacia dentro, redondea la boca. */
    @Test
    void blendingWeldsTheFootToTheGround() {
        ModelGrid grid = slab(30, 0, 1, 0);
        for (boolean invert : new boolean[]{false, true}) {
            VdmStroke hard = invert ? floor("penasco", 14, 0.0).inverted() : floor("penasco", 14, 0.0);
            VdmStroke soft = invert ? floor("penasco", 14, 1.0).inverted() : floor("penasco", 14, 1.0);
            ModelGrid without = apply(grid, hard).grid();
            ModelGrid with = apply(grid, soft).grid();
            int near = 0;
            int far = 0;
            for (int index = 0; index < grid.size(); index++) {
                if (with.solid(grid.x(index), grid.y(index), grid.z(index))
                        != without.solid(grid.x(index), grid.y(index), grid.z(index))) {
                    int away = invert ? -grid.y(index) : grid.y(index);
                    if (away <= 4) {
                        near++;
                    } else {
                        far++;
                    }
                }
            }
            assertTrue(near > 120, "el pie se ensancha: " + near + (invert ? " (hacia dentro)" : ""));
            assertTrue(far < near / 4, "arriba casi no cambia: " + far + " de " + near);
        }
    }

    /** En una cuesta la forma se apoya en ella: cambia lo mismo que en llano y no deja parches. */
    @ParameterizedTest
    @ValueSource(strings = {"ola", "cornisa", "arco", "seta"})
    void onASlopeItFollowsTheGround(String shape) {
        ModelGrid flat = slab(34, 0, 1, 0);
        ModelGrid slope = ModelGrid.create(-34, -34, -34, 69, 69, 69);
        for (int index = 0; index < slope.size(); index++) {
            if (slope.y(index) <= Math.floorDiv(slope.z(index), 2)) {
                slope.set(slope.x(index), slope.y(index), slope.z(index), STONE);
            }
        }
        int onFlat = apply(flat, floor(shape, 13, 0.0)).changes();
        ModelSculptor.Result result = apply(slope, floor(shape, 13, 0.0));
        assertEquals(onFlat, result.changes(), onFlat * 0.12, shape);
        assertTrue(result.removed() < onFlat * 0.03, shape + " quita " + result.removed());
    }

    @Test
    void nothingChangesOutsideTheAnnouncedBox() {
        for (String shape : VdmLibrary.names()) {
            for (double blend : new double[]{0.0, 1.0}) {
                ModelGrid grid = ModelRenderTest.hills(34, 60, 26);
                VdmStroke stroke = new VdmStroke(VdmLibrary.get(shape), 0, ModelRenderTest.top(grid, 0, 0), 0,
                        VdmFrame.of(0, 1, 0, 33.0F, 0.4), 13, 1.0, blend, false, true, 0.18, 9L);
                int[] box = stroke.box();
                ModelSculptor.Result result = apply(grid, stroke);
                assertTrue(result.changes() > 100, shape);
                for (int index = 0; index < grid.size(); index++) {
                    if (result.changed(index)) {
                        int x = grid.x(index);
                        int y = grid.y(index);
                        int z = grid.z(index);
                        assertTrue(x >= box[0] && x <= box[3] && y >= box[1] && y <= box[4] && z >= box[2]
                                && z <= box[5], shape + " cambia " + x + "," + y + "," + z + " fuera de "
                                + Arrays.toString(box));
                    }
                }
            }
        }
    }

    @Test
    void readingOnlyTheBoxGivesTheSameResult() {
        ModelGrid world = ModelRenderTest.hills(40, 60, 26);
        VdmStroke stroke = new VdmStroke(VdmLibrary.get("ola"), 0, ModelRenderTest.top(world, 0, 0), 0,
                VdmFrame.of(0, 1, 0, 20.0F, 0.0), 12, 1.0, 0.6, false, false, 0.0, 0L);
        int[] box = stroke.box();
        ModelGrid cut = ModelGrid.create(box[0], box[1], box[2], box[3] - box[0] + 1, box[4] - box[1] + 1,
                box[5] - box[2] + 1);
        for (int index = 0; index < cut.size(); index++) {
            cut.set(cut.x(index), cut.y(index), cut.z(index), world.material(cut.x(index), cut.y(index),
                    cut.z(index)));
        }
        ModelSculptor.Result whole = apply(world, stroke);
        ModelSculptor.Result part = apply(cut, stroke);
        assertEquals(whole.added(), part.added(), whole.added() * 0.01);
        assertEquals(whole.removed(), part.removed(), 12);
    }

    @Test
    void onlyTouchesWhatTheMaskAllows() {
        ModelGrid grid = slab(26, 0, 1, 0);
        for (int index = 0; index < grid.size(); index++) {
            grid.setEditable(grid.x(index), grid.y(index), grid.z(index), grid.x(index) > 0);
        }
        ModelSculptor.Result result = apply(grid, floor("penasco", 12, 0.6));
        assertTrue(result.added() > 100);
        for (int index = 0; index < grid.size(); index++) {
            assertFalse(result.changed(index) && grid.x(index) <= 0);
        }
    }

    /** Con radio pequeño las formas finas se rompen: lo que quede suelto no se pone. */
    @Test
    void smallRadiiLeaveNoCrumbs() {
        for (String shape : VdmLibrary.names()) {
            for (double radius = 3; radius <= 9; radius += 1) {
                ModelGrid grid = slab(20, 0, 1, 0);
                ModelSculptor.Result result = apply(grid, new VdmStroke(VdmLibrary.get(shape), 0, 0, 0,
                        VdmFrame.of(0, 1, 0, 61.0F, 0.2), radius, 1.0, 0.6, false, false, 0.18, (long) radius));
                assertEquals(1, ModelGrids.components(result.grid()), shape + " de radio " + radius);
            }
        }
    }

    @Test
    void theSameStrokeAlwaysGivesTheSame() {
        ModelGrid grid = ModelRenderTest.hills(30, 60, 26);
        VdmStroke stroke = new VdmStroke(VdmLibrary.get("colmillo"), 0, ModelRenderTest.top(grid, 0, 0), 0,
                VdmFrame.of(0, 1, 0, 12.0F, 0.0), 12, 1.0, 0.6, false, false, 0.18, 4L);
        assertArrayEquals(apply(grid, stroke).after(), apply(grid, stroke).after());
    }

    @Test
    void strengthStretchesTheShape() {
        ModelGrid grid = slab(40, 0, 1, 0);
        VdmStroke stroke = floor("penasco", 12, 0.0);
        int normal = top(apply(grid, stroke).grid(), 0, 0);
        int strong = top(apply(grid, stroke.withStrength(2.0)).grid(), 0, 0);
        assertEquals(normal * 2.0, strong, 3.0);
    }
}

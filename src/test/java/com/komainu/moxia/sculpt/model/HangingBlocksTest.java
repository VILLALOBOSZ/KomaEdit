package com.komainu.moxia.sculpt.model;

import com.komainu.moxia.vdm.VdmLibrary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static com.komainu.moxia.sculpt.model.ModelGrids.NO_CANCEL;
import static com.komainu.moxia.sculpt.model.ModelGrids.SAND;
import static com.komainu.moxia.sculpt.model.ModelGrids.STONE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** La arena y la grava se caen: en un voladizo, la de abajo del todo se cambia por su piedra. */
class HangingBlocksTest {
    private static final int SANDSTONE = 5;
    private static final int WATER = 6;

    private static void hold(ModelSculptor.Result result) {
        HangingBlocks.hold(result, id -> id == SAND ? SANDSTONE : id, id -> id == WATER);
    }

    private static ModelGrid desert() {
        ModelGrid grid = ModelGrid.create(-24, 0, -24, 49, 40, 49);
        ModelGrids.box(grid, -24, 0, -24, 24, 15, 24, SAND);
        return grid;
    }

    private static ModelSculptor.Result stamp(ModelGrid grid, String shape) {
        return VdmSculptor.apply(grid, new VdmStroke(VdmLibrary.get(shape), 0, 15, 0,
                VdmFrame.of(0, 1, 0, 180.0, 0.0), 14, 1.0, 0.6, false, false, 0.0, 0L), MaterialChooser.INHERIT,
                NO_CANCEL);
    }

    private static int hanging(ModelSculptor.Result result, int material) {
        ModelGrid after = result.grid();
        int count = 0;
        for (int index = 0; index < after.size(); index++) {
            int y = after.y(index);
            if (y > 0 && after.materialAt(index) == material && !after.solid(after.x(index), y - 1, after.z(index))) {
                count++;
            }
        }
        return count;
    }

    @ParameterizedTest
    @ValueSource(strings = {"seta", "arco", "cueva"})
    void noSandHangsInTheAir(String shape) {
        ModelSculptor.Result result = stamp(desert(), shape);
        int loose = hanging(result, SAND);
        assertTrue(loose > 10, shape + " sin arreglar deja " + loose + " al aire");
        hold(result);
        assertEquals(0, hanging(result, SAND));
        assertEquals(loose, hanging(result, SANDSTONE), "Solo cambia la de abajo del todo");
    }

    /** Un resultado a mano: una columna que antes era {@code before} y ahora es {@code after}, de abajo arriba. */
    private static ModelSculptor.Result column(int[] before, int[] after) {
        ModelGrid grid = ModelGrid.create(0, 0, 0, 1, before.length, 1);
        for (int y = 0; y < before.length; y++) {
            grid.set(0, y, 0, before[y]);
        }
        return new ModelSculptor.Result(grid, after, 0, 0, 0);
    }

    @Test
    void sandThatWasAlreadyFloatingStays() {
        ModelSculptor.Result result = column(new int[]{STONE, 0, SAND, 0}, new int[]{STONE, 0, SAND, SAND});
        hold(result);
        assertEquals(SAND, result.after()[2]);
    }

    @Test
    void sandAlsoFallsThroughWater() {
        ModelSculptor.Result result = column(new int[]{STONE, STONE, SAND}, new int[]{STONE, WATER, SAND});
        hold(result);
        assertEquals(SANDSTONE, result.after()[2]);
    }

    @Test
    void theMaskStillRules() {
        ModelSculptor.Result result = column(new int[]{STONE, STONE, SAND}, new int[]{STONE, 0, SAND});
        result.before().setEditable(0, 2, 0, false);
        hold(result);
        assertEquals(SAND, result.after()[2]);
    }

    /** Lo que hay bajo la caja no se ha leído: no se toca. */
    @Test
    void theFirstLayerIsLeftAlone() {
        ModelSculptor.Result result = column(new int[]{0, 0}, new int[]{SAND, SAND});
        hold(result);
        assertEquals(SAND, result.after()[0]);
        assertEquals(SAND, result.after()[1]);
    }

    @ParameterizedTest
    @CsvSource({"sand,sandstone", "suspicious_sand,sandstone", "red_sand,red_sandstone", "gravel,andesite",
            "suspicious_gravel,andesite", "white_concrete_powder,white_concrete",
            "light_blue_concrete_powder,light_blue_concrete"})
    void everyFallingBlockHasItsStone(String falling, String firm) {
        assertEquals("minecraft:" + firm, HangingBlocks.firm("minecraft:" + falling));
    }

    @ParameterizedTest
    @ValueSource(strings = {"stone", "sandstone", "white_concrete", "soul_sand", "grass_block", "anvil"})
    void theRestStays(String block) {
        assertNull(HangingBlocks.firm("minecraft:" + block));
    }
}

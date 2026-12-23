package com.komainu.moxia.sculpt.model;

import com.komainu.moxia.terrain.SurfacePalette;
import com.komainu.moxia.vdm.VdmLibrary;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.komainu.moxia.sculpt.model.ModelGrids.NO_CANCEL;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VdmPaintTest {
    private final List<String> ids = new ArrayList<>(List.of("aire", "piedra", "hierba", "tierra", "arena"));

    private int id(String block) {
        if (!ids.contains(block)) {
            ids.add(block);
        }
        return ids.indexOf(block);
    }

    private ModelSculptor.Result paint(ModelGrid grid, String shape, String palette) {
        ModelSculptor.Result result = VdmSculptor.apply(grid, new VdmStroke(VdmLibrary.get(shape), 0, 5, 0,
                VdmFrame.of(0, 1, 0, 180.0, 0.0), 14, 1.0, 0.6, false, false, 0.0, 0L), MaterialChooser.INHERIT, NO_CANCEL);
        VdmPaint.apply(result, SurfacePalette.parse(palette), this::id);
        return result;
    }

    /** La paleta de superficie sobre una forma con voladizo: hierba arriba, tierra debajo y piedra en los lados. */
    @Test
    void grassOnTopAndStoneOnTheSides() {
        ModelGrid grid = ModelGrids.plane(24, 34, 6);
        ModelSculptor.Result result = paint(grid, "seta", "natural");
        ModelGrid after = result.grid();
        int top = ModelRenderTest.top(after, 0, 0);
        assertEquals("minecraft:grass_block", ids.get(after.material(0, top, 0)));
        assertEquals("minecraft:dirt", ids.get(after.material(0, top - 2, 0)));
        assertEquals("minecraft:stone", ids.get(after.material(0, top - 6, 0)));
        int stone = 0;
        int sides = 0;
        for (int index = 0; index < after.size(); index++) {
            int x = after.x(index);
            int y = after.y(index);
            int z = after.z(index);
            if (result.changed(index) && y > 8 && after.solid(x, y + 1, z) && after.solid(x, y - 1, z)
                    && (!after.solid(x + 1, y, z) || !after.solid(x - 1, y, z))) {
                sides++;
                String block = ids.get(after.materialAt(index));
                stone += block.equals("minecraft:stone") || block.equals("minecraft:andesite") ? 1 : 0;
            }
        }
        assertTrue(sides > 40 && stone > sides * 0.8, stone + " de " + sides + " en los lados son de piedra");
    }

    @Test
    void whatWasThereKeepsItsBlock() {
        ModelGrid grid = ModelGrids.plane(24, 34, 6);
        ModelSculptor.Result result = paint(grid, "arco", "desierto");
        for (int index = 0; index < grid.size(); index++) {
            if (grid.materialAt(index) != ModelGrid.FREE) {
                assertEquals(grid.materialAt(index), result.after()[index]);
            } else if (result.after()[index] != ModelGrid.FREE) {
                assertTrue(ids.get(result.after()[index]).contains("sand"), ids.get(result.after()[index]));
            }
        }
    }

    /** La cumbre en porcentaje va entre lo más bajo y lo más alto de la forma. */
    @Test
    void theSnowGoesOnTheTopPart() {
        ModelSculptor.Result result = paint(ModelGrids.plane(24, 40, 6), "penasco",
                "natural,cumbre:snow_block@70%");
        ModelGrid after = result.grid();
        assertEquals("minecraft:snow_block", ids.get(after.material(0, ModelRenderTest.top(after, 0, 0), 0)));
        for (int index = 0; index < after.size(); index++) {
            if (result.changed(index) && after.y(index) < 11) {
                assertTrue(!ids.get(after.materialAt(index)).equals("minecraft:snow_block"));
            }
        }
    }
}

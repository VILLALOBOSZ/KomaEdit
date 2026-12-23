package com.komainu.moxia.studio.ui;

import com.komainu.moxia.blueprint.BlueprintThumbnail;
import com.komainu.moxia.sculpt.model.MaterialChooser;
import com.komainu.moxia.sculpt.model.ModelGrid;
import com.komainu.moxia.sculpt.model.VdmFrame;
import com.komainu.moxia.sculpt.model.VdmSculptor;
import com.komainu.moxia.sculpt.model.VdmStroke;
import com.komainu.moxia.vdm.VdmMap;

/**
 * La miniatura de un VDM: el mismo pincel sobre un trozo de suelo llano. Los que se hunden (una cueva) salen cortados
 * por la mitad, para verlos por dentro.
 */
final class VdmThumbnails {
    private static final int RADIUS = 11;
    private static final int GRASS = 1;
    private static final int DIRT = 2;
    private static final int STONE = 3;
    private static final int ROCK = 4;
    private static final int DIRT_LAYERS = 2;

    private VdmThumbnails() {
    }

    static BlueprintThumbnail.Grid grid(VdmMap map) {
        // La miniatura mira desde el sureste: con la parte de arriba hacia el sur se ve el lado que vuela.
        VdmStroke stroke = new VdmStroke(map, 0, 0, 0, VdmFrame.of(0, 1, 0, 0.0, 0.0), RADIUS, 1.0, 0.6, false,
                false, 0.0, 0L);
        int[] box = stroke.box();
        ModelGrid flat = ModelGrid.create(box[0], box[1], box[2], box[3] - box[0] + 1, box[4] - box[1] + 1,
                box[5] - box[2] + 1);
        for (int y = box[1]; y <= 0; y++) {
            for (int z = box[2]; z <= box[5]; z++) {
                for (int x = box[0]; x <= box[3]; x++) {
                    flat.set(x, y, z, y == 0 ? GRASS : y >= -DIRT_LAYERS ? DIRT : STONE);
                }
            }
        }
        MaterialChooser rock = (x, y, z, inherited, covered) -> ROCK;
        ModelGrid stamped = VdmSculptor.apply(flat, stroke, rock, () -> { }).grid();
        int[] low = {-2, -1, -2};
        int[] high = {2, 1, 2};
        for (int index = 0; index < stamped.size(); index++) {
            int x = stamped.x(index);
            int y = stamped.y(index);
            int z = stamped.z(index);
            if (stamped.solid(x, y, z) != flat.solid(x, y, z)) {
                low = new int[]{Math.min(low[0], x - 2), Math.min(low[1], y - 1), Math.min(low[2], z - 2)};
                high = new int[]{Math.max(high[0], x + 2), Math.max(high[1], y), Math.max(high[2], z + 2)};
            }
        }
        boolean cut = -low[1] > high[1];
        BlueprintThumbnail.Grid grid = new BlueprintThumbnail.Grid(high[0] - low[0] + 1, high[1] - low[1] + 1,
                high[2] - low[2] + 1);
        for (int y = Math.max(low[1], box[1]); y <= Math.min(high[1], box[4]); y++) {
            for (int z = Math.max(low[2], box[2]); z <= Math.min(cut ? 0 : high[2], box[5]); z++) {
                for (int x = Math.max(low[0], box[0]); x <= Math.min(high[0], box[3]); x++) {
                    if (stamped.solid(x, y, z)) {
                        grid.set(x - low[0], y - low[1], z - low[2], color(stamped.material(x, y, z)));
                    }
                }
            }
        }
        return grid;
    }

    private static int color(int material) {
        return switch (material) {
            case GRASS -> ChoiceThumbnails.GRASS;
            case DIRT -> ChoiceThumbnails.DIRT;
            case STONE -> ChoiceThumbnails.color("minecraft:stone");
            default -> ChoiceThumbnails.color("minecraft:andesite");
        };
    }
}

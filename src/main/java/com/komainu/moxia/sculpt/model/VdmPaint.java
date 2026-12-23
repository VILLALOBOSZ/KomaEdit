package com.komainu.moxia.sculpt.model;

import com.komainu.moxia.terrain.SurfacePalette;
import com.komainu.moxia.terrain.TerrainColumns;

import java.util.function.ToIntFunction;

/**
 * Las paletas de superficie del terreno ({@code natural}, {@code mesa}…) sobre una forma con voladizos: hierba donde
 * se puede pisar, piedra en los lados y por debajo. Solo pinta lo que ha aparecido.
 */
final class VdmPaint {
    /** Bloques que se miran hacia arriba para saber lo hondo que está uno; ninguna paleta distingue más. */
    private static final int DEEPEST = 24;

    private VdmPaint() {
    }

    /** @param id número de cada bloque en la tabla de la pasada */
    static void apply(ModelSculptor.Result result, SurfacePalette palette, ToIntFunction<String> id) {
        ModelGrid grid = result.before();
        int[] after = result.after();
        float[] mass = new float[after.length];
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int index = 0; index < after.length; index++) {
            mass[index] = after[index] != ModelGrid.FREE ? 1.0F : 0.0F;
            if (appeared(grid, after, index)) {
                lowest = Math.min(lowest, grid.y(index));
                highest = Math.max(highest, grid.y(index));
            }
        }
        if (highest < lowest) {
            return;
        }
        SurfacePalette fitted = palette.forRange(lowest, highest);
        float[] soft = ModelFields.gaussian(grid, mass, 1.2);
        int layer = grid.sizeX * grid.sizeZ;
        for (int index = 0; index < after.length; index++) {
            if (!appeared(grid, after, index)) {
                continue;
            }
            int x = grid.x(index);
            int y = grid.y(index);
            int z = grid.z(index);
            int depth = 0;
            for (int above = index + layer; depth < DEEPEST && above < after.length
                    && after[above] != ModelGrid.FREE; above += layer) {
                depth++;
            }
            String block = fitted.material(x, y, z, depth, new SurfacePalette.Column(y + depth,
                    slope(grid, soft, x, y, z), TerrainColumns.NONE, null, null));
            after[index] = id.applyAsInt(block);
        }
    }

    private static boolean appeared(ModelGrid grid, int[] after, int index) {
        return grid.material[index] == ModelGrid.FREE && after[index] != ModelGrid.FREE;
    }

    /** Grados entre la superficie de al lado y el suelo: 0 llano, 90 pared, 180 techo. */
    private static double slope(ModelGrid grid, float[] soft, int x, int y, int z) {
        double east = ModelFields.at(grid, soft, x - 1, y, z) - ModelFields.at(grid, soft, x + 1, y, z);
        double up = ModelFields.at(grid, soft, x, y - 1, z) - ModelFields.at(grid, soft, x, y + 1, z);
        double south = ModelFields.at(grid, soft, x, y, z - 1) - ModelFields.at(grid, soft, x, y, z + 1);
        double length = Math.sqrt(east * east + up * up + south * south);
        return length < 1.0E-6 ? 0.0 : Math.toDegrees(Math.acos(Math.clamp(up / length, -1.0, 1.0)));
    }
}

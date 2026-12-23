package com.komainu.moxia.sculpt.model;

import java.util.Map;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;

/**
 * La arena, la grava y el cemento en polvo se caen si se quedan sin nada debajo, y lo que cae ya no vuelve con
 * //undo. En un voladizo, el bloque de abajo del todo se cambia por su piedra, que sujeta a los de encima.
 */
final class HangingBlocks {
    private static final String POWDER = "_concrete_powder";
    private static final Map<String, String> FIRM = Map.of(
            "minecraft:sand", "minecraft:sandstone",
            "minecraft:suspicious_sand", "minecraft:sandstone",
            "minecraft:red_sand", "minecraft:red_sandstone",
            "minecraft:gravel", "minecraft:andesite",
            "minecraft:suspicious_gravel", "minecraft:andesite");

    private HangingBlocks() {
    }

    /**
     * Solo toca lo que ha quedado al aire con esta pasada y lo que deja tocar la máscara.
     *
     * @param firm   el bloque que no se cae de cada uno; el mismo número si no se cae
     * @param liquid si un número es agua o lava, que no sujetan
     */
    static void hold(ModelSculptor.Result result, IntUnaryOperator firm, IntPredicate liquid) {
        ModelGrid grid = result.before();
        int[] after = result.after();
        int layer = grid.sizeX * grid.sizeZ;
        for (int index = layer; index < after.length; index++) {
            int below = index - layer;
            if (after[index] == ModelGrid.FREE || !grid.editable[index]
                    || after[below] != ModelGrid.FREE && !liquid.test(after[below])
                    || !result.changed(index) && !result.changed(below)) {
                continue;
            }
            after[index] = firm.applyAsInt(after[index]);
        }
    }

    /** La piedra de un bloque que se cae, o {@code null} si no se cae. */
    static String firm(String block) {
        return block.endsWith(POWDER) ? block.substring(0, block.length() - "_powder".length()) : FIRM.get(block);
    }
}

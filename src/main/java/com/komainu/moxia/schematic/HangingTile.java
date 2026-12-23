package com.komainu.moxia.schematic;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;

/**
 * El bloque en que van los marcos, los cuadros y los nudos de correa. Lo guardan en sus datos ({@code TileX/Y/Z}) además
 * de la posición, y al colocarlos Minecraft y WorldEdit miran ese bloque: dejar el del mundo donde se guardó el esquema
 * los mandaba allí. En {@link SchematicData} va siempre desde la esquina mínima, como todo lo demás.
 */
final class HangingTile {
    /** La posición está a medio bloque como mucho del centro del suyo (los cuadros de lado par, justo a medio). */
    private static final double NEAR = 1.0;

    private HangingTile() {
    }

    /** El bloque que dicen los datos, o {@code null} si no llevan ninguno. */
    static int[] of(NbtCompound data) {
        if (!data.contains("TileX", NbtElement.NUMBER_TYPE) || !data.contains("TileY", NbtElement.NUMBER_TYPE)
                || !data.contains("TileZ", NbtElement.NUMBER_TYPE)) {
            return null;
        }
        return new int[]{data.getInt("TileX"), data.getInt("TileY"), data.getInt("TileZ")};
    }

    static void put(NbtCompound data, int[] tile) {
        data.putInt("TileX", tile[0]);
        data.putInt("TileY", tile[1]);
        data.putInt("TileZ", tile[2]);
    }

    /** {@code tile} (puede ser {@code null}) movido {@code -x, -y, -z}. */
    static int[] minus(int[] tile, int x, int y, int z) {
        return tile == null ? null : new int[]{tile[0] - x, tile[1] - y, tile[2] - z};
    }

    /**
     * Deja en {@code data} el bloque desde la esquina mínima: el primero de {@code candidates} que está junto a la
     * posición (también desde la esquina), el que ya había si lo está, o el bloque de la posición. Sin bloque en los
     * datos no hace nada.
     */
    static void settle(NbtCompound data, double x, double y, double z, int[]... candidates) {
        int[] own = of(data);
        if (own == null) {
            return;
        }
        for (int[] candidate : candidates) {
            if (candidate != null && near(candidate, x, y, z)) {
                put(data, candidate);
                return;
            }
        }
        if (!near(own, x, y, z)) {
            put(data, new int[]{(int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)});
        }
    }

    private static boolean near(int[] tile, double x, double y, double z) {
        return Math.abs(tile[0] + 0.5 - x) <= NEAR && Math.abs(tile[1] + 0.5 - y) <= NEAR
                && Math.abs(tile[2] + 0.5 - z) <= NEAR;
    }
}

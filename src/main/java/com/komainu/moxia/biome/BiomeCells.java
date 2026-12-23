package com.komainu.moxia.biome;

import com.komainu.moxia.edit.EditLimits;
import com.komainu.moxia.edit.PackedBlockPlan;
import com.komainu.moxia.progress.ProgressLine;
import it.unimi.dsi.fastutil.longs.LongArrays;
import it.unimi.dsi.fastutil.longs.LongComparator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/**
 * Celdas de bioma que toca una zona, sin Minecraft. Minecraft guarda el bioma en celdas de 4×4×4 bloques: una celda
 * cambia entera si tiene al menos un bloque dentro de la zona. Cada celda se representa por su bloque de origen
 * (las coordenadas múltiplos de 4) empaquetado con {@link PackedBlockPlan#pack}.
 */
public final class BiomeCells {
    public static final int SIZE = 4;
    /**
     * Celdas como mucho de una pasada, también para quien no tiene límite: todas van en memoria mientras se pintan, y lo
     * que había en cada una, en el historial.
     */
    public static final long MAX_CELLS = 16_000_000L;

    private BiomeCells() {
    }

    /** Si un bloque está dentro de la zona (selección y máscara). */
    @FunctionalInterface
    public interface Inside {
        boolean test(int x, int y, int z);
    }

    /**
     * Las celdas de una zona, chunk a chunk y de abajo arriba: las escrituras van seguidas en la misma sección.
     *
     * @param box      caja a recorrer ({@code minX, minY, minZ, maxX, maxY, maxZ})
     * @param inside   {@code null}: toda la caja
     * @param vertical relleno vertical: cada columna de celdas tocada se pinta de {@code minY} a {@code maxY}
     * @param limit    celdas como mucho; se mira antes de guardarlas, que una caja grande no cabe en la memoria
     */
    public static long[] cells(int[] box, Inside inside, boolean vertical, int minY, int maxY, long limit,
                               Runnable checkCancelled) {
        if (box[3] < box[0] || box[4] < box[1] || box[5] < box[2]) {
            return new long[0];
        }
        int low = cell(vertical ? minY : box[1]);
        int high = cell(vertical ? maxY : box[4]);
        if (inside == null) {
            return box(new int[]{cell(box[0]), low, cell(box[2]), cell(box[3]), high, cell(box[5])}, limit,
                    checkCancelled);
        }
        // Con relleno vertical se guarda una entrada por columna de celdas, y cuenta por la columna entera.
        int height = vertical ? high - low + 1 : 1;
        LongOpenHashSet found = new LongOpenHashSet();
        for (int y = box[1]; y <= box[4]; y++) {
            for (int z = box[2]; z <= box[5]; z++) {
                checkCancelled.run();
                for (int x = box[0]; x <= box[3]; x++) {
                    if (inside.test(x, y, z) && found.add(PackedBlockPlan.pack(cell(x) * SIZE,
                            vertical ? 0 : cell(y) * SIZE, cell(z) * SIZE)) && (long) found.size() * height > limit) {
                        throw new IllegalArgumentException("La zona pasa de " + ProgressLine.group(limit)
                                + " celdas de bioma (de 4×4×4 bloques), el máximo por edición: pártela en trozos");
                    }
                }
            }
        }
        long[] result = found.toLongArray();
        if (vertical) {
            long[] columns = result;
            result = new long[columns.length * height];
            int next = 0;
            for (long column : columns) {
                for (int cy = low; cy <= high; cy++) {
                    result[next++] = PackedBlockPlan.pack(PackedBlockPlan.unpackX(column), cy * SIZE,
                            PackedBlockPlan.unpackZ(column));
                }
            }
        }
        LongArrays.quickSort(result, (LongComparator) (a, b) -> {
            int byChunk = Long.compare(chunk(a), chunk(b));
            return byChunk != 0 ? byChunk : Long.compare(order(a), order(b));
        });
        return result;
    }

    /** Todas las celdas de una caja (en coordenadas de celda): se sabe cuántas son, así que van directas a su sitio. */
    private static long[] box(int[] cells, long limit, Runnable checkCancelled) {
        long count = (long) (cells[3] - cells[0] + 1) * (cells[4] - cells[1] + 1) * (cells[5] - cells[2] + 1);
        if (count > limit) {
            throw new IllegalArgumentException("La zona tiene " + ProgressLine.group(count)
                    + " celdas de bioma (de 4×4×4 bloques) y el máximo por edición es " + ProgressLine.group(limit)
                    + ": pártela en " + EditLimits.parts(count, limit) + " trozos");
        }
        long[] result = new long[(int) count];
        int next = 0;
        for (int chunkX = cells[0] >> 2; chunkX <= cells[3] >> 2; chunkX++) {
            for (int chunkZ = cells[2] >> 2; chunkZ <= cells[5] >> 2; chunkZ++) {
                checkCancelled.run();
                for (int cy = cells[1]; cy <= cells[4]; cy++) {
                    for (int cz = Math.max(cells[2], chunkZ << 2); cz <= Math.min(cells[5], (chunkZ << 2) + 3); cz++) {
                        for (int cx = Math.max(cells[0], chunkX << 2); cx <= Math.min(cells[3], (chunkX << 2) + 3);
                             cx++) {
                            result[next++] = PackedBlockPlan.pack(cx * SIZE, cy * SIZE, cz * SIZE);
                        }
                    }
                }
            }
        }
        return result;
    }

    /** Celdas con algún bloque a menos de {@code radius} del centro (el pincel). */
    public static long[] sphere(int centerX, int centerY, int centerZ, int radius, boolean vertical, int minY,
                                int maxY, Inside extra) {
        int[] box = {centerX - radius, Math.max(minY, centerY - radius), centerZ - radius, centerX + radius,
                Math.min(maxY, centerY + radius), centerZ + radius};
        long radiusSquared = (long) radius * radius;
        return cells(box, (x, y, z) -> {
            long dx = x - centerX;
            long dy = y - centerY;
            long dz = z - centerZ;
            return dx * dx + dy * dy + dz * dz <= radiusSquared && (extra == null || extra.test(x, y, z));
        }, vertical, minY, maxY, MAX_CELLS, () -> {
        });
    }

    static int cell(int block) {
        return Math.floorDiv(block, SIZE);
    }

    private static long chunk(long packed) {
        return ((long) (PackedBlockPlan.unpackX(packed) >> 4) << 32)
                ^ (PackedBlockPlan.unpackZ(packed) >> 4 & 0xFFFFFFFFL);
    }

    private static long order(long packed) {
        return ((long) PackedBlockPlan.unpackY(packed) << 40) ^ ((long) PackedBlockPlan.unpackZ(packed) << 20)
                ^ (PackedBlockPlan.unpackX(packed) & 0xFFFFF);
    }
}

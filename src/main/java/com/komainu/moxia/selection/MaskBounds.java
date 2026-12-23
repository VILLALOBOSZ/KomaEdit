package com.komainu.moxia.selection;

import com.komainu.moxia.performance.LoadedRay;
import com.sk89q.worldedit.math.BlockVector3;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * La caja más pequeña con los bloques de una región que cumplen una máscara ({@code sel encapsulate}). No carga chunks:
 * mirar una región sin cargar los cargaba (o generaba) todos en el mismo tick, 26 s de servidor parado para 1000×1000
 * columnas. No conoce Minecraft: los chunks y la máscara llegan de fuera.
 */
public final class MaskBounds {
    private MaskBounds() {
    }

    /** Las dos esquinas, o ninguna si nada cumple la máscara. */
    public record Result(BlockVector3 minimum, BlockVector3 maximum) {
        public boolean isEmpty() {
            return minimum == null;
        }
    }

    /**
     * @param margin lo que la máscara puede mirar alrededor de cada bloque
     * @return vacío si hace falta un chunk sin cargar: hay que leer la región por tramos
     */
    public static Optional<Result> scan(Iterable<BlockVector3> region, int minY, int maxY, int margin,
                                        LoadedRay.Loaded chunks, Predicate<BlockVector3> mask) {
        BlockVector3 minimum = null;
        BlockVector3 maximum = null;
        LongOpenHashSet loaded = new LongOpenHashSet();
        long last = Long.MIN_VALUE;
        for (BlockVector3 position : region) {
            long chunk = (long) (position.x() >> 4) << 32 | position.z() >> 4 & 0xFFFFFFFFL;
            if (chunk != last && loaded.add(chunk) && !around(position.x() >> 4, position.z() >> 4, margin, chunks)) {
                return Optional.empty();
            }
            last = chunk;
            if (position.y() < minY || position.y() > maxY || !mask.test(position)) {
                continue;
            }
            minimum = minimum == null ? position : minimum.getMinimum(position);
            maximum = maximum == null ? position : maximum.getMaximum(position);
        }
        return Optional.of(new Result(minimum, maximum));
    }

    /** Si están cargados el chunk y los que toca la máscara mirando {@code margin} bloques más allá. */
    private static boolean around(int chunkX, int chunkZ, int margin, LoadedRay.Loaded chunks) {
        int reach = margin + 15 >> 4;
        for (int z = chunkZ - reach; z <= chunkZ + reach; z++) {
            for (int x = chunkX - reach; x <= chunkX + reach; x++) {
                if (!chunks.test(x, z)) {
                    return false;
                }
            }
        }
        return true;
    }
}

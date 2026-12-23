package com.komainu.moxia.selection;

import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.CuboidRegion;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code sel encapsulate}: la caja de lo que cumple la máscara, sin leer nunca un chunk que no esté cargado. */
class MaskBoundsTest {
    /** Un mundo con los chunks de X menor que {@code loadedUntil} cargados; apunta los demás que se le hacen leer. */
    private static final class World {
        private final int loadedUntil;
        private final int reach;
        private final Set<Long> forced = new HashSet<>();

        private World(int loadedUntil, int reach) {
            this.loadedUntil = loadedUntil;
            this.reach = reach;
        }

        private boolean loaded(int chunkX, int chunkZ) {
            return chunkX < loadedUntil;
        }

        /** La máscara: hay piedra en (3, 64, 5) y en (40, 66, 9); lee también {@code reach} bloques alrededor. */
        private boolean stone(BlockVector3 position) {
            for (int offset = -reach; offset <= reach; offset += Math.max(1, 2 * reach)) {
                int chunkX = position.x() + offset >> 4;
                if (!loaded(chunkX, position.z() >> 4)) {
                    forced.add((long) chunkX << 32 | position.z() >> 4 & 0xFFFFFFFFL);
                }
            }
            return position.equals(BlockVector3.at(3, 64, 5)) || position.equals(BlockVector3.at(40, 66, 9));
        }

        private Optional<MaskBounds.Result> scan(CuboidRegion region) {
            return MaskBounds.scan(region, -64, 319, reach, this::loaded, this::stone);
        }
    }

    private static CuboidRegion box(int maxX) {
        return new CuboidRegion(BlockVector3.at(0, 60, 0), BlockVector3.at(maxX, 70, 15));
    }

    @Test
    void adjustsToWhatTheMaskAccepts() {
        World world = new World(1_000, 0);
        MaskBounds.Result found = world.scan(box(63)).orElseThrow();
        assertEquals(BlockVector3.at(3, 64, 5), found.minimum());
        assertEquals(BlockVector3.at(40, 66, 9), found.maximum());
        assertTrue(MaskBounds.scan(box(63), -64, 319, 0, world::loaded, position -> false).orElseThrow().isEmpty());
        assertTrue(MaskBounds.scan(box(63), 65, 65, 0, world::loaded, world::stone).orElseThrow().isEmpty(),
                "fuera de la altura del mundo no se mira");
    }

    @Test
    void neverReadsAnUnloadedChunk() {
        World world = new World(2, 0);
        assertTrue(world.scan(box(999)).isEmpty(), "hay que leerla por tramos");
        assertEquals(Set.of(), world.forced);
    }

    @Test
    void theNeighboursTheMaskLooksAtCountToo() {
        // Todo lo seleccionado está cargado, pero la máscara mira un bloque más allá, en un chunk que no lo está.
        World world = new World(2, 1);
        assertTrue(world.scan(box(31)).isEmpty());
        assertEquals(Set.of(), world.forced);
        assertTrue(world.scan(box(15)).isPresent());
    }
}

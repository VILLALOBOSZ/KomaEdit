package com.komainu.moxia.biome;

import com.komainu.moxia.edit.PackedBlockPlan;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** El pintado de biomas por turnos en un mundo que descarga entre turnos lo que nadie mira. */
class BiomeRunTest {
    /** Como WorldEdit: al cerrar manda los chunks tocados desde el principio de la sesión, y si falta uno, falla. */
    private static final class World implements BiomeRun.Canvas {
        private final Set<Long> loaded = new HashSet<>();
        private final Set<Long> touched = new HashSet<>();
        private final Set<Long> sent = new HashSet<>();
        private final Set<Long> painted = new HashSet<>();

        private static long chunk(long cell) {
            return (long) (PackedBlockPlan.unpackX(cell) >> 4) << 32
                    | PackedBlockPlan.unpackZ(cell) >> 4 & 0xFFFFFFFFL;
        }

        @Override
        public void paint(long cell) {
            loaded.add(chunk(cell));
            touched.add(chunk(cell));
            painted.add(cell);
        }

        @Override
        public void flush() {
            if (!loaded.containsAll(touched)) {
                throw new NullPointerException("chunk");
            }
            sent.addAll(touched);
            touched.clear();
        }

        private void unload() {
            loaded.clear();
        }
    }

    @Test
    void whatIsPaintedIsClosedBeforeItsChunksUnload() {
        // 512×16×512 bloques: 1 024 chunks de 64 celdas; cada turno pinta dos tandas.
        long[] cells = BiomeCells.cells(new int[]{0, 64, 0, 511, 79, 511}, null, false, -64, 319,
                BiomeCells.MAX_CELLS, () -> {
        });
        World world = new World();
        BiomeRun run = new BiomeRun(cells, world);
        long[] now = {0};
        int turns = 0;
        boolean more = true;
        while (more) {
            now[0] = 0;
            more = run.step(2, () -> now[0]++);
            world.unload();
            turns++;
        }
        assertTrue(turns > 100, "repartido en " + turns + " turnos");
        assertEquals(cells.length, world.painted.size());
        assertEquals(cells.length, run.index());
        assertEquals(1_024, world.sent.size(), "los jugadores reciben todos los chunks");
        assertTrue(world.touched.isEmpty());
    }

    @Test
    void aTurnWithoutTimeDoesNothing() {
        World world = new World();
        BiomeRun run = new BiomeRun(new long[]{PackedBlockPlan.pack(0, 64, 0)}, world);
        assertTrue(run.step(0, () -> 5));
        assertTrue(world.painted.isEmpty());
        assertFalse(run.step(10, () -> 5));
    }
}

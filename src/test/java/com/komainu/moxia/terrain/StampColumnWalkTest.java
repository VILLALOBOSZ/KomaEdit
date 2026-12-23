package com.komainu.moxia.terrain;

import org.junit.jupiter.api.Test;

import java.util.BitSet;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Capturar un sello de una zona con chunks sin cargar (300 × 300, o tras alejarse): la altura del mapa de un chunk
 * sin cargar es el fondo del mundo, así que sus columnas salían «sin suelo» y el sello tenía huecos planos.
 */
class StampColumnWalkTest {
    @Test
    void everyColumnIsReadWithItsChunkLoaded() {
        Set<Long> loaded = new HashSet<>();
        int[] loads = {0};
        int[] blind = {0};
        int[] reads = {0};
        StampColumnWalk.World world = new StampColumnWalk.World() {
            @Override
            public boolean loaded(int chunkX, int chunkZ) {
                return loaded.contains(key(chunkX, chunkZ));
            }

            @Override
            public void load(int chunkX, int chunkZ) {
                loads[0]++;
                loaded.add(key(chunkX, chunkZ));
            }

            @Override
            public void read(int x, int z, int column, int row) {
                reads[0]++;
                if (!loaded.contains(key(x >> 4, z >> 4))) {
                    blind[0]++;
                }
            }
        };
        // 48 × 48 columnas desde (-16, -16): nueve chunks, con coordenadas negativas.
        int total = 48 * 48;
        int next = 0;
        int ticks = 0;
        while (next < total) {
            next = StampColumnWalk.step(next, total, 48, -16, -16, world, () -> false);
            ticks++;
            assertTrue(ticks < 100, "no avanza");
        }
        assertEquals(total, reads[0]);
        assertEquals(0, blind[0], "ninguna columna se lee con su chunk sin cargar");
        assertEquals(9, loads[0], "cada chunk se carga una vez");
        assertEquals(9, ticks, "un chunk cargado y leído por tick");
    }

    /**
     * Iba por filas de toda la selección: con chunks que el servidor suelta enseguida (lejos de los jugadores), cada
     * fila los volvía a cargar todos. Un sello de 512 × 512 pedía sus chunks 16 veces.
     */
    @Test
    void aBigStampLoadsEachChunkOnce() {
        long[] current = {Long.MIN_VALUE};
        int[] loads = {0};
        int size = 200;
        BitSet seen = new BitSet(size * size);
        StampColumnWalk.World world = new StampColumnWalk.World() {
            @Override
            public boolean loaded(int chunkX, int chunkZ) {
                return current[0] == key(chunkX, chunkZ);
            }

            @Override
            public void load(int chunkX, int chunkZ) {
                loads[0]++;
                current[0] = key(chunkX, chunkZ);
            }

            @Override
            public void read(int x, int z, int column, int row) {
                assertEquals(current[0], key(x >> 4, z >> 4), "se lee con su chunk cargado");
                assertEquals(x, -7 + column);
                assertEquals(z, 5 + row);
                assertFalse(seen.get(row * size + column), "cada columna, una vez");
                seen.set(row * size + column);
            }
        };
        int next = 0;
        int ticks = 0;
        while (next < size * size) {
            next = StampColumnWalk.step(next, size * size, size, -7, 5, world, () -> true);
            assertTrue(++ticks < 100_000, "no avanza");
        }
        assertEquals(size * size, seen.cardinality(), "todas las columnas");
        // De x = -7 a 192 y de z = 5 a 204: 14 × 13 chunks.
        assertEquals(14 * 13, loads[0], "cada chunk se carga una vez");
    }

    private static long key(int chunkX, int chunkZ) {
        return (long) chunkX << 32 | (chunkZ & 0xFFFFFFFFL);
    }
}

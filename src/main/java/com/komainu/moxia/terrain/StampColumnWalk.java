package com.komainu.moxia.terrain;

import java.util.function.BooleanSupplier;

/**
 * El recorrido de las columnas al capturar un sello, repartido entre ticks: chunk a chunk, cada uno entero de una vez
 * (256 columnas como mucho). Antes de leer un chunk se carga si falta: su altura del mapa sería el fondo del mundo y sus
 * columnas saldrían «sin suelo», con huecos en el sello. Tras cargar uno se para hasta el tick siguiente. Java puro: el
 * mundo llega por {@link World}.
 *
 * <p>Iba por filas de toda la selección: los chunks lejos de los jugadores, que el servidor suelta enseguida, se volvían
 * a cargar en cada fila.</p>
 */
final class StampColumnWalk {
    private StampColumnWalk() {
    }

    interface World {
        boolean loaded(int chunkX, int chunkZ);

        /** Carga (o genera) el chunk en el hilo del servidor. */
        void load(int chunkX, int chunkZ);

        void read(int x, int z, int column, int row);
    }

    /**
     * Sigue leyendo chunks, con {@code next} columnas ya leídas, hasta acabar, cargar uno o pasar el plazo.
     *
     * @return las columnas leídas ({@code total} si ha acabado)
     */
    static int step(int next, int total, int sizeX, int minimumX, int minimumZ, World world, BooleanSupplier late) {
        int maximumX = minimumX + sizeX - 1;
        int maximumZ = minimumZ + total / sizeX - 1;
        int passed = 0;
        for (int chunkZ = minimumZ >> 4; chunkZ <= maximumZ >> 4; chunkZ++) {
            int fromZ = Math.max(minimumZ, chunkZ << 4);
            int toZ = Math.min(maximumZ, (chunkZ << 4) + 15);
            for (int chunkX = minimumX >> 4; chunkX <= maximumX >> 4; chunkX++) {
                int fromX = Math.max(minimumX, chunkX << 4);
                int toX = Math.min(maximumX, (chunkX << 4) + 15);
                passed += (toX - fromX + 1) * (toZ - fromZ + 1);
                if (passed <= next) {
                    continue;
                }
                boolean loaded = world.loaded(chunkX, chunkZ);
                if (!loaded) {
                    world.load(chunkX, chunkZ);
                }
                for (int z = fromZ; z <= toZ; z++) {
                    for (int x = fromX; x <= toX; x++) {
                        world.read(x, z, x - minimumX, z - minimumZ);
                    }
                }
                if (!loaded || late.getAsBoolean()) {
                    return passed;
                }
            }
        }
        return total;
    }
}

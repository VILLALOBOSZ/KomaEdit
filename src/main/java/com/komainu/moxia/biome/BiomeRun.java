package com.komainu.moxia.biome;

import java.util.function.LongSupplier;

/**
 * El recorrido de un pintado de biomas por turnos, sin Minecraft. Lo que se pinta en un turno se cierra en el mismo
 * turno, con sus chunks todavía cargados: al cerrar una sesión, WorldEdit reenvía los biomas de todos los chunks que
 * tocó y falla con un {@code NullPointerException} si alguno se ha descargado, así que con una sola sesión para todo
 * una zona más grande que la distancia de visión quedaba pintada pero decía que había fallado.
 */
final class BiomeRun {
    static final int CELLS_PER_CHECK = 256;

    /** Dónde se pinta. */
    interface Canvas {
        /** Pinta una celda; carga su chunk si no lo está. */
        void paint(long cell);

        /** Cierra lo pintado desde la última vez y manda los chunks tocados a los jugadores. */
        void flush();
    }

    private final long[] cells;
    private final Canvas canvas;
    private int index;

    BiomeRun(long[] cells, Canvas canvas) {
        this.cells = cells;
        this.canvas = canvas;
    }

    int index() {
        return index;
    }

    int total() {
        return cells.length;
    }

    /** Pinta hasta {@code deadline}; {@code true} si queda algo. */
    boolean step(long deadline, LongSupplier clock) {
        try {
            while (index < cells.length && clock.getAsLong() < deadline) {
                int end = Math.min(cells.length, index + CELLS_PER_CHECK);
                for (; index < end; index++) {
                    canvas.paint(cells[index]);
                }
            }
        } finally {
            canvas.flush();
        }
        return index < cells.length;
    }
}

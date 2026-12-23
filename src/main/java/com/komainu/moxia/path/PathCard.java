package com.komainu.moxia.path;

/**
 * La tarjeta con los puntos de la trayectoria (arriba a la izquierda): cuántas columnas, cuánto mide y dónde va cada
 * punto. Con más de {@link #MAX_ROWS} van en dos columnas. Java puro.
 */
public record PathCard(int points) {
    public static final int MAX_ROWS = 16;
    public static final int LINE = 11;
    public static final int COLUMN = 184;
    /** Lo que hay encima de la primera línea y debajo de la última (la ayuda). */
    private static final int HEADER = 36;
    private static final int FOOTER = 17;

    public int columns() {
        return points > MAX_ROWS ? 2 : 1;
    }

    public int rows() {
        return Math.max(1, (points + columns() - 1) / columns());
    }

    public int width() {
        return columns() * COLUMN + 12;
    }

    public int height() {
        return HEADER + rows() * LINE + FOOTER;
    }

    public int column(int index) {
        return index / rows();
    }

    public int row(int index) {
        return index % rows();
    }
}

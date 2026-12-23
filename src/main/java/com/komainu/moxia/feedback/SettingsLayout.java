package com.komainu.moxia.feedback;

/**
 * Dónde van las filas de los ajustes del cliente según el alto de la pantalla (en píxeles de interfaz). Java puro.
 *
 * @param title  dónde se escribe el título
 * @param top    la primera fila
 * @param step   de una fila a la siguiente
 * @param button el alto de los botones
 * @param footer la fila de los valores de serie y Hecho
 */
public record SettingsLayout(int title, int top, int step, int button, int footer) {
    private static final int STEP = 24;
    private static final int BUTTON = 20;

    public static SettingsLayout fit(int height, int rows) {
        int top = Math.max(36, height / 2 - rows * STEP);
        int footer = top + (rows + 1) * STEP;
        if (footer + BUTTON <= height) {
            return new SettingsLayout(Math.max(14, height / 2 - rows * STEP - 22), top, STEP, BUTTON, footer);
        }
        // Con la interfaz grande no cabe: sin el hueco de antes del pie y con las filas más juntas.
        top = 28;
        int step = Math.min(STEP, (height - 4 - top) / (rows + 1));
        return new SettingsLayout(14, top, step, Math.min(BUTTON, step), top + rows * step);
    }

    public int row(int index) {
        return top + index * step;
    }
}

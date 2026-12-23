package com.komainu.moxia.brush.paint;

/**
 * El botón de pintar visto desde el servidor, que solo recibe clics: cuándo sigue apretado, cuándo es otra pulsación y
 * cuándo se soltó. Minecraft repite el clic cada 4 ticks mientras se mantiene, así que sin clics durante
 * {@value #GAP_TICKS} ticks se da por suelto; los clientes con KomaEdit dicen además qué clics son pulsaciones nuevas.
 * Lógica pura.
 */
final class PaintHold {
    /** Ticks sin repetición del clic que cierran el trazo (Minecraft repite cada 4). */
    static final int GAP_TICKS = 6;

    enum Next {
        /** Sigue apretado: el trazo sigue hasta aquí. */
        CONTINUE,
        /** Otra pulsación con el trazo aún sin cerrar: otro toque de la misma edición, sin unirlo al anterior. */
        LIFT,
        /** Otra pulsación tras pararse: un trazo nuevo. */
        RESTART,
        /** El trazo se paró y el botón sigue apretado: no se pinta más. */
        IGNORE
    }

    private int last;
    private boolean stopped;
    /** El cliente dice qué clics son pulsaciones nuevas: no hace falta adivinarlo por el tiempo. */
    private final boolean marked;

    /** @param pressed el cliente dijo que el primer clic es una pulsación nueva */
    PaintHold(int now, boolean pressed) {
        last = now;
        marked = pressed;
    }

    /** Un clic; {@code pressed}: seguro que es una pulsación nueva (si no, no se sabe). */
    Next input(int now, boolean pressed) {
        boolean fresh = pressed || !marked && released(now);
        // También parado: mientras lleguen clics, el botón sigue apretado.
        last = now;
        if (stopped) {
            return fresh ? Next.RESTART : Next.IGNORE;
        }
        return fresh ? Next.LIFT : Next.CONTINUE;
    }

    /** Algo paró el trazo (un límite, un fallo): no pinta más hasta otra pulsación. */
    void stop() {
        stopped = true;
    }

    boolean stopped() {
        return stopped;
    }

    /** Parado y con un cliente que avisa de cada pulsación: hasta la siguiente no se pinta, aunque pase el rato. */
    boolean waitsForPress() {
        return stopped && marked;
    }

    /** Hace tanto del último clic que el botón está suelto. */
    boolean released(int now) {
        return now - last > GAP_TICKS;
    }

    /** El clic no se mantiene (el izquierdo) o el trazo se cierra ya. */
    void release(int now) {
        last = now - GAP_TICKS - 1;
    }
}

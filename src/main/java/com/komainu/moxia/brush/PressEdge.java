package com.komainu.moxia.brush;

/**
 * Distingue en el cliente una pulsación nueva de la repetición de un botón mantenido. Los clics del juego llegan igual
 * en los dos casos, así que se mira en cada fotograma si el botón está suelto: si lo estuvo desde el último clic
 * mandado, el siguiente es otra pulsación. Lógica pura.
 */
public final class PressEdge {
    private boolean released = true;

    /** En cada fotograma y en cada tick: ¿está pulsado? */
    public void seen(boolean down) {
        if (!down) {
            released = true;
        }
    }

    /** Se manda un clic: ¿es una pulsación nueva? */
    public boolean take() {
        boolean fresh = released;
        released = false;
        return fresh;
    }
}

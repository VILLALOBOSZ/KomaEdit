package com.komainu.moxia.terrain;

import java.util.function.IntPredicate;

/**
 * Por dónde se empieza a bajar buscando el suelo de una columna en una dimensión con techo (el Nether). El mapa de
 * alturas da ahí el techo de bedrock, así que cuenta la altura de la selección: el suelo es el del hueco que hay a lo
 * alto de la selección o, si llega hasta el techo, el del primero por debajo. Java puro: los bloques llegan
 * por {@code open}.
 */
final class StampCeiling {
    private StampCeiling() {
    }

    /**
     * @param roof         el bloque más alto del techo
     * @param selectionTop lo alto de la selección
     * @param bottom       el fondo del mundo
     * @param open         si el bloque a esa altura no es roca (aire, lava, plantas)
     */
    static int from(int roof, int selectionTop, int bottom, IntPredicate open) {
        if (selectionTop < roof) {
            // Dentro de la roca (una loma más alta que la selección) se sube hasta salir de ella.
            for (int y = selectionTop; y < roof; y++) {
                if (open.test(y)) {
                    return y;
                }
            }
            return selectionTop;
        }
        for (int y = roof; y >= bottom; y--) {
            if (open.test(y)) {
                return y;
            }
        }
        return roof;
    }
}

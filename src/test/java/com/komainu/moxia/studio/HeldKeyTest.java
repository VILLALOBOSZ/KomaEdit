package com.komainu.moxia.studio;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Agacharse y correr en el Studio, también con «Agacharse: alternar» en Controles. */
class HeldKeyTest {
    /** Como {@code StickyKeyBinding} de Minecraft: alternando, pulsar cambia el estado y soltar no hace nada. */
    private static final class Key {
        private final boolean toggles;
        private boolean pressed;

        private Key(boolean toggles) {
            this.toggles = toggles;
        }

        private void setPressed(boolean value) {
            if (!toggles) {
                pressed = value;
            } else if (value) {
                pressed = !pressed;
            }
        }
    }

    @Test
    void theKeyIsPressedOnlyWhileItIsDown() {
        for (boolean toggles : new boolean[]{false, true}) {
            for (int ticks = 1; ticks <= 4; ticks++) {
                Key key = new Key(toggles);
                HeldKey held = new HeldKey(() -> key.pressed, key::setPressed);
                held.hold(false);
                assertFalse(key.pressed);
                for (int tick = 0; tick < ticks; tick++) {
                    held.hold(true);
                    assertTrue(key.pressed, "bajada, tick " + tick + ", alternar " + toggles);
                }
                held.hold(false);
                assertFalse(key.pressed, "suelta tras " + ticks + " ticks, alternar " + toggles);
                held.hold(false);
                assertFalse(key.pressed);
            }
        }
    }

    @Test
    void someoneAlreadySneakingStaysThatWay() {
        // Agachado (alternando) en el borde de un tejado: abrir el Studio y usar Mayús no lo levanta.
        Key key = new Key(true);
        key.setPressed(true);
        HeldKey held = new HeldKey(() -> key.pressed, key::setPressed);
        held.hold(false);
        assertTrue(key.pressed);
        held.hold(true);
        held.hold(true);
        assertTrue(key.pressed);
        held.hold(false);
        assertTrue(key.pressed);
    }
}

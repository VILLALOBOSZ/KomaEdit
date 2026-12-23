package com.komainu.moxia.studio;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Una tecla de Minecraft que el Studio pulsa mientras está bajada (agacharse, correr). Con esa tecla en «Alternar» en
 * Controles, Minecraft cambia el estado cada vez que se pulsa y no hace nada al soltarla: aquí se pulsa una sola vez y,
 * al soltar, otra para quitarlo. A quien ya iba agachado antes no se le levanta. Java puro.
 */
public final class HeldKey {
    private final BooleanSupplier pressed;
    private final Consumer<Boolean> press;
    private boolean held;
    private boolean before;

    public HeldKey(BooleanSupplier pressed, Consumer<Boolean> press) {
        this.pressed = pressed;
        this.press = press;
    }

    public void hold(boolean down) {
        if (down) {
            if (!held) {
                held = true;
                before = pressed.getAsBoolean();
            }
            if (!pressed.getAsBoolean()) {
                press.accept(true);
            }
            return;
        }
        press.accept(false);
        if (held && !before && pressed.getAsBoolean()) {
            press.accept(true);
        }
        held = false;
    }
}

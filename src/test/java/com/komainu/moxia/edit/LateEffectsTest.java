package com.komainu.moxia.edit;

import com.sk89q.worldedit.util.SideEffect;
import com.sk89q.worldedit.util.SideEffectSet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Qué efectos de WorldEdit van con cada ventana y cuáles esperan a que esté todo escrito. */
class LateEffectsTest {
    @Test
    void neighboursWaitAndLightAndNetworkDoNot() {
        SideEffectSet player = SideEffectSet.defaults();
        SideEffectSet now = LateEffects.withEachWindow(player);
        SideEffectSet late = LateEffects.atTheEnd(player);
        for (SideEffect effect : SideEffect.values()) {
            boolean waits = effect == SideEffect.NEIGHBORS || effect == SideEffect.UPDATE;
            assertEquals(!waits && player.shouldApply(effect), now.shouldApply(effect), "con la ventana: " + effect);
            assertEquals(waits && player.shouldApply(effect), late.shouldApply(effect), "al final: " + effect);
        }
    }

    /** Con {@code //perf neighbors off} o {@code //fast} el jugador ya los ha quitado: al final tampoco. */
    @Test
    void whatThePlayerTurnedOffStaysOff() {
        SideEffectSet noNeighbours = SideEffectSet.defaults().with(SideEffect.NEIGHBORS, SideEffect.State.OFF);
        assertFalse(LateEffects.atTheEnd(noNeighbours).shouldApply(SideEffect.NEIGHBORS));
        assertTrue(LateEffects.atTheEnd(noNeighbours).shouldApply(SideEffect.UPDATE));
        assertFalse(LateEffects.atTheEnd(SideEffectSet.none()).doesApplyAny());
    }
}

package com.komainu.moxia.edit;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEditException;
import com.sk89q.worldedit.history.change.BlockChange;
import com.sk89q.worldedit.history.change.Change;
import com.sk89q.worldedit.util.SideEffect;
import com.sk89q.worldedit.util.SideEffectSet;
import com.sk89q.worldedit.world.World;

import java.util.Iterator;

/**
 * El aviso a los vecinos y el «al colocarse» de una edición por ventanas, cuando ya está escrita entera.
 *
 * <p>WorldEdit lo hace así: escribe todo y después aplica los efectos. Con una edición repartida entre ticks, avisar
 * ventana a ventana cambia el terreno que aún no se ha tocado: al cambiar el suelo de un prado saltan las plantas de
 * la ventana siguiente, que ya no encuentra lo que esperaba (deja un hueco y lo cuenta como cambio de alguien) o apunta
 * aire en el historial, y {@code //undo} no las devuelve. La luz y el envío a los clientes no cambian ningún bloque y
 * van con cada ventana.</p>
 *
 * <p>Las posiciones y lo que había en ellas salen del historial de la propia sesión: no se guarda nada más.</p>
 */
final class LateEffects implements PlacementRun.Flush {
    /** Cada cuántos bloques se mira el reloj. */
    private static final int CHECK = 16;
    private final EditSession session;
    private final World world;
    private final SideEffectSet late;
    private Iterator<Change> changes;

    /** Se queda con los efectos que esperan y deja a la sesión los demás. */
    LateEffects(EditSession session) {
        this.session = session;
        this.world = session.getWorld();
        SideEffectSet player = session.getSideEffectApplier();
        this.late = atTheEnd(player);
        if (late.doesApplyAny()) {
            session.setSideEffectApplier(withEachWindow(player));
        }
    }

    /** De los efectos que tiene puestos el jugador ({@code //perf}), los que no cambian otros bloques. */
    static SideEffectSet withEachWindow(SideEffectSet player) {
        return player.with(SideEffect.NEIGHBORS, SideEffect.State.OFF).with(SideEffect.UPDATE, SideEffect.State.OFF);
    }

    /** Y los que esperan al final. */
    static SideEffectSet atTheEnd(SideEffectSet player) {
        SideEffectSet late = SideEffectSet.none();
        for (SideEffect effect : SideEffect.values()) {
            late = late.with(effect, effect == SideEffect.NEIGHBORS || effect == SideEffect.UPDATE
                    ? player.getState(effect) : SideEffect.State.OFF);
        }
        return late;
    }

    @Override
    public boolean resume(long deadline) {
        if (!late.doesApplyAny()) {
            return true;
        }
        if (changes == null) {
            changes = session.getChangeSet().backwardIterator();
        }
        for (int applied = 1; changes.hasNext(); applied++) {
            if (changes.next() instanceof BlockChange change) {
                apply(change);
            }
            if (applied % CHECK == 0 && System.nanoTime() >= deadline) {
                return !changes.hasNext();
            }
        }
        return true;
    }

    private void apply(BlockChange change) {
        try {
            world.applySideEffects(change.position(), change.previous().toImmutableState(), late);
        } catch (WorldEditException exception) {
            throw new IllegalStateException(exception.getMessage(), exception);
        }
    }
}

package com.komainu.moxia.hotbar;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cuándo se guarda sola la barra que se deja, sin Minecraft. Solo si lo que lleva el jugador viene de la barra en uso:
 * se puso entera en creativo (o la guardó él) y desde entonces no ha salido de creativo ni se ha quedado sin nada. En
 * supervivencia, tras morir o con un {@code /clear}, lo que hay en los huecos ya no es esa barra, y guardarlo la
 * pisaría.
 */
final class HotbarAutosave {
    /** Quienes llevan en la mano la barra en uso, entera. */
    private final Set<UUID> whole = ConcurrentHashMap.newKeySet();

    /** Acaba de ponerse (o de guardarse) una barra; {@code complete}: con todos sus objetos y tal cual. */
    void put(UUID player, boolean complete) {
        if (complete) {
            whole.add(player);
        } else {
            whole.remove(player);
        }
    }

    boolean holds(UUID player) {
        return whole.contains(player);
    }

    /** Quienes hay que mirar cada tick con {@link #seen}. */
    Set<UUID> holders() {
        return whole;
    }

    /** Lo que se ve del jugador en cada tick; {@code empty}: los nueve huecos vacíos. */
    void seen(UUID player, boolean creative, boolean empty) {
        if (!creative || empty) {
            whole.remove(player);
        }
    }

    /** Al entrar: sigue siendo la barra en uso si está igual que como quedó guardada al salir. */
    void joined(UUID player, HotbarBook book, boolean creative, List<HotbarItem> current) {
        put(player, creative && book.activeHotbar().filter(bar -> bar.slots().equals(current)).isPresent());
    }

    /** La barra en uso con lo que se lleva ahora, si toca guardarla al dejarla. */
    Optional<SavedHotbar> outgoing(UUID player, HotbarBook book, boolean creative, List<HotbarItem> current) {
        if (!book.autosave() || !creative || !holds(player) || current.stream().allMatch(HotbarItem::isEmpty)) {
            return Optional.empty();
        }
        return book.activeHotbar().filter(bar -> !bar.slots().equals(current)).map(bar -> bar.withSlots(current));
    }

    void forget(UUID player) {
        whole.remove(player);
    }

    void clear() {
        whole.clear();
    }
}

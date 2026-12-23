package com.komainu.moxia.hotbar;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * La barra que se deja se guarda sola solo si lo que lleva el jugador viene de ella: tras un rato en supervivencia, un
 * {@code /clear} o una barra a la que le faltaba un objeto de otro mod, guardarlo pisaba la buena.
 */
class HotbarAutosaveTest {
    private static final UUID ANA = new UUID(0, 1);
    private static final List<HotbarItem> SAVED = row("stone", "oak_planks");
    private static final List<HotbarItem> CHANGED = row("stone", "spruce_planks");
    private static final HotbarBook BOOK = HotbarBook.EMPTY
            .saved(new SavedHotbar("casa", "", SAVED), false).withActive("casa");

    private final HotbarAutosave autosave = new HotbarAutosave();

    private static List<HotbarItem> row(String... blocks) {
        return new SavedHotbar("x", "", java.util.Arrays.stream(blocks).map(block -> HotbarItem.of(block, 1)).toList())
                .slots();
    }

    private Optional<List<HotbarItem>> outgoing(List<HotbarItem> current) {
        return autosave.outgoing(ANA, BOOK, true, current).map(SavedHotbar::slots);
    }

    @Test
    void aBarPutWholeInCreativeKeepsItsChanges() {
        autosave.put(ANA, true);
        autosave.seen(ANA, true, false);
        assertEquals(Optional.of(CHANGED), outgoing(CHANGED));
        assertEquals(Optional.empty(), outgoing(SAVED), "sin cambios no hay nada que escribir");
        assertEquals(Optional.empty(), autosave.outgoing(ANA, BOOK.withAutosave(false), true, CHANGED));
    }

    @Test
    void afterSurvivalItIsNoLongerThatBar() {
        autosave.put(ANA, true);
        autosave.seen(ANA, false, false);
        autosave.seen(ANA, true, false);
        assertEquals(Optional.empty(), outgoing(row("cobblestone", "torch")));
    }

    @Test
    void afterAClearOrADeathNeither() {
        autosave.put(ANA, true);
        assertEquals(Optional.empty(), outgoing(row()), "nunca se guarda una barra vacía");
        autosave.seen(ANA, true, true);
        autosave.seen(ANA, true, false);
        assertEquals(Optional.empty(), outgoing(row("dirt")), "lo cogido después de vaciarla no es la barra");
    }

    @Test
    void aBarWithMissingItemsIsNotOverwritten() {
        autosave.put(ANA, false);
        assertEquals(Optional.empty(), outgoing(row("stone")));
    }

    @Test
    void outsideCreativeNothingIsSaved() {
        autosave.put(ANA, true);
        assertEquals(Optional.empty(), autosave.outgoing(ANA, BOOK, false, CHANGED));
    }

    @Test
    void leavingAndComingBackKeepsTheBarInUse() {
        autosave.joined(ANA, BOOK, true, SAVED);
        assertTrue(autosave.holds(ANA));
        assertEquals(Optional.of(CHANGED), outgoing(CHANGED));
        autosave.joined(ANA, BOOK, true, CHANGED);
        assertEquals(Optional.empty(), outgoing(CHANGED), "entra con otra cosa: no es la barra guardada");
        autosave.joined(ANA, BOOK, false, SAVED);
        assertEquals(Optional.empty(), outgoing(CHANGED));
    }
}

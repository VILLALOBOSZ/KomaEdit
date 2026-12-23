package com.komainu.moxia.editor;

import com.sk89q.worldedit.EmptyClipboardException;
import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.extent.clipboard.BlockArrayClipboard;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.CuboidRegion;
import com.sk89q.worldedit.session.ClipboardHolder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Cortar que no llega a cortar (el borrado se rechaza) perdía lo que hubiera en el portapapeles. */
class CutSelectionTest {
    private final LocalSession session = new LocalSession();

    private static ClipboardHolder clipboard() {
        return new ClipboardHolder(new BlockArrayClipboard(new CuboidRegion(BlockVector3.ZERO, BlockVector3.ONE)));
    }

    private static void rejected() {
        throw new IllegalArgumentException("El borrado pasa del límite");
    }

    @Test
    void aRejectedCutKeepsTheClipboard() throws Exception {
        ClipboardHolder before = clipboard();
        session.setClipboard(before);
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> EditorActionService.cut(
                session, () -> session.setClipboard(clipboard()), CutSelectionTest::rejected));
        assertEquals("El borrado pasa del límite", error.getMessage());
        assertSame(before, session.getClipboard());
    }

    @Test
    void andAnEmptyOneStaysEmpty() {
        assertThrows(IllegalArgumentException.class, () -> EditorActionService.cut(session,
                () -> session.setClipboard(clipboard()), CutSelectionTest::rejected));
        assertThrows(EmptyClipboardException.class, session::getClipboard);
    }

    @Test
    void aCutLeavesTheCopy() throws Exception {
        session.setClipboard(clipboard());
        ClipboardHolder copy = clipboard();
        EditorActionService.cut(session, () -> session.setClipboard(copy), () -> { });
        assertSame(copy, session.getClipboard());
    }
}

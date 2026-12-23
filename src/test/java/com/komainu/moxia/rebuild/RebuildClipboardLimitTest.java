package com.komainu.moxia.rebuild;

import com.komainu.moxia.worldedit.PendingClipboardTest;
import com.sk89q.worldedit.math.transform.Transform;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Reconstruir el portapapeles con un {@code //rotate} pendiente lo giraba (y copiaba entero, en el hilo del servidor)
 * antes de decir que no cabía.
 */
class RebuildClipboardLimitTest {
    @Test
    void aClipboardThatIsTooBigIsRefusedBeforeRotatingIt() {
        List<Transform> applied = new ArrayList<>();
        IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                () -> RebuildService.clipboard(PendingClipboardTest.rotated(applied, 400, 200, 400)));
        assertTrue(refused.getMessage().contains("ortapapeles"), refused.getMessage());
        assertTrue(applied.isEmpty(), "se giró (y copió) antes de mirar el tamaño");
        RebuildService.clipboard(PendingClipboardTest.rotated(applied, 40, 20, 10));
        assertEquals(1, applied.size(), "uno que cabe se gira");
    }
}

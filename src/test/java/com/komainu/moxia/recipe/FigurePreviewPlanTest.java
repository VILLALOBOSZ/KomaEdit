package com.komainu.moxia.recipe;

import com.komainu.moxia.edit.FakeStates;
import com.komainu.moxia.edit.PackedBlockPlan;
import com.komainu.moxia.shape.smooth.SmoothPiece;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.world.block.BlockState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Confirmar la vista previa de una figura coloca lo que se vio, y su instancia sabe qué puso en cada sitio. */
class FigurePreviewPlanTest {
    @Test
    void theConfirmedPlanHasWhatWasShown() {
        PackedBlockPlan.Builder builder = PackedBlockPlan.builder(3);
        for (int index = 0; index < 3; index++) {
            builder.addCapturedPattern(BlockVector3.at(index, 64, 0), index);
        }
        builder.setPiece(2, SmoothPiece.slab(false));
        BlockState[] shown = FakeStates.fakes(3);
        // La del medio no colocaba nada (una pieza que no sale en ese material).
        shown[1] = null;

        PackedBlockPlan placed = RecipeBuildService.shownPlacement(builder.build(), shown);

        assertEquals(2, placed.size());
        assertEquals(BlockVector3.at(0, 64, 0), placed.position(0));
        assertSame(shown[0], placed.override(0));
        assertEquals(BlockVector3.at(2, 64, 0), placed.position(1));
        assertSame(shown[2], placed.override(1), "el bloque ya elegido, no el patrón otra vez");
        assertFalse(placed.hasPieces(), "la pieza ya va en el estado");
        assertEquals(0, placed.captureIndex(0));
        assertEquals(2, placed.captureIndex(1), "sigue siendo el tercer bloque de la figura");
    }
}

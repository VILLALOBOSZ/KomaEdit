package com.komainu.moxia.blueprint;

import com.komainu.moxia.editor.EditorActionService;
import com.komainu.moxia.schematic.SchematicFormat;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.CuboidRegion;
import com.sk89q.worldedit.regions.Region;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lo que se escribe en {@code /komaedit blueprint export}: de dónde, en qué formato, con qué nombre y adónde. */
class BlueprintExportTest {
    @Test
    void litematicIsTheDefaultAndTheBlueprintNamesTheFile() {
        BlueprintExport.Request request = BlueprintExport.Request.parse("servidor/torre");
        assertEquals(BlueprintExport.Source.BLUEPRINT, request.source());
        assertEquals("servidor/torre", request.blueprint());
        assertEquals(SchematicFormat.LITEMATIC, request.format());
        assertEquals("torre.litematic", request.fileName());
        assertFalse(request.server());
    }

    @Test
    void formatNameAndServerGoInAnyOrder() {
        BlueprintExport.Request request = BlueprintExport.Request.parse("portapapeles -servidor puente_norte nbt");
        assertEquals(BlueprintExport.Source.CLIPBOARD, request.source());
        assertTrue(request.server());
        assertEquals("puente_norte.nbt", request.fileName());
        assertThrows(IllegalArgumentException.class, () -> BlueprintExport.Request.parse("seleccion a b"),
                "un nombre de dos palabras no vale: sobra una");
        BlueprintExport.Request structure = BlueprintExport.Request.parse("selección estructura iglú");
        assertEquals(BlueprintExport.Source.SELECTION, structure.source());
        assertEquals("iglu.nbt", structure.fileName());
        assertEquals("portapapeles.schem", BlueprintExport.Request.parse("clipboard schem").fileName());
        assertEquals("seleccion.litematic", BlueprintExport.Request.parse("seleccion").fileName());
        IllegalArgumentException empty = assertThrows(IllegalArgumentException.class,
                () -> BlueprintExport.Request.parse("  "));
        assertTrue(empty.getMessage().contains("portapapeles"), empty.getMessage());
    }

    /**
     * Copiar la selección la lee entera de una vez en el hilo del servidor. Sin límites de planos (un OP) no se miraba
     * nada: una selección de punta a punta del mundo agotaba la memoria y una lejos cargaba o generaba sus chunks.
     */
    @Test
    void theSelectionIsCheckedBeforeCopyingItEvenWithoutLimits() {
        int[] asked = {0};
        EditorActionService.ChunkCheck near = (chunkX, chunkZ) -> {
            asked[0]++;
            return chunkX < 4;
        };
        Region world = new CuboidRegion(BlockVector3.at(-29_999_000, -64, -29_999_000),
                BlockVector3.at(29_999_000, 319, 29_999_000));
        assertThrows(IllegalArgumentException.class,
                () -> BlueprintExport.checkSelection(world, BlueprintLimits.DEFAULT, true, near));
        assertEquals(0, asked[0], "una que no cabe no llega a mirar sus chunks, que son millones");
        IllegalArgumentException far = assertThrows(IllegalArgumentException.class,
                () -> BlueprintExport.checkSelection(new CuboidRegion(BlockVector3.at(0, 0, 0),
                        BlockVector3.at(70, 10, 10)), BlueprintLimits.DEFAULT, false, near));
        assertTrue(far.getMessage().contains("cargada"), far.getMessage());
        // Lo que se podía exportar se sigue pudiendo: más de un millón de bloques, sin límites de planos.
        Region big = new CuboidRegion(BlockVector3.at(-200, 0, -200), BlockVector3.at(55, 255, 55));
        BlueprintExport.checkSelection(big, BlueprintLimits.DEFAULT, true, near);
        assertThrows(IllegalArgumentException.class,
                () -> BlueprintExport.checkSelection(big, BlueprintLimits.DEFAULT, false, near));
    }
}

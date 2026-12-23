package com.komainu.moxia.recipe;

import com.komainu.moxia.share.ShareCodec;
import com.komainu.moxia.share.ShareLimits;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** La carpeta de los {@code .krecipe} es de todo el servidor: nadie pisa lo de otro, ni lo suyo al importar. */
class RecipePackageServiceTest {
    private static final UUID ANA = new UUID(0, 1);
    private static final UUID LUIS = new UUID(0, 2);
    private static final ProceduralRecipe HOUSE = ProceduralRecipe.defaults().withName("casa");
    private static final ProceduralRecipe OTHER = radius(HOUSE, HOUSE.radius() + 3);

    private static ProceduralRecipe radius(ProceduralRecipe recipe, int radius) {
        return new ProceduralRecipe(recipe.name(), recipe.shape(), recipe.pattern(), recipe.accentPattern(), radius,
                recipe.spacing(), recipe.thickness(), recipe.rollDegrees(), recipe.height(), recipe.paletteId(),
                recipe.gradientAxis(), recipe.dither(), recipe.reverse(), recipe.options(), recipe.extensions(),
                recipe.formula());
    }

    @Test
    void exportingNeverOverwritesAnotherPlayersPackage(@TempDir Path root) {
        Path ana = RecipePackageService.exportPackage(root, ANA, HOUSE);
        Path luis = RecipePackageService.exportPackage(root, LUIS, OTHER);
        assertEquals("casa.krecipe", ana.getFileName().toString());
        assertNotEquals(ana, luis);
        assertEquals(HOUSE, RecipePackageService.read(ana));
        assertEquals(OTHER, RecipePackageService.read(luis));
        // El suyo sí se actualiza, y no se acumulan copias.
        ProceduralRecipe again = radius(OTHER, OTHER.radius() + 1);
        assertEquals(luis, RecipePackageService.exportPackage(root, LUIS, again));
        assertEquals(again, RecipePackageService.read(luis));
        assertEquals(ana, RecipePackageService.exportPackage(root, ANA, OTHER));
    }

    @Test
    void thePackagesFromBeforeAreReadAndKept(@TempDir Path root) throws IOException {
        Path old = root.resolve("casa.krecipe");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(old), StandardCharsets.UTF_8)) {
            zip.putNextEntry(new ZipEntry("recipe.json"));
            zip.write(RecipeStore.toJson(HOUSE).toString().getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        assertEquals(HOUSE, RecipePackageService.read(RecipePackageService.packagePath(root, "casa")));
        assertEquals(old, RecipePackageService.exportPackage(root, ANA, HOUSE), "la misma receta: no hace falta otro");
        Path mine = RecipePackageService.exportPackage(root, ANA, OTHER);
        assertNotEquals(old, mine, "no se sabe de quién es: no se pisa");
        assertEquals(HOUSE, RecipePackageService.read(old));
    }

    /** Lo que exporta esta versión lo siguen leyendo {@code /komaedit share import} y las versiones de antes. */
    @Test
    void theNewPackagesStillImportAsAShare(@TempDir Path root) throws IOException {
        Path file = RecipePackageService.exportPackage(root, ANA, HOUSE);
        assertEquals(1, ShareCodec.fromFile(Files.readAllBytes(file), ShareLimits.DEFAULT).items().size());
    }

    @Test
    void importingNeverOverwritesADifferentRecipe() {
        Map<String, ProceduralRecipe> stored = new HashMap<>();
        RecipePackageService.Imported free = RecipePackageService.resolve(HOUSE, stored::get);
        assertEquals("casa", free.recipe().name());
        assertFalse(free.known());

        stored.put("casa", HOUSE);
        assertTrue(RecipePackageService.resolve(HOUSE, stored::get).known(), "la misma: nada que escribir");

        stored.put("casa", OTHER);
        assertEquals("casa_2", RecipePackageService.resolve(HOUSE, stored::get).recipe().name());
        stored.put("casa_2", radius(HOUSE, HOUSE.radius() + 7).withName("casa_2"));
        assertEquals(HOUSE.withName("casa_3"), RecipePackageService.resolve(HOUSE, stored::get).recipe());
        stored.put("casa_3", HOUSE.withName("casa_3"));
        assertTrue(RecipePackageService.resolve(HOUSE, stored::get).known(), "importada dos veces no se repite");

        String longest = "x".repeat(32);
        ProceduralRecipe long32 = HOUSE.withName(longest);
        stored.put(longest, OTHER.withName(longest));
        assertEquals("x".repeat(30) + "_2", RecipePackageService.resolve(long32, stored::get).recipe().name());
    }

    @Test
    void aStoredRecipeThatCannotBeReadIsNotOverwritten() {
        RecipePackageService.Imported imported = RecipePackageService.resolve(HOUSE, name -> {
            if (name.equals("casa")) {
                throw new IllegalStateException("No se pudo leer casa.json");
            }
            return null;
        });
        assertEquals("casa_2", imported.recipe().name());
    }
}

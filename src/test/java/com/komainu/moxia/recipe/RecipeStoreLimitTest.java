package com.komainu.moxia.recipe;

import com.google.gson.JsonObject;
import com.komainu.moxia.shape.ShapeOptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Guardar una receta llega por paquete con el nombre que quiera el cliente: sin tope, un cliente modificado llena el
 * disco de recetas (y el Studio solo enseña las 64 primeras).
 */
class RecipeStoreLimitTest {
    @Test
    void aPlayerCannotSaveMoreRecipesThanTheStudioShows(@TempDir Path directory) throws IOException {
        ProceduralRecipe recipe = ProceduralRecipe.defaults();
        for (int index = 0; index < RecipeStore.MAX_RECIPES; index++) {
            RecipeStore.save(directory, recipe.withName("r" + index));
        }
        assertThrows(IllegalArgumentException.class, () -> RecipeStore.save(directory, recipe.withName("una_mas")));
        assertDoesNotThrow(() -> RecipeStore.save(directory, recipe.withName("r3")), "sustituir una sí se puede");
        try (Stream<Path> files = Files.list(directory)) {
            assertEquals(RecipeStore.MAX_RECIPES, files.filter(file -> file.toString().endsWith(".json")).count());
        }
    }

    /**
     * Una receta compartida con el nombre de un parámetro más largo que lo que cabe en el paquete del catálogo: quien
     * la aceptaba salía expulsado cada vez que entraba, hasta que alguien borraba el archivo.
     */
    @Test
    void aRecipeThatDoesNotFitInTheCatalogIsNotAccepted(@TempDir Path directory) throws IOException {
        JsonObject json = RecipeStore.toJson(ProceduralRecipe.defaults().withName("trampa"));
        json.getAsJsonObject("options").addProperty("k".repeat(ShapeOptions.MAX_NAME_LENGTH), 1.0);
        assertDoesNotThrow(() -> RecipeStore.fromJson(json, ProceduralRecipe.FORMAT_VERSION), "hasta 32 cabe");
        json.getAsJsonObject("options").addProperty("k".repeat(ShapeOptions.MAX_NAME_LENGTH + 1), 1.0);
        assertThrows(IllegalArgumentException.class,
                () -> RecipeStore.fromJson(json, ProceduralRecipe.FORMAT_VERSION));
        // La que ya se hubiera guardado no se lee: el catálogo la salta y el jugador vuelve a entrar.
        Path stored = directory.resolve("trampa.json");
        Files.writeString(stored, json.toString());
        assertThrows(IllegalStateException.class, () -> RecipeStore.read(stored));
    }
}

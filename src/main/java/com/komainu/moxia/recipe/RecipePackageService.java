package com.komainu.moxia.recipe;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.komainu.moxia.persistence.AtomicStorage;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.function.Function;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Las recetas en archivos {@code .krecipe}: un ZIP con {@code recipe.json} en {@code config/komaedit/packages}, la
 * misma carpeta para todos los jugadores del servidor (así se pasan unos a otros). Ni exportar pisa el paquete de otro
 * jugador ni importar pisa una receta propia distinta: con el nombre ocupado se usa otro ({@code casa_2}).
 */
public final class RecipePackageService {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    /** Delante del jugador que exportó el paquete, en el comentario del ZIP (los paquetes de antes no lo llevan). */
    private static final String OWNER = "komaedit:";

    /**
     * Lo que se importó.
     *
     * @param recipe la receta, con el nombre que le tocó
     * @param known  ya la tenía guardada igual: no se escribió nada
     */
    public record Imported(ProceduralRecipe recipe, boolean known) {
    }

    private RecipePackageService() {
    }

    /** La carpeta de los paquetes. */
    private static Path root() {
        return FabricLoader.getInstance().getConfigDir().resolve("komaedit").resolve("packages");
    }

    /** Exporta la receta tal como se ve (no hace falta guardarla antes) y devuelve el archivo. */
    public static Path exportPackage(UUID playerId, ProceduralRecipe recipe) {
        return exportPackage(root(), playerId, recipe);
    }

    static Path exportPackage(Path root, UUID playerId, ProceduralRecipe recipe) {
        Path target = freeName(recipe.name(), name -> {
            Path file = packagePath(root, name);
            return !Files.exists(file) || (OWNER + playerId).equals(comment(file)) || holds(file, recipe) ? file : null;
        });
        if (Files.exists(target) && holds(target, recipe)) {
            // La misma receta: el archivo sigue siendo de quien lo exportó.
            return target;
        }
        try {
            Files.createDirectories(root);
            Path temporary = AtomicStorage.temporary(target);
            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(temporary), StandardCharsets.UTF_8)) {
                zip.setComment(OWNER + playerId);
                zip.putNextEntry(new ZipEntry("recipe.json"));
                OutputStreamWriter writer = new OutputStreamWriter(zip, StandardCharsets.UTF_8);
                writer.write(GSON.toJson(RecipeStore.toJson(recipe)));
                writer.flush();
                zip.closeEntry();
            }
            AtomicStorage.replace(temporary, target);
            return target;
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo exportar el paquete: " + exception.getMessage(), exception);
        }
    }

    public static Imported importPackage(UUID playerId, String name) {
        Imported imported = resolve(read(packagePath(root(), name)),
                stored -> RecipeStore.exists(playerId, stored) ? RecipeStore.load(playerId, stored) : null);
        if (!imported.known()) {
            RecipeStore.save(playerId, imported.recipe());
        }
        return imported;
    }

    /** Con qué nombre se guarda; {@code stored} da la receta guardada con un nombre, o {@code null} si está libre. */
    static Imported resolve(ProceduralRecipe recipe, Function<String, ProceduralRecipe> stored) {
        return freeName(recipe.name(), name -> {
            ProceduralRecipe own;
            try {
                own = stored.apply(name);
            } catch (RuntimeException unreadable) {
                // Guardada pero no se puede leer: tampoco se pisa.
                return null;
            }
            ProceduralRecipe named = recipe.withName(name);
            return own == null ? new Imported(named, false) : own.equals(named) ? new Imported(own, true) : null;
        });
    }

    /** Lo primero que sirva para {@code wanted}, {@code wanted_2}, {@code wanted_3}…, sin pasar de 32 letras. */
    private static <T> T freeName(String wanted, Function<String, T> take) {
        T taken = take.apply(wanted);
        for (int number = 2; taken == null; number++) {
            String suffix = "_" + number;
            taken = take.apply(wanted.substring(0, Math.min(wanted.length(), 32 - suffix.length())) + suffix);
        }
        return taken;
    }

    /** El comentario del ZIP, o {@code null} si no lo lleva o no se puede leer. */
    private static String comment(Path file) {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            return zip.getComment();
        } catch (IOException unreadable) {
            return null;
        }
    }

    private static boolean holds(Path file, ProceduralRecipe recipe) {
        try {
            return read(file).equals(recipe);
        } catch (RuntimeException unreadable) {
            return false;
        }
    }

    static ProceduralRecipe read(Path source) {
        if (!Files.isRegularFile(source)) {
            throw new IllegalArgumentException("No existe el paquete " + source.getFileName());
        }
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(source), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (!entry.isDirectory() && entry.getName().equals("recipe.json")) {
                    JsonObject root = JsonParser.parseReader(new InputStreamReader(zip, StandardCharsets.UTF_8))
                            .getAsJsonObject();
                    return RecipeStore.fromJson(root, root.get("version").getAsInt());
                }
            }
            throw new IllegalArgumentException("El paquete no contiene recipe.json");
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo importar el paquete: " + exception.getMessage(), exception);
        }
    }

    static Path packagePath(Path root, String name) {
        if (!ProceduralRecipe.VALID_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Nombre de paquete no válido");
        }
        return root.resolve(name + ".krecipe");
    }
}

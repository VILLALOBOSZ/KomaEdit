package com.komainu.moxia.studio.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.komainu.moxia.blueprint.BlueprintSummary;
import com.komainu.moxia.recipe.ProceduralInstanceSummary;
import com.komainu.moxia.recipe.ProceduralRecipe;
import com.komainu.moxia.share.ShareCodePayload;
import com.komainu.moxia.share.ShareOfferPayload;
import com.komainu.moxia.studio.BlockNames;
import com.komainu.moxia.studio.StudioPreferences;
import com.komainu.moxia.studio.net.JobStatusPayload;
import com.komainu.moxia.studio.tools.ToolContext;
import com.komainu.moxia.studio.tools.ui.ToolsInfo;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * El Studio de mentira de las pruebas y las maquetas: traduce con los archivos de idioma del mod, apunta todo lo que
 * se le pide y deja montar cualquier situación (selección, puntos, trabajo en marcha, planos, historial).
 *
 * <p>Los nombres de bloque salen de una tabla fija con los que usan las pruebas ({@link #TEST_NAMES}), igual en
 * cualquier equipo; los demás, de los idiomas del juego si están a mano (el inglés va en el jar; el español solo en
 * la caché de Loom, que en el CI no existe). Lo que no tiene traducción sale como en el juego: un nombre legible
 * sacado del id.</p>
 */
public final class FakeStudioHost implements StudioHost {
    private static final Map<String, Map<String, String>> LANGS = new HashMap<>();
    /** Nombres de bloque que las pruebas comprueban, en los dos idiomas (los mismos que da el juego). */
    static final Map<String, Map<String, String>> TEST_NAMES = Map.of(
            "es_es", Map.of(
                    "block.minecraft.spruce_planks", "Tablones de abeto",
                    "block.minecraft.oak_planks", "Tablones de roble",
                    "block.minecraft.stone_bricks", "Ladrillos de piedra",
                    "block.minecraft.deepslate_tiles", "Baldosas de pizarra profunda",
                    "block.minecraft.torch", "Antorcha",
                    "block.minecraft.stone", "Piedra",
                    "block.minecraft.deepslate", "Pizarra profunda",
                    "block.minecraft.calcite", "Calcita"),
            "en_us", Map.of(
                    "block.minecraft.spruce_planks", "Spruce Planks",
                    "block.minecraft.oak_planks", "Oak Planks",
                    "block.minecraft.stone_bricks", "Stone Bricks",
                    "block.minecraft.deepslate_tiles", "Deepslate Tiles",
                    "block.minecraft.torch", "Torch",
                    "block.minecraft.stone", "Stone",
                    "block.minecraft.deepslate", "Deepslate",
                    "block.minecraft.calcite", "Calcite"));

    static {
        // Sin registro de bloques, la etapa Color usa la tabla de colores medidos.
        com.komainu.moxia.color.BlockColorCatalogs.use(com.komainu.moxia.color.TestColors.vanilla());
    }

    private final Map<String, String> lang;
    /** Traducciones de bloque por clave ({@code block.minecraft.stone}); las pruebas pueden quitar o poner. */
    public final Map<String, String> blockNames;
    public final List<String> sent = new ArrayList<>();
    public final List<String> copied = new ArrayList<>();
    public final List<Integer> recipeActions = new ArrayList<>();
    /** La última petición de receta, con lo que lleva (la vista previa de la figura). */
    public com.komainu.moxia.recipe.RecipeActionPayload lastRecipeAction;
    public final StudioPreferences preferences = new StudioPreferences();
    public String status = "";
    public int requests;
    public int pathVisits;
    public int undos;
    public int redos;
    public int saves;
    public boolean closed;
    public boolean shift;
    public long now = 1_000_000L;
    public ToolContext context = ToolContext.UNKNOWN;
    public ToolsInfo info = ToolsInfo.EMPTY;
    public String lookedAt;
    public List<int[]> points = new ArrayList<>();
    public boolean pathClosed;
    public int previewBlocks = -1;
    public boolean hologramHidden;
    public JobStatusPayload job;
    /** El fantasma con gizmo que se está colocando, o {@code null}. */
    public Ghost ghost;
    /** Avisos de que va a salir un fantasma: {@code false} el de Construir, {@code true} el de la vista en vivo. */
    public final List<Boolean> expectedGhosts = new ArrayList<>();
    /**
     * La red de la vista previa en vivo del servidor de prueba, o {@code null} si el servidor no la tiene (entonces
     * va por el chat, como con un servidor anterior). Devuelve si la petición se mandó.
     */
    public java.util.function.Predicate<com.komainu.moxia.studio.live.LivePreviewRequestPayload> liveNetwork;
    /** Lo que contesta el servidor de prueba a la vista previa en vivo, en orden. */
    public final java.util.Deque<com.komainu.moxia.studio.live.LivePreviewResultPayload> liveResults =
            new java.util.ArrayDeque<>();
    /** Las peticiones de la vista previa en vivo que salieron por su red. */
    public final List<com.komainu.moxia.studio.live.LivePreviewRequestPayload> liveSent = new ArrayList<>();
    /** Quien escucha lo que sale del Studio (la red de prueba de las pruebas de punta a punta), o {@code null}. */
    public Consumer<String> onSend;
    public Consumer<ProceduralRecipe> onRecipeBuild;
    public Consumer<Boolean> onExpectGhost;
    /** La herramienta de KomaEdit de la mano ({@code pincel:…}), o {@code null}. */
    public String heldTool;
    /** En creativo (en supervivencia la bienvenida solo enseña). */
    public boolean creative = true;
    /** Donde se hizo clic en el mundo, o {@code null}. */
    public int[] clickedSpot;
    /** Las barras guardadas que enseña la tarjeta Guardar barras ({@code null}: el servidor no las manda). */
    public com.komainu.moxia.hotbar.ui.HotbarDeck hotbarDeck = com.komainu.moxia.hotbar.ui.HotbarDeck.EMPTY;
    public boolean hotbarAutosave = true;
    /** Lo que pidió la tarjeta de barras, como {@code ACCIÓN nombre}. */
    public final List<String> hotbarActions = new ArrayList<>();
    public WorldHistory history = WorldHistory.EMPTY;
    public List<String> hotbar = new ArrayList<>();
    public List<ProceduralRecipe> recipes = new ArrayList<>();
    public List<ProceduralInstanceSummary> instances = new ArrayList<>();
    public final FakeBlueprints blueprints = new FakeBlueprints();
    public final FakeOwnStamps ownStamps = new FakeOwnStamps();
    public final FakeVdms vdms = new FakeVdms();
    public Consumer<String> picker;
    /** Lo que hay en el portapapeles. */
    public String clipboard = "";
    /** Los códigos que el Studio mandó a importar. */
    public final List<String> imported = new ArrayList<>();
    /** Las paletas guardadas del jugador (nombre → bloques). */
    public Map<String, String> palettes = Map.of();
    /** Lo próximo que «llega» del servidor al compartir; se entrega una vez. */
    public ShareOfferPayload offer;
    public ShareCodePayload shareResult;

    public FakeStudioHost(String language) {
        this(language, true);
    }

    /** @param gameNames si se usan también los nombres de los idiomas del juego, además de la tabla fija */
    public FakeStudioHost(String language, boolean gameNames) {
        lang = load(language);
        blockNames = gameNames ? minecraftNames(language) : new HashMap<>();
        blockNames.putAll(TEST_NAMES.getOrDefault(language, TEST_NAMES.get("en_us")));
        // Las pruebas y las maquetas de siempre son de quien ya vio la bienvenida; las suyas la ponen a 0.
        preferences.setWelcome(com.komainu.moxia.studio.WelcomeTour.VERSION);
    }

    public static Map<String, String> load(String language) {
        return LANGS.computeIfAbsent(language, key -> {
            Path file = Path.of("src", "main", "resources", "assets", "komaedit", "lang", key + ".json");
            try {
                JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8))
                        .getAsJsonObject();
                Map<String, String> values = new HashMap<>();
                for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                    values.put(entry.getKey(), entry.getValue().getAsString());
                }
                return values;
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        });
    }

    /**
     * Los nombres de bloque del juego: el inglés va en el jar. El español está en los recursos que descarga Loom, que
     * no todos los PC tienen (el CI no): solo se leen al pintar las maquetas ({@code KOMAEDIT_STUDIO_MOCKUPS}), para
     * que las pruebas den lo mismo en cualquier máquina.
     */
    private static Map<String, String> minecraftNames(String language) {
        Map<String, String> names = new HashMap<>();
        try (InputStream english = FakeStudioHost.class.getClassLoader()
                .getResourceAsStream("assets/minecraft/lang/en_us.json")) {
            if (english != null) {
                read(names, english);
            }
        } catch (IOException | RuntimeException ignored) {
            // Sin el jar del juego: los ids.
        }
        String mockups = System.getenv("KOMAEDIT_STUDIO_MOCKUPS");
        if (!language.equals("en_us") && mockups != null && !mockups.isBlank()) {
            Path index = Path.of(System.getProperty("user.home"), ".gradle", "caches", "fabric-loom", "assets",
                    "indexes", "1.21.1-17.json");
            try {
                JsonObject objects = JsonParser.parseString(Files.readString(index)).getAsJsonObject()
                        .getAsJsonObject("objects");
                JsonObject entry = objects.getAsJsonObject("minecraft/lang/" + language + ".json");
                if (entry != null) {
                    String hash = entry.get("hash").getAsString();
                    Path file = index.getParent().getParent().resolve("objects").resolve(hash.substring(0, 2))
                            .resolve(hash);
                    try (InputStream stream = Files.newInputStream(file)) {
                        read(names, stream);
                    }
                }
            } catch (IOException | RuntimeException ignored) {
                // Sin la caché de Loom: nombres en inglés.
            }
        }
        return names;
    }

    private static void read(Map<String, String> names, InputStream stream) {
        JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                .getAsJsonObject();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            if (entry.getKey().startsWith("block.minecraft.") || entry.getKey().startsWith("item.minecraft.")) {
                names.put(entry.getKey(), entry.getValue().getAsString());
            }
        }
    }

    /** Como el {@code Text.translatable} de Minecraft: %s en orden, %1$s por posición y %% para el tanto por ciento. */
    public static String format(String pattern, Object... arguments) {
        StringBuilder out = new StringBuilder();
        int next = 0;
        for (int index = 0; index < pattern.length(); index++) {
            char character = pattern.charAt(index);
            if (character != '%' || index + 1 >= pattern.length()) {
                out.append(character);
                continue;
            }
            char following = pattern.charAt(index + 1);
            if (following == '%') {
                out.append('%');
                index++;
            } else if (following == 's') {
                out.append(next < arguments.length ? arguments[next] : "");
                next++;
                index++;
            } else if (Character.isDigit(following) && pattern.indexOf("$s", index) == index + 2) {
                int position = following - '1';
                out.append(position < arguments.length ? arguments[position] : "");
                index += 3;
            } else {
                out.append(character);
            }
        }
        return out.toString();
    }

    /** Las traducciones del idioma de esta prueba. */
    public Map<String, String> translations() {
        return lang;
    }

    @Override
    public String tr(String key, Object... arguments) {
        String pattern = lang.get(key);
        return pattern == null ? key : format(pattern, arguments);
    }

    @Override
    public void send(String command) {
        sent.add(command);
        if (onSend != null) {
            onSend.accept(command);
        }
    }

    @Override
    public boolean livePreview(com.komainu.moxia.studio.live.LivePreviewRequestPayload request) {
        if (liveNetwork == null) {
            return StudioHost.super.livePreview(request);
        }
        liveSent.add(request);
        if (!request.figure()) {
            // Las pruebas de siempre miran la última orden, salga por donde salga.
            sent.add(request.command());
        } else {
            recipeActions.add(com.komainu.moxia.recipe.RecipeActionPayload.BUILD);
        }
        return liveNetwork.test(request);
    }

    @Override
    public boolean liveSupported() {
        return liveNetwork != null;
    }

    @Override
    public Optional<com.komainu.moxia.studio.live.LivePreviewResultPayload> takeLiveResult() {
        return Optional.ofNullable(liveResults.pollFirst());
    }

    @Override
    public void pickBlock(String title, String current, Consumer<String> onPick) {
        picker = onPick;
    }

    @Override
    public void status(String text) {
        status = text;
    }

    @Override
    public void copy(String text) {
        copied.add(text);
    }

    @Override
    public void goToPath() {
        pathVisits++;
    }

    @Override
    public boolean shift() {
        return shift;
    }

    @Override
    public long now() {
        return now;
    }

    @Override
    public ToolContext context() {
        return context;
    }

    @Override
    public ToolsInfo info() {
        return info;
    }

    @Override
    public void requestState() {
        requests++;
    }

    @Override
    public StudioPreferences preferences() {
        return preferences;
    }

    @Override
    public void savePreferences() {
        saves++;
    }

    @Override
    public String blockName(String id) {
        return BlockNames.name(id, blockNames::get);
    }

    @Override
    public String lookedAtBlock() {
        return lookedAt;
    }

    @Override
    public void recipeAction(int action, ProceduralRecipe recipe, String instanceId) {
        recipeActions.add(action);
        lastRecipeAction = new com.komainu.moxia.recipe.RecipeActionPayload(action, recipe, instanceId);
        if (onRecipeBuild != null && action == com.komainu.moxia.recipe.RecipeActionPayload.BUILD) {
            onRecipeBuild.accept(recipe);
        }
    }

    @Override
    public List<ProceduralRecipe> recipes() {
        return recipes;
    }

    @Override
    public List<ProceduralInstanceSummary> instances() {
        return instances;
    }

    @Override
    public List<int[]> pathPoints() {
        return points;
    }

    @Override
    public boolean pathClosed() {
        return pathClosed;
    }

    @Override
    public int previewBlocks() {
        return previewBlocks;
    }

    @Override
    public boolean previewSettled() {
        return true;
    }

    @Override
    public boolean hologramHidden() {
        return hologramHidden;
    }

    @Override
    public void setHologramHidden(boolean hidden) {
        hologramHidden = hidden;
    }

    @Override
    public String hologramStatus() {
        return previewBlocks < 0 ? "" : tr("gui.komaedit.estimate", previewBlocks);
    }

    @Override
    public Optional<Ghost> ghost() {
        return Optional.ofNullable(ghost);
    }

    @Override
    public void expectGhost(boolean refresh) {
        expectedGhosts.add(refresh);
        if (onExpectGhost != null) {
            onExpectGhost.accept(refresh);
        }
    }

    @Override
    public String heldTool() {
        return heldTool;
    }

    @Override
    public int[] clickedSpot() {
        return clickedSpot;
    }

    @Override
    public com.komainu.moxia.hotbar.ui.HotbarDeck hotbars() {
        return hotbarDeck;
    }

    @Override
    public boolean hotbarAutosave() {
        return hotbarAutosave;
    }

    @Override
    public void hotbar(com.komainu.moxia.hotbar.ui.HotbarAction action, String name) {
        hotbarActions.add((action + " " + name).strip());
    }

    @Override
    public boolean creative() {
        return creative;
    }

    @Override
    public Optional<JobStatusPayload> job() {
        return Optional.ofNullable(job).filter(JobStatusPayload::active);
    }

    @Override
    public void worldUndo() {
        undos++;
    }

    @Override
    public void worldRedo() {
        redos++;
    }

    @Override
    public WorldHistory worldHistory() {
        return history;
    }

    @Override
    public Blueprints blueprints() {
        return blueprints;
    }

    @Override
    public List<String> allBlocks() {
        List<String> all = new ArrayList<>();
        for (String key : blockNames.keySet()) {
            if (key.startsWith("block.minecraft.") && key.indexOf('.', "block.minecraft.".length()) < 0) {
                all.add("minecraft:" + key.substring("block.minecraft.".length()));
            }
        }
        all.sort(String::compareTo);
        return all.isEmpty() ? List.of("minecraft:stone", "minecraft:spruce_planks", "minecraft:oak_log") : all;
    }

    @Override
    public List<String> hotbarBlocks() {
        return hotbar;
    }

    @Override
    public void suggest(String command) {
        sent.add("suggest:" + command);
    }

    @Override
    public void close() {
        closed = true;
    }

    public String last() {
        return sent.isEmpty() ? null : sent.getLast();
    }

    @Override
    public String clipboard() {
        return clipboard;
    }

    @Override
    public boolean shareImport(String code) {
        imported.add(code);
        return true;
    }

    @Override
    public Map<String, String> savedPalettes() {
        return palettes;
    }

    @Override
    public Optional<ShareOfferPayload> takeShareOffer() {
        ShareOfferPayload current = offer;
        offer = null;
        return Optional.ofNullable(current);
    }

    @Override
    public Optional<ShareCodePayload> takeShareResult() {
        ShareCodePayload current = shareResult;
        shareResult = null;
        return Optional.ofNullable(current);
    }

    @Override
    public com.komainu.moxia.studio.tools.ui.OwnStampShelf ownStamps() {
        return ownStamps;
    }

    @Override
    public com.komainu.moxia.studio.tools.ui.VdmShelf vdms() {
        return vdms;
    }

    /** Los VDM de un servidor de mentira. */
    public static final class FakeVdms implements com.komainu.moxia.studio.tools.ui.VdmShelf {
        public final List<String> names = new ArrayList<>();
        public final Map<String, StudioImage> thumbnails = new LinkedHashMap<>();
        public final Map<String, String> problems = new LinkedHashMap<>();
        public final java.util.Set<String> asked = new java.util.LinkedHashSet<>();
        public int refreshes;

        @Override
        public List<String> list() {
            return names;
        }

        @Override
        public StudioImage thumbnail(String name) {
            asked.add(name);
            return thumbnails.get(name);
        }

        @Override
        public String problem(String name) {
            return problems.get(name);
        }

        @Override
        public void refresh(boolean force) {
            refreshes++;
        }
    }

    /** Sellos propios de mentira, con su relieve para pintar la miniatura. */
    public static final class FakeOwnStamps implements com.komainu.moxia.studio.tools.ui.OwnStampShelf {
        public boolean received = true;
        public boolean canCapture = true;
        public final List<com.komainu.moxia.terrain.OwnStampSummary> list = new ArrayList<>();
        public final Map<String, StudioImage> thumbnails = new LinkedHashMap<>();
        public int refreshes;

        public void add(com.komainu.moxia.terrain.OwnStampSummary summary,
                        com.komainu.moxia.terrain.HeightStamp stamp) {
            list.add(summary);
            int side = ChoiceThumbnails.SIZE;
            int[] pixels = com.komainu.moxia.terrain.stamp.StampThumbnails.argb(stamp, summary.category(),
                    summary.heightRatio(), side);
            thumbnails.put(summary.hash(), StudioImage.of("own:" + summary.hash(), side, side, () -> pixels));
            // Como en el cliente: la tarjeta saca de aquí la altura natural de cada sello propio.
            com.komainu.moxia.terrain.OwnStampIndex.replace(list.stream()
                    .map(com.komainu.moxia.terrain.OwnStampSummary::info).toList());
        }

        @Override
        public boolean received() {
            return received;
        }

        @Override
        public List<com.komainu.moxia.terrain.OwnStampSummary> list() {
            return list;
        }

        @Override
        public StudioImage thumbnail(com.komainu.moxia.terrain.OwnStampSummary stamp) {
            return thumbnails.get(stamp.hash());
        }

        @Override
        public boolean canCapture() {
            return canCapture;
        }

        @Override
        public void refresh(boolean force) {
            refreshes++;
        }
    }

    /** Planos de mentira, con miniaturas ya hechas. */
    public static final class FakeBlueprints implements Blueprints {
        public boolean received = true;
        public final List<BlueprintSummary> list = new ArrayList<>();
        public final Map<String, StudioImage> thumbnails = new LinkedHashMap<>();
        public boolean canPlace = true;
        public boolean canStamp = true;
        public boolean canSave = true;
        public boolean canShare = true;
        public int refreshes;
        public final List<String> requested = new ArrayList<>();
        public final List<LocalFile> localFiles = new ArrayList<>();
        public final List<String> uploaded = new ArrayList<>();
        public final List<String> expectedDownloads = new ArrayList<>();
        public boolean canUpload = true;

        @Override
        public boolean received() {
            return received;
        }

        @Override
        public List<BlueprintSummary> list() {
            return list;
        }

        @Override
        public boolean canSave() {
            return canSave;
        }

        @Override
        public boolean canPlace() {
            return canPlace;
        }

        @Override
        public boolean canStamp() {
            return canStamp;
        }

        @Override
        public boolean canShare() {
            return canShare;
        }

        @Override
        public void refresh(boolean force) {
            refreshes++;
        }

        @Override
        public StudioImage thumbnail(String hash) {
            return thumbnails.get(hash);
        }

        @Override
        public void request(List<String> hashes) {
            requested.addAll(hashes);
        }

        @Override
        public List<LocalFile> localFiles() {
            return localFiles;
        }

        @Override
        public boolean upload(String path) {
            uploaded.add(path);
            return true;
        }

        @Override
        public boolean canUpload() {
            return canUpload;
        }

        @Override
        public void expectDownload(String command) {
            expectedDownloads.add(command);
        }
    }

    @Override
    public String toString() {
        return "FakeStudioHost[" + sent.size() + " órdenes, " + status.toLowerCase(Locale.ROOT) + "]";
    }
}

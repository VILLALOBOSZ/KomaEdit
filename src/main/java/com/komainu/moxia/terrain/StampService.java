package com.komainu.moxia.terrain;

import com.komainu.moxia.KomaEditMod;
import com.komainu.moxia.feedback.Feedback;
import com.komainu.moxia.performance.PlayerLeave;
import com.komainu.moxia.performance.ServerWork;
import com.komainu.moxia.permission.KomaPermissions;
import com.komainu.moxia.terrain.stamp.StampCategory;
import com.komainu.moxia.worldedit.WorldEditService;
import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.Region;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Sellos propios en el juego: capturar un trozo de mundo como sello ({@code /komaedit sello capturar}), borrarlos y
 * describirlos, y mandar su catálogo y sus miniaturas al Studio.
 *
 * <p>La captura lee la superficie de cada columna en el hilo del servidor, repartida entre ticks como un carril de
 * {@link ServerWork} (un chunk sin cargar como mucho por tick): parte del mapa de alturas sin hojas y baja hasta el
 * primer bloque de suelo, sin troncos, plantas ni, si se pide, agua; en una dimensión con techo, desde lo alto de la
 * selección ({@link StampCeiling}). El sello se calcula y se guarda en el hilo de los sellos ({@link StampCapture},
 * {@link OwnStamps}), no en {@code AsyncEngine}: ahí cortaba el cálculo que tuviera en marcha el jugador, y el
 * siguiente lo cortaba a él.</p>
 */
public final class StampService {
    /** Capturar sellos del mundo y borrar o describir los propios. */
    public static final String CAPTURE = "komaedit.stamps.capture";
    /** Borrar, describir o sustituir los sellos propios de otros. */
    public static final String MANAGE = "komaedit.admin.stamps";
    /** Sin los topes de número de sellos propios. */
    public static final String UNLIMITED = "komaedit.limit.stamps";
    /** Para usar los sellos (y exportarlos): el pincel de relieve. */
    public static final String USE = KomaPermissions.BUILD + ".brush.heightmap";
    /** Bloques por debajo del mapa de alturas que se miran como mucho buscando el suelo (agua honda, árboles). */
    private static final int MAX_SCAN = 96;
    private static final int PREVIEW_BYTES_PER_TICK = 48 * 1024;
    private static final long CATALOG_COOLDOWN_MILLIS = 250L;
    /** Las capturas en marcha, desde que se empiezan a leer hasta que se van a guardar. */
    private static final Map<UUID, Capture> JOBS = new ConcurrentHashMap<>();
    /** Las miniaturas que se le deben a cada jugador: sin repetir y con tope ({@link StampPreviewOutbox}). */
    private static final Map<UUID, StampPreviewOutbox<OwnStamps.Preview>> OUTBOX = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_CATALOG = new ConcurrentHashMap<>();
    /** A quién se le debe el catálogo: se lista una vez para todos los que esperan ({@link #sendCatalogs}). */
    private static final Set<UUID> CATALOG_WAITING = ConcurrentHashMap.newKeySet();
    /**
     * El hilo de los sellos: listar la carpeta, guardar, borrar y las miniaturas. Listar lee todos los PNG (100 sellos,
     * de 2 a 4 segundos la primera vez), así que nunca se hace en el del servidor.
     */
    private static final ExecutorService PREVIEWS = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "KomaEdit sellos");
        thread.setDaemon(true);
        return thread;
    });

    private StampService() {
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(StampPayloads.StampsRequest.ID, StampPayloads.StampsRequest.CODEC);
        PayloadTypeRegistry.playS2C().register(StampPayloads.StampsCatalog.ID, StampPayloads.StampsCatalog.CODEC);
        PayloadTypeRegistry.playS2C().register(StampPayloads.StampsPreview.ID, StampPayloads.StampsPreview.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(StampPayloads.StampsRequest.ID, (payload, context) ->
                context.server().execute(() -> handle(context.player(), payload)));
        ServerTickEvents.END_SERVER_TICK.register(StampService::sendPreviews);
        ServerWork.lane(new ServerWork.Lane() {
            @Override
            public void owners(Collection<UUID> into) {
                JOBS.forEach((owner, capture) -> {
                    if (!capture.calculating && !ServerWork.paused(owner)) {
                        into.add(owner);
                    }
                });
            }

            @Override
            public boolean step(MinecraftServer server, UUID owner, long deadline) {
                Capture capture = JOBS.get(owner);
                if (capture == null || capture.calculating) {
                    return false;
                }
                ServerPlayerEntity player = server.getPlayerManager().getPlayer(owner);
                if (player == null || player.getServerWorld() != capture.world) {
                    JOBS.remove(owner);
                    if (player != null) {
                        Feedback.warn(player, "Captura del sello «" + capture.name + "»: cambiaste de mundo; no se ha"
                                + " guardado nada");
                    }
                    return false;
                }
                if (!capture.step(deadline)) {
                    return true;
                }
                capture.finish(server, player);
                return false;
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            JOBS.clear();
            OUTBOX.clear();
            LAST_CATALOG.clear();
            CATALOG_WAITING.clear();
            OwnStampIndex.clear();
        });
        PlayerLeave.register((handler, server) -> {
            JOBS.remove(handler.player.getUuid());
            OUTBOX.remove(handler.player.getUuid());
            LAST_CATALOG.remove(handler.player.getUuid());
            CATALOG_WAITING.remove(handler.player.getUuid());
        });
    }

    // ---------------------------------------------------------------- capturar

    /**
     * Empieza a capturar la selección como sello.
     *
     * @param keepWater el agua cuenta como suelo (la superficie de un lago); si no, se lee el fondo
     * @param category  la de la miniatura y la paleta, o {@code null} para elegirla por la superficie
     * @param replace   sustituye uno propio con ese nombre
     */
    public static void capture(ServerPlayerEntity player, String input, String description, boolean keepWater,
                               StampCategory category, boolean replace) throws IncompleteRegionException {
        KomaPermissions.require(player, CAPTURE);
        OwnStamps stamps = TerrainService.ownStamps();
        String name = input == null || input.isBlank() ? freeName(stamps) : StampCatalog.normalize(input);
        if (StampLibrary.has(name)) {
            throw new IllegalArgumentException("«" + name + "» es un sello de serie; elige otro nombre");
        }
        if (stamps.taken(name) && !replace) {
            throw new IllegalArgumentException("Ya hay un sello propio «" + name + "»; usa otro nombre o -r para"
                    + " sustituirlo");
        }
        if (JOBS.containsKey(player.getUuid())) {
            throw new IllegalStateException("Ya estás capturando un sello; espera a que termine");
        }
        Region region = WorldEditService.selection(player);
        BlockVector3 minimum = region.getMinimumPoint();
        BlockVector3 maximum = region.getMaximumPoint();
        int sizeX = maximum.x() - minimum.x() + 1;
        int sizeZ = maximum.z() - minimum.z() + 1;
        StampCapture.Columns columns = new StampCapture.Columns(sizeX, sizeZ);
        ServerWorld world = player.getServerWorld();
        String source = world.getRegistryKey().getValue() + " " + (minimum.x() + sizeX / 2) + " "
                + region.getCenter().toBlockPoint().y() + " " + (minimum.z() + sizeZ / 2);
        Capture capture = new Capture(player.getUuid(), player.getGameProfile().getName(), world, region.clone(),
                minimum.x(), minimum.z(), columns, name, description, keepWater, category, replace,
                KomaPermissions.can(player, MANAGE), KomaPermissions.can(player, UNLIMITED), source);
        JOBS.put(player.getUuid(), capture);
        Feedback.status(player, "Sello «" + name + "»: leyendo " + sizeX + " × " + sizeZ + " columnas…");
    }

    /** Deja la captura en marcha del jugador sin guardar nada, si la hay. Devuelve qué se paró, para el aviso. */
    public static Optional<String> cancel(UUID owner) {
        return Optional.ofNullable(JOBS.remove(owner)).map(capture -> "captura del sello «" + capture.name + "»");
    }

    /** {@code mio_1}, {@code mio_2}…: el primero que no esté cogido. */
    static String freeName(OwnStamps stamps) {
        for (int number = 1; number < 10_000; number++) {
            String name = "mio_" + number;
            if (!stamps.taken(name)) {
                return name;
            }
        }
        throw new IllegalArgumentException("Pon un nombre al sello");
    }

    /** Lo que se lee de una selección, columna a columna y fila a fila, con el presupuesto de cada tick. */
    private static final class Capture {
        private final UUID owner;
        private final String author;
        private final ServerWorld world;
        private final Region region;
        private final int minimumX;
        private final int minimumZ;
        private final StampCapture.Columns columns;
        private final String name;
        private final String description;
        private final boolean keepWater;
        private final StampCategory category;
        private final boolean replace;
        private final boolean manage;
        private final boolean unlimited;
        private final String source;
        private final int centerY;
        /** El bloque más alto del techo, en una dimensión que lo tenga. */
        private final int ceiling;
        /** Hay techo y la selección está por debajo de él. */
        private final boolean underCeiling;
        private final BlockPos.Mutable position = new BlockPos.Mutable();
        /** Ya se ha leído todo: lo que queda es del hilo de los sellos. */
        private volatile boolean calculating;
        private int next;

        Capture(UUID owner, String author, ServerWorld world, Region region, int minimumX, int minimumZ,
                StampCapture.Columns columns, String name, String description, boolean keepWater,
                StampCategory category, boolean replace, boolean manage, boolean unlimited, String source) {
            this.owner = owner;
            this.author = author;
            this.world = world;
            this.region = region;
            this.minimumX = minimumX;
            this.minimumZ = minimumZ;
            this.columns = columns;
            this.name = name;
            this.description = description;
            this.keepWater = keepWater;
            this.category = category;
            this.replace = replace;
            this.manage = manage;
            this.unlimited = unlimited;
            this.source = source;
            this.centerY = region.getCenter().toBlockPoint().y();
            this.ceiling = world.getBottomY() + world.getLogicalHeight() - 1;
            this.underCeiling = world.getDimension().hasCeiling() && region.getMinimumPoint().y() < ceiling;
        }

        /** Lee columnas hasta el plazo; {@code true} cuando ha terminado. Un chunk sin cargar se carga y se para. */
        boolean step(long deadline) {
            int total = columns.count();
            next = StampColumnWalk.step(next, total, columns.sizeX(), minimumX, minimumZ, new StampColumnWalk.World() {
                @Override
                public boolean loaded(int chunkX, int chunkZ) {
                    return world.getChunkManager().isChunkLoaded(chunkX, chunkZ);
                }

                @Override
                public void load(int chunkX, int chunkZ) {
                    world.getChunk(chunkX, chunkZ);
                }

                @Override
                public void read(int x, int z, int column, int row) {
                    Capture.this.read(x, z, column, row);
                }
            }, () -> System.nanoTime() >= deadline);
            return next >= total;
        }

        private void read(int x, int z, int column, int row) {
            if (!region.contains(BlockVector3.at(x, centerY, z))) {
                columns.set(column, row, StampCapture.NONE, false, null);
                return;
            }
            int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
            if (underCeiling) {
                top = StampCeiling.from(Math.min(top, ceiling), region.getMaximumPoint().y(), world.getBottomY(),
                        y -> !world.getBlockState(position.set(x, y, z)).isSolidBlock(world, position));
            }
            int bottom = Math.max(world.getBottomY(), top - MAX_SCAN);
            boolean water = false;
            for (int y = top; y >= bottom; y--) {
                BlockState state = world.getBlockState(position.set(x, y, z));
                if (state.isAir()) {
                    continue;
                }
                String id = Registries.BLOCK.getId(state.getBlock()).toString();
                TerrainCell cell = TerrainCell.classify(id, false, !state.getFluidState().isEmpty(),
                        state.isSolidBlock(world, position));
                if (cell == TerrainCell.GROUND) {
                    columns.set(column, row, y, water, id);
                    return;
                }
                if (cell.liquid()) {
                    water = true;
                    if (keepWater) {
                        columns.set(column, row, y, true, id);
                        return;
                    }
                }
            }
            columns.set(column, row, StampCapture.NONE, water, null);
        }

        /**
         * Calcula y guarda en el hilo de los sellos, que no se interrumpe; avisa y manda el catálogo nuevo a todos.
         * Mientras calcula se puede cancelar ({@link StampService#cancel}); una vez que empieza a guardar, no.
         */
        void finish(MinecraftServer server, ServerPlayerEntity player) {
            Feedback.status(player, "Sello «" + name + "»: calculando…");
            calculating = true;
            OwnStamps stamps = TerrainService.ownStamps();
            String authorId = owner.toString();
            long created = System.currentTimeMillis();
            PREVIEWS.execute(() -> {
                try {
                    StampCapture.Result result = StampCapture.build(name, columns, category, () -> {
                        if (JOBS.get(owner) != this) {
                            throw new CancellationException();
                        }
                    });
                    if (JOBS.remove(owner, this)) {
                        save(server, stamps, result, authorId, created);
                    }
                } catch (CancellationException exception) {
                    // Quien la canceló ya lo sabe.
                } catch (RuntimeException exception) {
                    failed(server, exception);
                } finally {
                    JOBS.remove(owner, this);
                }
            });
        }

        private void save(MinecraftServer server, OwnStamps stamps, StampCapture.Result result, String authorId,
                          long created) {
            OwnStamp meta = new OwnStamp(name, author, authorId, description, created, columns.sizeX(),
                    columns.sizeZ(), result.above(), result.below(), result.category(), result.hadWater(), source);
            try {
                stamps.save(meta, result.stamp(), replace, authorId, manage, OwnStamps.Limits.DEFAULT, unlimited);
            } catch (RuntimeException exception) {
                failed(server, exception);
                return;
            }
            server.execute(() -> {
                ServerPlayerEntity current = server.getPlayerManager().getPlayer(owner);
                if (current != null) {
                    Feedback.ok(current, Text.literal(String.format(Locale.ROOT,
                            "Sello «%s» guardado: %d × %d columnas, %.0f de alto%s · ya está en la galería, en «Míos» ",
                            name, columns.sizeX(), columns.sizeZ(), result.above() + result.below(),
                            result.below() > 0.5 && result.above() > 0.5 ? " (sube y hunde)" : ""))
                            .append(Feedback.fix("[usar]", "/komaedit pincel heightmap " + name))
                            .append(Text.literal(" "))
                            .append(Feedback.fix("[describir]", "/komaedit sello describir " + name + " ")));
                }
                sendCatalogToAll(server);
            });
        }

        private void failed(MinecraftServer server, Throwable throwable) {
            server.execute(() -> {
                ServerPlayerEntity current = server.getPlayerManager().getPlayer(owner);
                if (current != null) {
                    Feedback.error(current, "Sello «" + name + "»: " + TerrainService.readable(throwable));
                }
            });
        }
    }

    // ---------------------------------------------------------------- borrar y describir

    public static void delete(ServerPlayerEntity player, String input) {
        KomaPermissions.require(player, CAPTURE);
        String name = StampCatalog.normalize(input);
        boolean manage = KomaPermissions.can(player, MANAGE);
        OwnStamps stamps = TerrainService.ownStamps();
        MinecraftServer server = player.getServer();
        UUID actor = player.getUuid();
        PREVIEWS.execute(() -> {
            try {
                stamps.delete(name, actor.toString(), manage);
                changed(server, actor, "Sello «" + name + "» borrado");
            } catch (RuntimeException exception) {
                refused(server, actor, exception);
            }
        });
    }

    public static void describe(ServerPlayerEntity player, String input, String text) {
        KomaPermissions.require(player, CAPTURE);
        String name = StampCatalog.normalize(input);
        boolean manage = KomaPermissions.can(player, MANAGE);
        OwnStamps stamps = TerrainService.ownStamps();
        MinecraftServer server = player.getServer();
        UUID actor = player.getUuid();
        PREVIEWS.execute(() -> {
            try {
                stamps.describe(name, text, actor.toString(), manage);
                changed(server, actor, "Descripción del sello «" + name + "» cambiada");
            } catch (RuntimeException exception) {
                refused(server, actor, exception);
            }
        });
    }

    /** De vuelta en el hilo del servidor: lo dice y manda el catálogo nuevo a todos. */
    private static void changed(MinecraftServer server, UUID actor, String done) {
        server.execute(() -> {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(actor);
            if (player != null) {
                Feedback.ok(player, done);
            }
            sendCatalogToAll(server);
        });
    }

    private static void refused(MinecraftServer server, UUID actor, RuntimeException exception) {
        String reason = TerrainService.readable(exception);
        server.execute(() -> {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(actor);
            if (player != null) {
                Feedback.error(player, reason);
            }
        });
    }

    /** Todos los sellos propios, leídos en el hilo de los sellos: para sugerirlos y para {@code sello lista}. */
    public static CompletableFuture<List<OwnStamps.Entry>> list() {
        OwnStamps stamps = TerrainService.ownStamps();
        return CompletableFuture.supplyAsync(() -> stamps.list(), PREVIEWS);
    }

    // ---------------------------------------------------------------- Studio

    private static void handle(ServerPlayerEntity player, StampPayloads.StampsRequest request) {
        if (!KomaPermissions.canAccess(player)) {
            return;
        }
        switch (request.action()) {
            case StampPayloads.StampsRequest.CATALOG -> {
                long now = System.currentTimeMillis();
                Long last = LAST_CATALOG.get(player.getUuid());
                if (last != null && now - last < CATALOG_COOLDOWN_MILLIS) {
                    return;
                }
                LAST_CATALOG.put(player.getUuid(), now);
                sendCatalog(player);
            }
            case StampPayloads.StampsRequest.PREVIEWS -> {
                UUID viewer = player.getUuid();
                StampPreviewOutbox<OwnStamps.Preview> outbox = OUTBOX.computeIfAbsent(viewer,
                        key -> new StampPreviewOutbox<>());
                // La que ya se lee o espera no se vuelve a leer: pedirlas sin parar no cuesta nada.
                List<String> wanted = new ArrayList<>();
                for (String hash : request.values()) {
                    if (!wanted.contains(hash) && outbox.request(hash)) {
                        wanted.add(hash);
                    }
                }
                if (wanted.isEmpty()) {
                    return;
                }
                OwnStamps stamps = TerrainService.ownStamps();
                PREVIEWS.execute(() -> {
                    List<String> missing = new ArrayList<>(wanted);
                    for (OwnStamps.Entry entry : stamps.list()) {
                        if (missing.remove(entry.hash())) {
                            try {
                                outbox.offer(entry.hash(), stamps.preview(entry, OwnStamps.Preview.SIDE));
                            } catch (RuntimeException exception) {
                                outbox.failed(entry.hash());
                                KomaEditMod.LOGGER.warn("KomaEdit: no se pudo leer el sello {}: {}", entry.name(),
                                        exception.getMessage());
                            }
                        }
                    }
                    missing.forEach(outbox::failed);
                });
            }
            default -> {
            }
        }
    }

    /** El catálogo de los sellos propios para el Studio. */
    public static void sendCatalog(ServerPlayerEntity player) {
        sendCatalogs(player.getServer(), List.of(player));
    }

    public static void sendCatalogToAll(MinecraftServer server) {
        if (server != null) {
            sendCatalogs(server, server.getPlayerManager().getPlayerList());
        }
    }

    /**
     * Lista la carpeta en el hilo de los sellos, una vez para todos los que esperan al empezar, y lo manda desde el del
     * servidor. Quien lo pida después de empezar entra en el listado siguiente: puede haber cambiado algo.
     */
    private static void sendCatalogs(MinecraftServer server, Collection<ServerPlayerEntity> players) {
        for (ServerPlayerEntity player : players) {
            if (ServerPlayNetworking.canSend(player, StampPayloads.StampsCatalog.ID)) {
                CATALOG_WAITING.add(player.getUuid());
            }
        }
        if (CATALOG_WAITING.isEmpty()) {
            return;
        }
        OwnStamps stamps = TerrainService.ownStamps();
        PREVIEWS.execute(() -> {
            List<UUID> viewers = new ArrayList<>(CATALOG_WAITING);
            viewers.removeIf(viewer -> !CATALOG_WAITING.remove(viewer));
            if (viewers.isEmpty()) {
                return;
            }
            List<OwnStamps.Entry> entries = stamps.list();
            server.execute(() -> {
                for (UUID viewer : viewers) {
                    ServerPlayerEntity player = server.getPlayerManager().getPlayer(viewer);
                    if (player != null) {
                        sendCatalog(player, entries);
                    }
                }
            });
        });
    }

    private static void sendCatalog(ServerPlayerEntity player, List<OwnStamps.Entry> entries) {
        if (!ServerPlayNetworking.canSend(player, StampPayloads.StampsCatalog.ID)) {
            return;
        }
        String viewer = player.getUuid().toString();
        List<OwnStampSummary> summaries = new ArrayList<>();
        for (OwnStamps.Entry entry : entries) {
            OwnStamp meta = entry.meta();
            summaries.add(new OwnStampSummary(entry.name(), meta.author(), meta.description(), meta.category(),
                    (float) meta.heightRatio(), (float) entry.neutral(), entry.hash(), meta.sizeX(), meta.sizeZ(),
                    meta.ownedBy(viewer)));
        }
        ServerPlayNetworking.send(player, new StampPayloads.StampsCatalog(summaries, KomaPermissions.can(player, CAPTURE),
                KomaPermissions.can(player, MANAGE)));
    }

    private static void sendPreviews(MinecraftServer server) {
        if (OUTBOX.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, StampPreviewOutbox<OwnStamps.Preview>> entry : OUTBOX.entrySet()) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            if (player == null || !ServerPlayNetworking.canSend(player, StampPayloads.StampsPreview.ID)) {
                continue;
            }
            for (OwnStamps.Preview preview : entry.getValue().poll(PREVIEW_BYTES_PER_TICK,
                    ready -> ready.values().length * 2)) {
                ServerPlayNetworking.send(player, new StampPayloads.StampsPreview(preview));
            }
        }
        OUTBOX.entrySet().removeIf(entry -> entry.getValue().isEmpty()
                || server.getPlayerManager().getPlayer(entry.getKey()) == null);
    }
}

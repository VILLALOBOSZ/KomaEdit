package com.komainu.moxia.vdm;

import com.komainu.moxia.KomaEditMod;
import com.komainu.moxia.config.KomaEditConfig;
import com.komainu.moxia.feedback.Feedback;
import com.komainu.moxia.performance.PlayerLeave;
import com.komainu.moxia.permission.KomaPermissions;
import com.komainu.moxia.terrain.StampPreviewOutbox;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Los VDM del servidor: la carpeta {@code config/komaedit/vdm} y su hilo. Un EXR grande tarda en leerse, así que nunca
 * se lee en el hilo del servidor.
 */
public final class VdmService {
    private static volatile VdmCatalog catalog;
    static final ExecutorService READER = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "KomaEdit VDM");
        thread.setDaemon(true);
        return thread;
    });

    /** El pincel VDM: también para ver su galería. */
    public static final String USE = KomaPermissions.BUILD + ".brush.vdm";
    private static final int PREVIEW_BYTES_PER_TICK = 48 * 1024;
    private static final Set<String> READING = ConcurrentHashMap.newKeySet();
    /** Los que se le deben a cada jugador, sin repetir y con tope. */
    private static final Map<UUID, StampPreviewOutbox<VdmPayloads.VdmPreview>> OUTBOX = new ConcurrentHashMap<>();
    private static final Map<String, VdmPayloads.VdmPreview> PREVIEWS = new ConcurrentHashMap<>();
    private static final Set<UUID> LISTING = ConcurrentHashMap.newKeySet();

    private VdmService() {
    }

    /** La primera vez crea la carpeta con su explicación. */
    public static VdmCatalog catalog() {
        VdmCatalog current = catalog;
        if (current == null) {
            synchronized (VdmService.class) {
                current = catalog;
                if (current == null) {
                    current = new VdmCatalog(KomaEditConfig.directory().resolve("vdm"));
                    try {
                        if (current.writeReadme()) {
                            KomaEditMod.LOGGER.info("KomaEdit: carpeta para VDM propios en {}", current.directory());
                        }
                    } catch (IOException exception) {
                        KomaEditMod.LOGGER.warn("KomaEdit: no se pudo preparar la carpeta de VDM {}: {}",
                                current.directory(), exception.getMessage());
                    }
                    catalog = current;
                }
            }
        }
        return current;
    }

    /** Los paquetes de la galería del Studio. */
    public static void register() {
        PayloadTypeRegistry.playC2S().register(VdmPayloads.VdmRequest.ID, VdmPayloads.VdmRequest.CODEC);
        PayloadTypeRegistry.playS2C().register(VdmPayloads.VdmNames.ID, VdmPayloads.VdmNames.CODEC);
        PayloadTypeRegistry.playS2C().register(VdmPayloads.VdmPreview.ID, VdmPayloads.VdmPreview.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(VdmPayloads.VdmRequest.ID, (payload, context) ->
                context.server().execute(() -> handle(context.player(), payload.name())));
        ServerTickEvents.END_SERVER_TICK.register(VdmService::sendPreviews);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            OUTBOX.clear();
            PREVIEWS.clear();
            LISTING.clear();
            READING.clear();
        });
        PlayerLeave.register((handler, server) -> {
            OUTBOX.remove(handler.player.getUuid());
            LISTING.remove(handler.player.getUuid());
        });
    }

    private static void handle(ServerPlayerEntity player, String name) {
        if (!KomaPermissions.canAccess(player) || !KomaPermissions.can(player, USE)) {
            return;
        }
        MinecraftServer server = player.getServer();
        UUID viewer = player.getUuid();
        if (name.isEmpty()) {
            // Una lista a la vez por jugador: pedirla sin parar no llena la cola.
            if (LISTING.add(viewer)) {
                READER.execute(() -> {
                    List<VdmCatalog.Entry> entries = catalog().entries();
                    PREVIEWS.keySet().retainAll(entries.stream().map(VdmCatalog.Entry::name).toList());
                    server.execute(() -> {
                        ServerPlayerEntity current = server.getPlayerManager().getPlayer(viewer);
                        if (LISTING.remove(viewer) && current != null
                                && ServerPlayNetworking.canSend(current, VdmPayloads.VdmNames.ID)) {
                            ServerPlayNetworking.send(current, new VdmPayloads.VdmNames(entries));
                        }
                    });
                });
            }
            return;
        }
        StampPreviewOutbox<VdmPayloads.VdmPreview> outbox = OUTBOX.computeIfAbsent(viewer,
                key -> new StampPreviewOutbox<>());
        if (outbox.request(name)) {
            READER.execute(() -> {
                VdmPayloads.VdmPreview preview = preview(name);
                if (preview == null) {
                    outbox.failed(name);
                } else {
                    outbox.offer(name, preview);
                }
            });
        }
    }

    /** Un EXR en pequeño, leído una vez para todos los jugadores; {@code null} si no existe. */
    private static VdmPayloads.VdmPreview preview(String name) {
        VdmCatalog.Entry entry = null;
        try {
            entry = catalog().entry(name);
            if (entry == null) {
                return null;
            }
            VdmPayloads.VdmPreview ready = PREVIEWS.get(entry.name());
            if (ready == null || ready.version() != entry.version()) {
                ready = VdmPayloads.VdmPreview.of(entry.name(), entry.version(), catalog().load(entry.name()));
                PREVIEWS.put(entry.name(), ready);
            }
            return ready;
        } catch (IOException | IllegalArgumentException exception) {
            if (entry == null) {
                return null;
            }
            VdmPayloads.VdmPreview broken = VdmPayloads.VdmPreview.unreadable(entry.name(), entry.version(),
                    exception.getMessage());
            PREVIEWS.put(entry.name(), broken);
            return broken;
        }
    }

    private static void sendPreviews(MinecraftServer server) {
        OUTBOX.forEach((viewer, outbox) -> {
            if (outbox.isEmpty()) {
                return;
            }
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(viewer);
            for (VdmPayloads.VdmPreview preview : outbox.poll(PREVIEW_BYTES_PER_TICK, VdmPayloads.VdmPreview::bytes)) {
                if (player != null && ServerPlayNetworking.canSend(player, VdmPayloads.VdmPreview.ID)) {
                    ServerPlayNetworking.send(player, preview);
                }
            }
        });
    }

    /** Al elegir el pincel: comprueba que el VDM existe y empieza a leerlo. */
    public static void prepare(ServerPlayerEntity player, String name) {
        try {
            if (!catalog().ready(name)) {
                read(player, name);
            } else {
                catalog().load(name);
            }
        } catch (IOException exception) {
            throw unreadable(name, exception);
        }
    }

    /**
     * El VDM en un clic. Si es un EXR que aún no está leído (o que ha cambiado), lo lee aparte y pide que se repita el
     * clic.
     */
    public static VdmMap now(ServerPlayerEntity player, String name) {
        try {
            if (catalog().ready(name)) {
                return catalog().load(name);
            }
        } catch (IOException exception) {
            throw unreadable(name, exception);
        }
        read(player, name);
        throw new IllegalStateException("leyendo «" + name + "»; repite el clic en un momento");
    }

    /** Lee un EXR en el hilo de los VDM y, si no se puede, se lo dice al jugador. Cada archivo, una vez a la vez. */
    private static void read(ServerPlayerEntity player, String name) {
        if (!READING.add(name)) {
            return;
        }
        MinecraftServer server = player.getServer();
        UUID id = player.getUuid();
        READER.execute(() -> {
            String problem = null;
            try {
                catalog().load(name);
            } catch (IOException | IllegalArgumentException exception) {
                problem = unreadable(name, exception).getMessage();
            } finally {
                READING.remove(name);
            }
            if (problem != null) {
                String text = problem;
                server.execute(() -> {
                    ServerPlayerEntity current = server.getPlayerManager().getPlayer(id);
                    if (current != null) {
                        Feedback.error(current, text);
                    }
                });
            }
        });
    }

    private static IllegalArgumentException unreadable(String name, Exception exception) {
        return new IllegalArgumentException("No se pudo leer el VDM " + name + ": " + exception.getMessage(), exception);
    }
}

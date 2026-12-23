package com.komainu.moxia.vdm;

import com.komainu.moxia.KomaEditMod;
import com.komainu.moxia.config.KomaEditConfig;
import com.komainu.moxia.feedback.Feedback;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.io.IOException;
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

    private static final Set<String> READING = ConcurrentHashMap.newKeySet();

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

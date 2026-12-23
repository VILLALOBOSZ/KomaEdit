package com.komainu.moxia.client.terrain;

import com.komainu.moxia.studio.tools.ui.VdmShelf;
import com.komainu.moxia.studio.ui.ChoiceThumbnails;
import com.komainu.moxia.studio.ui.StudioImage;
import com.komainu.moxia.vdm.VdmCatalog;
import com.komainu.moxia.vdm.VdmMap;
import com.komainu.moxia.vdm.VdmPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Los VDM de la carpeta del servidor en el cliente: la última lista y los que ya llegaron en pequeño. Cada uno se pide
 * una vez; si su archivo cambia, cambia su versión y se pide otra vez. Se vacía al salir del servidor. Todo pasa en el
 * hilo del cliente (la miniatura se pinta en el de las miniaturas).
 */
public final class ClientVdmCatalog {
    private static final long REFRESH_MILLIS = 3_000L;

    private static List<VdmCatalog.Entry> entries = List.of();
    private static List<String> names = List.of();
    private static long refreshedAt;
    private static final Map<String, Received> RECEIVED = new HashMap<>();
    private static final Set<VdmCatalog.Entry> REQUESTED = new HashSet<>();

    /** @param map {@code null} si no se puede leer */
    private record Received(long version, VdmMap map, String problem) {
    }

    public static final VdmShelf SHELF = new VdmShelf() {
        @Override
        public List<String> list() {
            return names;
        }

        @Override
        public StudioImage thumbnail(String name) {
            Received received = received(name);
            return received == null || received.map == null ? null
                    : ChoiceThumbnails.vdm(name + "/" + received.version, received.map);
        }

        @Override
        public String problem(String name) {
            Received received = received(name);
            return received == null || received.problem.isEmpty() ? null : received.problem;
        }

        @Override
        public void refresh(boolean force) {
            long now = System.currentTimeMillis();
            if (!force && now - refreshedAt < REFRESH_MILLIS) {
                return;
            }
            refreshedAt = now;
            if (ClientPlayNetworking.canSend(VdmPayloads.VdmRequest.ID)) {
                ClientPlayNetworking.send(new VdmPayloads.VdmRequest(""));
            }
        }
    };

    private ClientVdmCatalog() {
    }

    /** El de esa versión si ya llegó; si no, lo pide y da {@code null}. */
    private static Received received(String name) {
        for (VdmCatalog.Entry entry : entries) {
            if (!entry.name().equals(name)) {
                continue;
            }
            Received received = RECEIVED.get(name);
            if (received != null && received.version == entry.version()) {
                return received;
            }
            if (ClientPlayNetworking.canSend(VdmPayloads.VdmRequest.ID) && REQUESTED.add(entry)) {
                ClientPlayNetworking.send(new VdmPayloads.VdmRequest(name));
            }
            return null;
        }
        return null;
    }

    public static void update(VdmPayloads.VdmNames payload) {
        entries = payload.entries();
        names = entries.stream().map(VdmCatalog.Entry::name).toList();
        RECEIVED.keySet().retainAll(names);
        REQUESTED.retainAll(entries);
    }

    public static void receive(VdmPayloads.VdmPreview preview) {
        RECEIVED.put(preview.name(), new Received(preview.version(), preview.map(), preview.problem()));
    }

    public static void clear() {
        entries = List.of();
        names = List.of();
        refreshedAt = 0L;
        RECEIVED.clear();
        REQUESTED.clear();
    }
}

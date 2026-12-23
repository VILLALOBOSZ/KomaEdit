package com.komainu.moxia.client;

import com.komainu.moxia.performance.ConnectionCleanup;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/**
 * Lo que cada parte del cliente olvida al salir de un servidor (y, por si acaso, al entrar en otro): se apunta aquí
 * ({@link #register}) y no en {@link ClientPlayConnectionEvents#DISCONNECT}, que Fabric lanza desde el hilo de red. El
 * porqué, en {@link ConnectionCleanup}.
 */
public final class ClientLeave {
    private static final ConnectionCleanup CLEANUP = new ConnectionCleanup();

    private ClientLeave() {
    }

    /**
     * @param what de qué es, para el registro si falla
     * @param step lo que se olvida, en el hilo de render
     */
    public static void register(String what, ConnectionCleanup.Step step) {
        CLEANUP.add(what, step);
    }

    /** Engancha los eventos de Fabric. Va lo primero al iniciar el cliente: limpia antes de que nadie mire el tick. */
    static void install() {
        // INIT y no JOIN: corre al crear la conexión, antes de que llegue el primer paquete del servidor nuevo.
        ClientPlayConnectionEvents.INIT.register((handler, client) -> CLEANUP.opened(handler));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> CLEANUP.closed(handler));
        ClientTickEvents.START_CLIENT_TICK.register(client -> CLEANUP.tick());
    }
}

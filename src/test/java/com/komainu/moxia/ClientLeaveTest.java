package com.komainu.moxia;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lo que el cliente olvida al cambiar de servidor, siguiendo el bytecode ({@link InitReach}).
 *
 * <p>Fabric lanza {@code ClientPlayConnectionEvents.DISCONNECT} casi siempre desde el hilo de red: borrar ahí un
 * holograma ya subido a la tarjeta gráfica lanza y se lleva por delante a las limpiezas que van detrás, y lo que se
 * encola con {@code client.execute} lo tira {@code MinecraftClient.disconnect}, que vacía la cola.</p>
 */
class ClientLeaveTest {
    private static final String FABRIC = "net/fabricmc/fabric/api/client/networking/v1/";
    /** Lo que cambia al llegar algo del servidor y no es del servidor, con el porqué. */
    private static final Map<String, String> KEPT = Map.of(
            "display/ClientDisplaySettings.current", "los ajustes del jugador, leídos la primera vez que hacen falta",
            "world/ClientWorldSettings.current", "los ajustes del jugador, leídos la primera vez que hacen falta",
            "display/DisplayEditorClient.notice", "un aviso que se borra solo en unos segundos",
            "display/DisplayEditorClient.noticeAt", "cuándo salió ese aviso",
            "gizmo/GhostClient.notice", "un aviso que se borra solo en unos segundos",
            "gizmo/GhostClient.noticeAt", "cuándo salió ese aviso",
            "gui/studio/ToolClientState.jobAt", "la hora del último progreso; sin progreso no se mira",
            "world/GhostRenderer.broken", "si falló al dibujar; cada fantasma nuevo empieza de cero",
            "world/WorldFeedbackClient.lastSound", "la hora del último sonido, para no repetirlos");

    @Test
    void onlyTheBridgeListensToFabricsDisconnect() {
        Set<String> direct = new TreeSet<>();
        InitOrderTest.reach().registrations(FABRIC + "ClientPlayConnectionEvents$Disconnect").values().forEach(from ->
                direct.add(from.owner().substring(InitReach.OURS.length())));
        direct.remove("client/ClientLeave");
        // Las barras tienen aún la suya: solo toca campos (ni la tarjeta gráfica ni la cola) y no lanza.
        direct.remove("client/hotbar/HotbarControls");
        assertEquals(List.of(), List.copyOf(direct), "llega desde el hilo de red: apúntalo con ClientLeave.register");
    }

    @Test
    void whatTheServerToldIsForgotten() {
        InitReach reach = InitOrderTest.reach();
        Set<String> told = reach.lifecycle(reach.registrations(FABRIC + "ClientPlayNetworking$PlayPayloadHandler"),
                null).cleared();
        Set<String> forgotten = reach.lifecycle(reach.registrations(InitReach.OURS
                + "performance/ConnectionCleanup$Step"), null).cleared();
        // Si dejara de seguir lo que llega por la red, la prueba pasaría sin mirar nada.
        assertTrue(told.size() > 60, "solo " + told.size() + " campos escritos por lo que manda el servidor");
        Set<String> kept = new TreeSet<>();
        for (String field : told) {
            String name = field.substring((InitReach.OURS + "client/").length());
            if (field.startsWith(InitReach.OURS + "client/") && !name.startsWith("hotbar/")
                    && !forgotten.contains(field) && !KEPT.containsKey(name)) {
                kept.add(name);
            }
        }
        assertEquals(List.of(), List.copyOf(kept), "lo contó un servidor y llega al siguiente: olvídalo en lo que"
                + " apunta su clase con ClientLeave.register");
    }
}

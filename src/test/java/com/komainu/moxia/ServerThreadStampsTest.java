package com.komainu.moxia;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.MethodNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Listar los sellos propios lee y descodifica todos los PNG de la carpeta (100 sellos: de 2 a 4 segundos la primera
 * vez), y se hacía en el hilo del servidor al abrir el Studio, al sugerir un nombre, al borrar uno y otra vez por cada
 * jugador conectado. Se sigue el bytecode ({@link InitReach}) desde lo que corre en el hilo del servidor: no debe llegar
 * al listado, que va en el hilo de los sellos (o en el de los paquetes).
 */
class ServerThreadStampsTest {
    private static final String OWN_STAMPS = InitReach.OURS + "terrain/OwnStamps";
    /** Lo que recorre la carpeta entera o espera a quien la recorre. */
    private static final List<String> SLOW = List.of("list", "save", "delete", "describe", "countBy");

    @Test
    void theServerThreadDoesNotListTheStamps() {
        InitReach reach = InitOrderTest.reach();
        Map<String, Predicate<String>> entries = Map.of(
                "terrain/StampService", List.of("handle", "capture", "sendCatalog", "sendCatalogToAll", "delete",
                        "describe")::contains,
                "command/StampCommands", name -> name.equals("run") || name.startsWith("lambda$static$"),
                "command/ShareCommands", List.of("list", "suggestThings")::contains,
                "terrain/HeightmapBrush", "parse"::equals);
        entries.forEach((type, names) -> {
            List<InitReach.MethodId> methods = methods(reach, InitReach.OURS + type, names);
            assertFalse(methods.isEmpty(), "ya no existe lo que se vigila en " + type);
            for (InitReach.MethodId method : methods) {
                InitReach.Phase phase = reach.follow(List.of(method), null);
                assertEquals(List.of(), phase.methods().stream()
                        .filter(id -> id.owner().equals(OWN_STAMPS) && SLOW.contains(id.name()))
                        .map(id -> id.label() + " ← " + String.join(" ← ", phase.path(id))).toList(),
                        method.label() + " corre en el hilo del servidor: mándalo al de los sellos");
            }
        });
    }

    /** Si el análisis dejara de seguir las llamadas, la prueba de arriba pasaría sin mirar nada. */
    @Test
    void theAnalyzerSeesTheListing() {
        InitReach reach = InitOrderTest.reach();
        InitReach.Phase threads = reach.threads(reach.submissions(List.of(InitReach.OURS + "terrain/StampService")));
        assertTrue(threads.methods().stream().anyMatch(id -> id.owner().equals(OWN_STAMPS) && id.name().equals("list")));
    }

    /**
     * {@code AsyncEngine} hace un cálculo por jugador y el nuevo corta el anterior sin decir nada: el sello cortaba el
     * árbol o el degradado que se estuviera calculando, y lanzar cualquier cosa después de capturar perdía el sello.
     */
    @Test
    void aCaptureDoesNotCancelOtherCalculationsNorTheyIt() {
        assertEquals(List.of(), InitOrderTest.reach().asyncEngineSubmissions().values().stream()
                .filter(from -> from.owner().startsWith(InitReach.OURS + "terrain/StampService"))
                .map(InitReach.MethodId::label).toList());
    }

    /** {@code /komaedit cancel} decía que no había nada en marcha mientras se leía el terreno de un sello. */
    @Test
    void cancelStopsACapture() {
        InitReach reach = InitOrderTest.reach();
        InitReach.Phase cancel = reach.follow(methods(reach, InitReach.OURS + "command/PreviewCommands",
                "stopAll"::equals), null);
        assertTrue(cancel.cleared().stream().anyMatch(field -> field.endsWith("terrain/StampService.JOBS")),
                "vacía " + cancel.cleared());
    }

    private static List<InitReach.MethodId> methods(InitReach reach, String owner, Predicate<String> names) {
        List<InitReach.MethodId> found = new ArrayList<>();
        for (MethodNode method : reach.node(owner).methods) {
            if (names.test(method.name)) {
                found.add(new InitReach.MethodId(owner, method.name, method.desc));
            }
        }
        return found;
    }
}

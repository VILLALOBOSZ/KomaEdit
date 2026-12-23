package com.komainu.moxia;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * El patrón por posición de una edición corre durante muchos ticks, y mientras tanto el jugador puede cruzar un
 * portal. Si pregunta al jugador en qué mundo está ({@code player.getServerWorld()}), a mitad de la edición lee la
 * dimensión nueva y pinta según lo que haya allí: el degradado y «Pintar selección» lo hacían. El mundo se guarda al
 * pedir la edición. Se mira el bytecode, porque un patrón de verdad necesita el juego en marcha.
 */
class CapturedWorldTest {
    private static final String OURS = "com/komainu/moxia/";
    private static final String PATTERN = OURS + "edit/BatchEditService$PositionPattern";
    private static final Set<String> PLAYERS = Set.of("net/minecraft/server/network/ServerPlayerEntity",
            "net/minecraft/entity/player/PlayerEntity", "net/minecraft/entity/Entity");

    private final Map<String, ClassNode> classes = new HashMap<>();

    private record Method(String owner, String name, String descriptor) {
        @Override
        public String toString() {
            return owner.substring(owner.lastIndexOf('/') + 1) + "." + name;
        }
    }

    @Test
    void noPositionPatternAsksWhereThePlayerIsNow() throws IOException {
        load();
        List<Method> patterns = patterns();
        // Si dejara de encontrarlos, la prueba pasaría sin mirar nada.
        assertTrue(patterns.stream().anyMatch(method -> method.owner().endsWith("/GradientService")),
                "no ve el patrón del degradado: " + patterns);
        assertTrue(patterns.size() >= 5, "solo " + patterns.size() + " patrones");
        List<String> found = new ArrayList<>();
        for (Method pattern : patterns) {
            found.addAll(readsThePlayersWorld(pattern));
        }
        assertEquals(List.of(), found, "guarda el mundo antes de mandar la edición: el jugador puede cambiar de"
                + " dimensión mientras se aplica");
    }

    /**
     * Todo lo que encola una edición pasa por {@code WorldChange}: es lo que para un resultado calculado para la
     * dimensión de antes cuando el jugador ya está en otra.
     */
    @Test
    void everyEditChecksThatThePlayerIsNotChangingWorlds() throws IOException {
        load();
        List<Method> entries = classes.get(OURS + "edit/BatchEditService").methods.stream()
                .filter(method -> method.name.startsWith("submit"))
                .map(method -> new Method(OURS + "edit/BatchEditService", method.name, method.desc)).toList();
        assertTrue(entries.size() >= 5, entries.toString());
        List<Method> unchecked = entries.stream().filter(entry -> calls(entry, (owner, name) ->
                owner.equals(OURS + "performance/WorldChange") && name.equals("requireSettled")).isEmpty()).toList();
        assertEquals(List.of(), unchecked);
    }

    private void load() throws IOException {
        Path root = Path.of(System.getProperty("komaedit.mainClasses", "build/classes/java/main"));
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".class")).toList()) {
                ClassNode node = new ClassNode();
                new ClassReader(Files.readAllBytes(file)).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                classes.put(node.name, node);
            }
        }
    }

    /** El cuerpo de cada patrón: el de las lambdas y las referencias a métodos, y el de las clases que lo implementan. */
    private List<Method> patterns() {
        List<Method> result = new ArrayList<>();
        for (ClassNode owner : classes.values()) {
            if (owner.interfaces.contains(PATTERN)) {
                owner.methods.stream().filter(method -> method.name.equals("pattern"))
                        .forEach(method -> result.add(new Method(owner.name, method.name, method.desc)));
            }
            for (MethodNode method : owner.methods) {
                for (AbstractInsnNode instruction : method.instructions) {
                    if (instruction instanceof InvokeDynamicInsnNode dynamic
                            && Type.getReturnType(dynamic.desc).getInternalName().equals(PATTERN)
                            && dynamic.bsmArgs.length > 1 && dynamic.bsmArgs[1] instanceof Handle body) {
                        result.add(new Method(body.getOwner(), body.getName(), body.getDesc()));
                    }
                }
            }
        }
        return result;
    }

    private List<String> readsThePlayersWorld(Method pattern) {
        return calls(pattern, (owner, name) -> PLAYERS.contains(owner) && (name.equals("getServerWorld")
                || name.equals("getWorld") || name.equals("getEntityWorld")));
    }

    /** Desde dónde se llega a una llamada así, siguiendo las de KomaEdit. */
    private List<String> calls(Method pattern, BiPredicate<String, String> wanted) {
        List<String> found = new ArrayList<>();
        Set<Method> seen = new HashSet<>(Set.of(pattern));
        Deque<Method> work = new ArrayDeque<>(seen);
        while (!work.isEmpty()) {
            Method current = work.pop();
            ClassNode owner = classes.get(current.owner());
            MethodNode body = owner == null ? null : owner.methods.stream()
                    .filter(method -> method.name.equals(current.name()) && method.desc.equals(current.descriptor()))
                    .findFirst().orElse(null);
            if (body == null) {
                continue;
            }
            for (AbstractInsnNode instruction : body.instructions) {
                if (!(instruction instanceof MethodInsnNode call)) {
                    continue;
                }
                if (wanted.test(call.owner, call.name)) {
                    found.add(pattern + " → " + current);
                }
                Method next = new Method(call.owner, call.name, call.desc);
                if (call.owner.startsWith(OURS) && seen.add(next)) {
                    work.add(next);
                }
            }
        }
        return found;
    }
}

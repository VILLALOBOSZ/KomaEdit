package com.komainu.moxia.worldedit;

import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.world.World;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Con {@code //world minecraft:the_nether} puesto y el jugador en el mundo normal, KomaEdit leía el normal y escribía
 * en el Nether: {@code LocalSession.createEditSession} usa el mundo puesto si lo hay.
 */
class WorldOverrideTest {
    /** La clase que aún abre las suyas a mano; se quita de aquí al pasarla a {@code WorldEditService.editSession}. */
    private static final String PENDING = "com/komainu/moxia/edit/BatchEditService";

    @Test
    void theEditIsOpenedWithoutTheWorldSetAndItIsPutBack() {
        World nether = (World) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{World.class},
                (proxy, method, arguments) -> null);
        LocalSession session = new LocalSession();
        session.setWorldOverride(nether);
        assertFalse(WorldEditService.withoutWorldOverride(session, session::hasWorldOverride),
                "se abriría en el mundo de //world");
        assertSame(nether, session.getWorldOverride(), "el //world del jugador sigue puesto para WorldEdit");
        assertThrows(IllegalStateException.class, () -> WorldEditService.withoutWorldOverride(session, () -> {
            throw new IllegalStateException("no se pudo abrir");
        }));
        assertSame(nether, session.getWorldOverride());
    }

    @Test
    void everyEditIsOpenedThere() throws IOException {
        List<String> direct = new ArrayList<>();
        Path root = Path.of(System.getProperty("komaedit.mainClasses", "build/classes/java/main"));
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".class")).toList()) {
                ClassNode node = new ClassNode();
                new ClassReader(Files.readAllBytes(file)).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                for (MethodNode method : node.methods) {
                    for (AbstractInsnNode instruction : method.instructions) {
                        if (instruction instanceof MethodInsnNode call && call.name.equals("createEditSession")
                                && call.owner.equals("com/sk89q/worldedit/LocalSession")) {
                            direct.add(node.name);
                        }
                    }
                }
            }
        }
        direct.removeIf(PENDING::equals);
        assertEquals(List.of("com/komainu/moxia/worldedit/WorldEditService"), direct,
                "abre las ediciones con WorldEditService.editSession");
    }
}

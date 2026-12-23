package com.komainu.moxia;

import com.komainu.moxia.brush.BrushToolInputs;
import com.komainu.moxia.display.DisplayService;
import com.komainu.moxia.performance.RequestBudget;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Los clics de pincel y las acciones de displays se atienden con tope por jugador: cada uno puede costar un rayo de
 * 192 bloques y leer una zona, o copiar decenas de entidades, y un cliente modificado los mandaba sin parar.
 */
class RequestBrakesTest {
    private static final long SECOND = 1_000_000_000L;

    /** Cuántas de {@code perSecond} peticiones por segundo se atienden durante {@code seconds}. */
    private static int served(Supplier<RequestBudget> brake, int perSecond, int seconds) {
        RequestBudget budget = brake.get();
        int served = 0;
        for (int request = 0; request < perSecond * seconds; request++) {
            if (budget.allow(new UUID(0, 1), request * SECOND / perSecond)) {
                served++;
            }
        }
        return served;
    }

    @Test
    void aFastHumanDoesNotNoticeThem() {
        // Mantener el clic con la colocación rápida puesta manda uno por tick; pulsando a mano no se pasa de 15.
        assertEquals(20 * 60, served(BrushToolInputs::brake, 20, 60));
        assertEquals(15 * 60, served(DisplayService::pickBrake, 15, 60));
        assertEquals(8 * 60, served(DisplayService::actBrake, 8, 60));
        // Un tirón de red suelta de golpe lo de dos segundos.
        RequestBudget budget = BrushToolInputs.brake();
        for (int click = 0; click < 40; click++) {
            assertTrue(budget.allow(new UUID(0, 1), 0L), "el clic " + click);
        }
    }

    @Test
    void aFloodIsCut() {
        assertTrue(served(BrushToolInputs::brake, 10_000, 10) <= 40 + 30 * 10 + 1);
        assertTrue(served(DisplayService::pickBrake, 10_000, 10) <= 40 + 20 * 10 + 1);
        assertTrue(served(DisplayService::actBrake, 10_000, 10) <= 20 + 8 * 10 + 1);
    }

    /** Lo que llega por paquete pasa por el freno (el recibidor necesita un jugador de verdad: se mira el bytecode). */
    @Test
    void theReceiversAskTheBrake() throws IOException {
        assertTrue(asks("brush/BrushToolInputs", "handle"));
        assertTrue(asks("display/DisplayService", "act"));
        assertTrue(asks("display/DisplayService", "pick"));
    }

    private static boolean asks(String owner, String method) throws IOException {
        Path root = Path.of(System.getProperty("komaedit.mainClasses", "build/classes/java/main"));
        ClassNode node = new ClassNode();
        new ClassReader(Files.readAllBytes(root.resolve("com/komainu/moxia/" + owner + ".class")))
                .accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        List<org.objectweb.asm.tree.MethodNode> bodies = node.methods.stream()
                .filter(candidate -> candidate.name.equals(method)).toList();
        assertTrue(!bodies.isEmpty(), owner + "." + method);
        return bodies.stream().anyMatch(body -> {
            for (AbstractInsnNode instruction : body.instructions) {
                if (instruction instanceof MethodInsnNode call && call.name.equals("allow")
                        && call.owner.equals("com/komainu/moxia/performance/RequestBudget")) {
                    return true;
                }
            }
            return false;
        });
    }
}

package com.komainu.moxia;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.MethodNode;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code -v} y «previsualizar siempre» solo valen para lo que se encola en {@code BatchEditService}, que pregunta a
 * {@code PlanPreviews}. {@code palette place} y {@code retocar encerar} (con los carteles) abrían su propia edición de
 * WorldEdit y escribían en el mundo en el acto, aunque se pidiera verlo antes.
 */
class PreviewedCommandsTest {
    @Test
    void placingAPaletteGoesThroughThePreview() {
        InitReach.Phase place = follow("command/PaletteCommands", "place");
        assertEquals(List.of(), writesOnItsOwn(place));
        assertTrue(place.methods().stream().anyMatch(id -> id.owner().endsWith("/PlanPreviews")
                && id.name().equals("intercept")), "no llega a la vista previa");
    }

    /** La cera del cobre sí esperaba; la de los carteles, que va en sus datos, no. */
    @Test
    void waxingSignsGoesThroughThePreview() {
        assertEquals(List.of(), writesOnItsOwn(follow("command/RetouchCommands", "tweak")));
    }

    private static InitReach.Phase follow(String type, String name) {
        InitReach reach = InitOrderTest.reach();
        String owner = InitReach.OURS + type;
        List<InitReach.MethodId> methods = new ArrayList<>();
        for (MethodNode method : reach.node(owner).methods) {
            if (method.name.equals(name)) {
                methods.add(new InitReach.MethodId(owner, method.name, method.desc));
            }
        }
        assertFalse(methods.isEmpty(), "ya no existe " + type + "." + name);
        return reach.follow(methods, null);
    }

    /** Dónde se abre una edición de WorldEdit que no es la de la cola. */
    private static List<String> writesOnItsOwn(InitReach.Phase phase) {
        return phase.findings((opcode, type, name, descriptor) -> type.equals(InitReach.OURS
                        + "worldedit/WorldEditService") && name.equals("editSession") ? name : null).stream()
                .filter(finding -> !finding.where().startsWith("BatchEditService")).map(Object::toString).toList();
    }
}

package com.komainu.moxia.brush.ez;

import com.komainu.moxia.placement.PlacementService;
import com.komainu.moxia.placement.PlacementSettings;
import com.komainu.moxia.shape.Vec3;
import com.sk89q.worldedit.math.BlockVector3;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Los puntos que marca un pincel (el degradado, el trazo, la colocación que espera su segundo clic) son de la
 * dimensión donde se marcaron: con la herramienta en la mano al otro lado de un portal, el clic derecho pintaba o
 * colocaba allí con las coordenadas de la otra.
 */
class BrushPointsWorldTest {
    private static final UUID ANA = new UUID(0, 1);
    private static final RegistryKey<World> OVERWORLD = world("overworld");
    private static final RegistryKey<World> NETHER = world("the_nether");
    private static final BlockVector3 POINT = BlockVector3.at(100, 64, -20);

    private static RegistryKey<World> world(String name) {
        return RegistryKey.of(RegistryKeys.WORLD, Identifier.ofVanilla(name));
    }

    @AfterEach
    void clear() {
        EzBrushManager.clearAll();
    }

    private static EzBrush.Placing placing(EzBrushType type, PlacementSettings.Kind kind, String input) {
        EzBrush.Placing brush = new EzBrush.Placing(type, PlacementSettings.parse(kind, input, true));
        EzBrushManager.bind(ANA, "tool", brush);
        return brush;
    }

    @Test
    void theStrokeAndTheGradientStayInTheirWorld() {
        placing(EzBrushType.ARRAY, PlacementSettings.Kind.ARRAY, "Sh(S:Cylinder,P:stone)");
        EzBrushManager.session(ANA, "tool", OVERWORLD).strokePoints().add(POINT);
        EzBrushManager.session(ANA, "tool", OVERWORLD).anchor().start = POINT;
        assertEquals(List.of(), EzBrushManager.session(ANA, "tool", NETHER).strokePoints());
        assertNull(EzBrushManager.session(ANA, "tool", NETHER).anchor().start);
        assertEquals(List.of(), EzBrushManager.placement(ANA, "tool", NETHER).orElseThrow().stroke(),
                "tampoco lo enseñan las flechas");
        // Y al volver siguen donde estaban.
        EzBrushManager.session(ANA, "tool", NETHER).strokePoints().add(BlockVector3.ZERO);
        assertEquals(List.of(POINT), EzBrushManager.session(ANA, "tool", OVERWORLD).strokePoints());
        assertEquals(POINT, EzBrushManager.session(ANA, "tool", OVERWORLD).anchor().start);
        assertEquals(List.of(POINT), EzBrushManager.placement(ANA, "tool", OVERWORLD).orElseThrow().stroke());
    }

    @Test
    void thePlacementWaitingForItsDirectionToo() {
        EzBrush.Placing brush = placing(EzBrushType.PLACE, PlacementSettings.Kind.PLACE,
                "Sh(S:Cone,P:stone) ViewDiff");
        brush.mark(new PlacementService.BrushTarget(POINT.add(0, 1, 0), POINT, new Vec3(0, 1, 0), List.of(), null),
                OVERWORLD);
        assertNull(EzBrushManager.placement(ANA, "tool", NETHER).orElseThrow().pending());
        assertNotNull(EzBrushManager.placement(ANA, "tool", OVERWORLD).orElseThrow().pending());
    }
}

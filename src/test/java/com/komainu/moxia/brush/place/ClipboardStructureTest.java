package com.komainu.moxia.brush.place;

import com.komainu.moxia.edit.FakeStates;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.math.BlockVector2;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.math.Vector3;
import com.sk89q.worldedit.regions.CuboidRegion;
import com.sk89q.worldedit.regions.CylinderRegion;
import com.sk89q.worldedit.regions.EllipsoidRegion;
import com.sk89q.worldedit.regions.Polygonal2DRegion;
import com.sk89q.worldedit.regions.Region;
import com.sk89q.worldedit.world.block.BlockState;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * El portapapeles como estructura del pincel. El volumen que da WorldEdit de una esfera, un cilindro o un polígono es
 * la fórmula de su figura y no lo que recorre: con una copia así, el pincel se quedaba sin sitio a media lectura y el
 * clic fallaba sin decir nada.
 */
class ClipboardStructureTest {
    private static final BlockState STATE = FakeStates.fake();

    private static Clipboard clipboard(Region region, BlockVector3 origin) {
        return (Clipboard) Proxy.newProxyInstance(Clipboard.class.getClassLoader(), new Class<?>[]{Clipboard.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "getRegion" -> region;
                    case "getOrigin" -> origin;
                    case "getBlock" -> STATE;
                    case "toString" -> "portapapeles de prueba";
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private static int count(Region region) {
        int[] blocks = {0};
        ClipboardStructure.template(clipboard(region, BlockVector3.ZERO), false).forEach((x, y, z, state) -> {
            assertSame(STATE, state);
            blocks[0]++;
        });
        return blocks[0];
    }

    private static int walked(Region region) {
        int blocks = 0;
        for (BlockVector3 ignored : region) {
            blocks++;
        }
        return blocks;
    }

    @Test
    void anySelectionShapeIsReadWhole() {
        List<Region> regions = List.of(
                new CuboidRegion(BlockVector3.at(0, 0, 0), BlockVector3.at(4, 5, 6)),
                new EllipsoidRegion(BlockVector3.at(0, 64, 0), Vector3.at(1, 1, 1)),
                new EllipsoidRegion(BlockVector3.at(0, 64, 0), Vector3.at(5, 5, 5)),
                new EllipsoidRegion(BlockVector3.at(-20, 64, 9), Vector3.at(2, 9, 3)),
                new CylinderRegion(null, BlockVector3.at(0, 0, 0),
                        com.sk89q.worldedit.math.Vector2.at(2, 2), 60, 70),
                new Polygonal2DRegion(null, List.of(BlockVector2.at(0, 0), BlockVector2.at(9, 0),
                        BlockVector2.at(0, 9)), 60, 64));
        for (Region region : regions) {
            assertEquals(walked(region), count(region), region.getClass().getSimpleName() + " " + region);
        }
    }

    @Test
    void blocksAreRelativeToTheOriginOrTheCentre() {
        Region region = new CuboidRegion(BlockVector3.at(10, 20, 30), BlockVector3.at(12, 22, 32));
        int[] lowest = {Integer.MAX_VALUE};
        ClipboardStructure.template(clipboard(region, BlockVector3.at(10, 20, 30)), false)
                .forEach((x, y, z, state) -> lowest[0] = Math.min(lowest[0], x));
        assertEquals(0, lowest[0]);
        lowest[0] = Integer.MAX_VALUE;
        ClipboardStructure.template(clipboard(region, BlockVector3.at(10, 20, 30)), true)
                .forEach((x, y, z, state) -> lowest[0] = Math.min(lowest[0], x));
        assertEquals(-1, lowest[0]);
    }
}

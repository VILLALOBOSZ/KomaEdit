package com.komainu.moxia.shape;

import com.sk89q.worldedit.math.BlockVector3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArchBridgeTest {
    /** Un cuarto de vuelta de radio {@code bend}. */
    private static SampledPath curve(int bend) {
        List<BlockVector3> points = new ArrayList<>();
        for (int index = 0; index <= 6; index++) {
            double angle = Math.PI * index / 6.0;
            points.add(BlockVector3.at(Math.round(Math.cos(angle) * bend), 64, Math.round(Math.sin(angle) * bend)));
        }
        return SampledPath.createSmooth(points, false);
    }

    /** En una curva cerrada el borde de fuera avanza más que el centro, y entre una sección y la siguiente había huecos. */
    @Test
    void wideCurvedBridgesHaveNoHolesInTheDeck() {
        for (int[] bridge : new int[][]{{9, 20}, {15, 20}, {24, 20}, {30, 24}, {40, 30}}) {
            Set<BlockVector3> blocks = ShapeGenerator.generate(curve(bridge[1]),
                    PathShape.ARCH_BRIDGE.defaults().withRadius(bridge[0]));
            assertEquals(List.of(), holes(blocks), "puente de ancho " + bridge[0] + " en una curva de radio " + bridge[1]);
        }
    }

    @Test
    void aStraightBridgeStaysTheSame() {
        SampledPath path = SampledPath.create(List.of(BlockVector3.at(0, 64, 0), BlockVector3.at(60, 64, 0)), false);
        Set<BlockVector3> blocks = ShapeGenerator.generate(path, PathShape.ARCH_BRIDGE.defaults().withRadius(15));
        assertEquals(STRAIGHT, blocks.stream().mapToLong(block -> block.x() * 73856093L ^ block.y() * 19349663L
                ^ block.z() * 83492791L).sum() + "/" + blocks.size());
    }

    /** Lo que salía antes de rellenar las curvas. */
    private static final String STRAIGHT = "824642574656/6000";

    /** Columnas vacías rodeadas por los cuatro lados: huecos por los que se cae. */
    private static List<String> holes(Set<BlockVector3> blocks) {
        Set<Long> columns = new HashSet<>();
        for (BlockVector3 block : blocks) {
            columns.add(key(block.x(), block.z()));
        }
        List<String> holes = new ArrayList<>();
        for (int x = -90; x <= 90; x++) {
            for (int z = -90; z <= 90; z++) {
                if (!columns.contains(key(x, z)) && columns.contains(key(x + 1, z)) && columns.contains(key(x - 1, z))
                        && columns.contains(key(x, z + 1)) && columns.contains(key(x, z - 1))) {
                    holes.add(x + "," + z);
                }
            }
        }
        assertTrue(columns.size() > 100);
        return holes;
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }
}

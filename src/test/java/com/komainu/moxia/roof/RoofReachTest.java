package com.komainu.moxia.roof;

import com.komainu.moxia.edit.PackedBlockPlan;
import com.komainu.moxia.region.RegionSnapshot;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoofReachTest {
    private static final int BASE = 100;
    private static final int AIR = 0;

    /** Lo que se lee del mundo antes de calcular tiene que cubrir todo el tejado: fuera de ahí no se ve qué hay. */
    @Test
    void whatIsReadCoversTheWholeRoof() {
        List<String> flags = new ArrayList<>();
        for (String type : List.of("gable", "gable -eje x", "gable -eje z", "hip", "mansard", "shed", "gablet", "dome", "cone",
                "spire", "spire -lados 4", "spire -lados 5", "pagoda", "flat -pretil 3", "hip -buhardillas 2")) {
            for (String size : List.of("", " -p 1:3", " -p 3:1", " -h 6", " -h 40")) {
                for (String rest : List.of(" -a 0", " -a 1", " -a 5 -g 3")) {
                    flags.add(type + size + rest);
                }
            }
        }
        int[][] plans = {{1, 1}, {4, 4}, {5, 5}, {9, 7}, {10, 24}, {41, 12}, {60, 60}};
        List<String> outside = new ArrayList<>();
        int checked = 0;
        for (String flag : flags) {
            RoofSettings settings = RoofSettings.parse(flag);
            for (int[] plan : plans) {
                RoofResult result;
                try {
                    result = RoofGenerator.generate(Footprint.rectangle(0, 0, plan[0] - 1, plan[1] - 1, BASE), settings,
                            RoofWorld.AIR);
                } catch (IllegalArgumentException tooHigh) {
                    continue;
                }
                RoofReach reach = RoofReach.of(settings, plan[0], plan[1]);
                int low = Integer.MAX_VALUE;
                int high = Integer.MIN_VALUE;
                for (long key : result.positions()) {
                    low = Math.min(low, PackedBlockPlan.unpackY(key));
                    high = Math.max(high, PackedBlockPlan.unpackY(key));
                }
                checked++;
                if (low < BASE - reach.drop() || high > BASE + reach.rise()) {
                    outside.add(flag + " en " + plan[0] + "×" + plan[1] + ": de " + (low - BASE) + " a " + (high - BASE)
                            + ", leído de " + -reach.drop() + " a " + reach.rise());
                }
            }
        }
        assertTrue(checked > 1_000, "solo " + checked + " tejados");
        assertEquals(List.of(), outside);
    }

    /** Un tejado normal lee poco más de lo que ocupa: 100×100 a 45° son 50 de alto, no 170. */
    @Test
    void anOrdinaryRoofReadsLittleMoreThanItself() {
        assertTrue(RoofReach.of(RoofSettings.parse("hip"), 100, 100).rise() <= 56);
        assertTrue(RoofReach.of(RoofSettings.parse("flat"), 512, 512).rise() <= 8);
    }

    /** La documentación admite plantas de 512×512: no se lee todo su alto, pero sí lo de alrededor de los muros. */
    @Test
    void theBiggestRoofReadsWhatFits() {
        RoofReach reach = RoofReach.of(RoofSettings.parse("hip"), 512, 512);
        long columns = 518L * 518L;
        int[] levels = reach.levels(BASE, BASE, columns, 16_000_000L);
        assertTrue(columns * (levels[1] - levels[0] + 1) <= 16_000_000L, levels[0] + " a " + levels[1]);
        assertEquals(BASE - reach.drop(), levels[0]);
        assertTrue(levels[1] > BASE + 30);
        assertEquals(BASE + reach.rise(), reach.levels(BASE, BASE, 100, 16_000_000L)[1]);
        int[] detected = reach.levels(BASE, BASE - 20, columns, 16_000_000L);
        assertEquals(BASE - 20, detected[0], "con -d se leen también los muros");
        assertTrue(columns * (detected[1] - detected[0] + 1) <= 16_000_000L);
    }

    /** Donde no se ha leído no se sabe qué hay: la pieza solo se pone si al construir es aire (salvo con -r). */
    @Test
    void whatWasNotReadIsOnlyBuiltOnAir() {
        RegionSnapshot photo = RegionSnapshot.builder(0, 60, 0, 4, 4, 4).build();
        SnapshotRoofWorld world = new SnapshotRoofWorld(photo, -64, 319, false);
        assertEquals(AIR, world.stateId(1, 61, 1));
        assertEquals(PackedBlockPlan.ONLY_AIR, world.stateId(1, 40, 1), "por debajo de lo leído");
        assertEquals(PackedBlockPlan.ONLY_AIR, world.stateId(9, 61, 1), "a un lado");
        assertEquals(PackedBlockPlan.NO_EXPECTED_STATE, world.stateId(1, 320, 1), "fuera del mundo no hay nada que mirar");
        assertEquals(PackedBlockPlan.NO_EXPECTED_STATE, new SnapshotRoofWorld(photo, -64, 319, true).stateId(1, 40, 1));
        Footprint tower = Footprint.rectangle(0, 0, 3, 3, 64);
        RoofSettings steep = RoofSettings.parse("cone -h 40 -a 2");
        PackedBlockPlan plan = RoofGenerator.generate(tower, steep, world).plan(world);
        for (int index = 0; index < plan.size(); index++) {
            int expected = plan.expectedStateId(index);
            assertTrue(expected == AIR || expected == PackedBlockPlan.ONLY_AIR, "se pondría sobre lo que hubiera");
        }
    }
}

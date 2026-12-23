package com.komainu.moxia.roof;

import com.komainu.moxia.edit.PackedBlockPlan;
import com.komainu.moxia.region.RegionSnapshot;

/**
 * La foto del mundo vista como lo que necesita el tejado. Fuera de lo leído se supone aire, y se comprueba al construir:
 * la pieza solo se pone si lo es. Con {@code -r} se pisa lo que haya.
 *
 * @param bottomY primera capa del mundo
 * @param topY    última capa del mundo
 */
public record SnapshotRoofWorld(RegionSnapshot snapshot, int bottomY, int topY, boolean replace) implements RoofWorld {
    @Override
    public boolean air(int x, int y, int z) {
        return !snapshot.contains(x, y, z) || snapshot.isAir(x, y, z);
    }

    @Override
    public boolean solid(int x, int y, int z) {
        return snapshot.contains(x, y, z) && snapshot.isSolid(x, y, z);
    }

    @Override
    public String blockId(int x, int y, int z) {
        return snapshot.contains(x, y, z) && !snapshot.isAir(x, y, z) ? snapshot.blockId(x, y, z) : null;
    }

    @Override
    public int stateId(int x, int y, int z) {
        if (snapshot.contains(x, y, z)) {
            return snapshot.rawId(x, y, z);
        }
        return replace || y < bottomY || y > topY ? PackedBlockPlan.NO_EXPECTED_STATE : PackedBlockPlan.ONLY_AIR;
    }
}

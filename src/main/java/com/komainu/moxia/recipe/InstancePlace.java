package com.komainu.moxia.recipe;

import com.komainu.moxia.edit.PackedBlockPlan;

/**
 * ¿Está el jugador en la dimensión donde se construyó la instancia? Sus posiciones solo valen ahí: retirarla o
 * actualizarla desde otra borraba lo que coincidiera en ese mundo y olvidaba la construcción de verdad.
 */
final class InstancePlace {
    /** Posiciones que se miran como mucho de una instancia que no dice su dimensión. */
    static final int SAMPLE = 2_048;
    static final int NOT_LOADED = -1;

    enum Verdict {
        HERE,
        ELSEWHERE,
        /** No dice su dimensión (es de una versión anterior) y aquí casi no están sus bloques. */
        UNSURE
    }

    /** Lo que hay en el mundo del jugador. */
    interface Blocks {
        /** El estado, o {@link #NOT_LOADED} si su chunk no está cargado. */
        int stateAt(int x, int y, int z);

        boolean isAir(int state);
    }

    private InstancePlace() {
    }

    static Verdict verdict(ProceduralInstance instance, String dimension, Blocks world) {
        if (instance.dimension() != null) {
            return instance.dimension().equals(dimension) ? Verdict.HERE : Verdict.ELSEWHERE;
        }
        long[] positions = instance.positions();
        int[] states = instance.stateIds();
        if (positions.length == 0) {
            return Verdict.HERE;
        }
        int step = Math.max(1, Math.ceilDiv(positions.length, SAMPLE));
        int seen = 0;
        int kept = 0;
        for (int index = 0; index < positions.length; index += step) {
            long packed = positions[index];
            int state = world.stateAt(PackedBlockPlan.unpackX(packed), PackedBlockPlan.unpackY(packed),
                    PackedBlockPlan.unpackZ(packed));
            if (state == NOT_LOADED) {
                continue;
            }
            seen++;
            // El primer formato no guardaba los estados: basta con que haya algo.
            if (states[index] < 0 ? !world.isAir(state) : state == states[index]) {
                kept++;
            }
        }
        return seen > 0 && kept * 2 >= seen ? Verdict.HERE : Verdict.UNSURE;
    }
}

package com.komainu.moxia.sculpt.model;

import com.komainu.moxia.vdm.VdmMap;

/**
 * Un VDM colocado en el mundo: un clic del pincel.
 *
 * @param centerX    el bloque pulsado
 * @param radius     medio lado del VDM en bloques
 * @param strength   cuánto se exagera el desplazamiento (1 = tal cual)
 * @param blend      cuánto se funde con el terreno, de 0 (corte seco) a 1
 * @param invert     hacia dentro en vez de hacia fuera
 * @param mirrored   da la vuelta a la imagen de izquierda a derecha
 * @param detail     fuerza del ruido fino: el desplazamiento se multiplica por {@code 1 ± detail·ruido}
 * @param detailSeed semilla de ese ruido
 */
public record VdmStroke(VdmMap map, int centerX, int centerY, int centerZ, VdmFrame frame, double radius,
                        double strength, double blend, boolean invert, boolean mirrored, double detail,
                        long detailSeed) {
    /** La franja en la que se funde la forma grande, como mucho, en radios. */
    static final double WIDEST_BLEND = 0.6;

    public VdmStroke {
        if (!(radius > 0.0) || !(strength > 0.0)) {
            throw new IllegalArgumentException("El radio y la fuerza del VDM deben ser positivos");
        }
        if (!(blend >= 0.0 && blend <= 1.0)) {
            throw new IllegalArgumentException("Fundir va de 0 a 100 %");
        }
    }

    public VdmStroke inverted() {
        return new VdmStroke(map, centerX, centerY, centerZ, frame, radius, strength, blend, !invert, mirrored,
                detail, detailSeed);
    }

    public VdmStroke withStrength(double value) {
        return new VdmStroke(map, centerX, centerY, centerZ, frame, radius, value, blend, invert, mirrored, detail,
                detailSeed);
    }

    /** Bloques alrededor del contenido que el fundido puede llegar a tocar. */
    int margin() {
        return (int) Math.ceil(blend * WIDEST_BLEND * radius) + 2;
    }

    /** Cuánto puede subir o bajar el terreno dentro del VDM sin dejar de seguirlo: una cuesta de 45° en su radio. */
    int relief() {
        return Math.clamp((int) Math.ceil(radius), 4, 24);
    }

    /** Lo que hay que leer del mundo (y donde cae todo lo que cambia): {@code {x, y, z, x, y, z}}, esquinas incluidas. */
    public int[] box() {
        double side = mirrored ? -1.0 : 1.0;
        double[] bounds = map.bounds(frame.rightA() * side, frame.rightB() * side, frame.upA(), frame.upB(), radius,
                strength * (1.0 + detail));
        int margin = margin();
        int minA = (int) Math.floor(bounds[0]) - margin;
        int maxA = (int) Math.ceil(bounds[1]) + margin;
        int minB = (int) Math.floor(bounds[2]) - margin;
        int maxB = (int) Math.ceil(bounds[3]) + margin;
        int minK = (int) Math.floor(invert ? -bounds[5] : bounds[4]) - relief() - 2;
        int maxK = (int) Math.ceil(invert ? -bounds[4] : bounds[5]) + relief() + 2;
        int[] first = {frame.x(minA, minB, minK), frame.y(minA, minB, minK), frame.z(minA, minB, minK)};
        int[] last = {frame.x(maxA, maxB, maxK), frame.y(maxA, maxB, maxK), frame.z(maxA, maxB, maxK)};
        int[] center = {centerX, centerY, centerZ};
        int[] box = new int[6];
        for (int axis = 0; axis < 3; axis++) {
            box[axis] = center[axis] + Math.min(first[axis], last[axis]);
            box[axis + 3] = center[axis] + Math.max(first[axis], last[axis]);
        }
        return box;
    }
}

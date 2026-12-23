package com.komainu.moxia.sculpt.model;

import java.util.Arrays;

/**
 * El terreno sobre el que se apoya un VDM, visto de frente a la cara pulsada: por cada columna, a qué altura está su
 * superficie. Se recorre desde el bloque pulsado de columna en columna, con saltos de {@value #MAX_STEP} bloques como
 * mucho: así sigue la cuesta y no se sube a los árboles ni a los muros, ni baja por un precipicio.
 *
 * <p>Las columnas a las que no se llega toman la altura de las de al lado. Ahí el VDM sigue su curso: dentro de un
 * muro no se ve y sobre el vacío vuela.</p>
 */
final class VdmGround {
    static final int MAX_STEP = 3;
    /** Lo que se busca la superficie en la columna pulsada (puede haberse pulsado una hierba o el agua). */
    private static final int FIRST_STEP = 12;
    private static final int UNKNOWN = Integer.MIN_VALUE;

    final int minA;
    final int minB;
    final int sizeA;
    final int sizeB;
    /** Primer bloque libre de cada columna, contado hacia fuera desde el pulsado (que es el 0). */
    final int[] level;

    private VdmGround(int minA, int minB, int sizeA, int sizeB, int[] level) {
        this.minA = minA;
        this.minB = minB;
        this.sizeA = sizeA;
        this.sizeB = sizeB;
        this.level = level;
    }

    static VdmGround follow(ModelGrid grid, VdmStroke stroke) {
        VdmFrame frame = stroke.frame();
        int lowX = grid.minimumX - stroke.centerX();
        int lowY = grid.minimumY - stroke.centerY();
        int lowZ = grid.minimumZ - stroke.centerZ();
        int minA = frame.a(lowX, lowY, lowZ);
        int minB = frame.b(lowX, lowY, lowZ);
        int sizeA = frame.a(grid.sizeX, grid.sizeY, grid.sizeZ);
        int sizeB = frame.b(grid.sizeX, grid.sizeY, grid.sizeZ);
        int[] level = new int[sizeA * sizeB];
        Arrays.fill(level, UNKNOWN);
        int[] queue = new int[level.length];
        int read = 0;
        int written = 0;
        int startA = Math.clamp(-minA, 0, sizeA - 1);
        int startB = Math.clamp(-minB, 0, sizeB - 1);
        int start = startB * sizeA + startA;
        int first = surface(grid, stroke, startA + minA, startB + minB, 1, FIRST_STEP);
        level[start] = first == UNKNOWN ? 1 : first;
        queue[written++] = start;
        while (read < written) {
            int column = queue[read++];
            int a = column % sizeA;
            int b = column / sizeA;
            for (int side = 0; side < 4; side++) {
                int na = a + (side == 0 ? 1 : side == 1 ? -1 : 0);
                int nb = b + (side == 2 ? 1 : side == 3 ? -1 : 0);
                if (na < 0 || nb < 0 || na >= sizeA || nb >= sizeB || level[nb * sizeA + na] != UNKNOWN) {
                    continue;
                }
                int found = surface(grid, stroke, na + minA, nb + minB, level[column], MAX_STEP);
                if (found != UNKNOWN && Math.abs(found - level[start]) <= stroke.relief()) {
                    level[nb * sizeA + na] = found;
                    queue[written++] = nb * sizeA + na;
                }
            }
        }
        spread(level, sizeA, sizeB);
        return new VdmGround(minA, minB, sizeA, sizeB, level);
    }

    /** Altura de la columna más cercana a las de fuera de lo leído. */
    int level(int a, int b) {
        return level[Math.clamp(b - minB, 0, sizeB - 1) * sizeA + Math.clamp(a - minA, 0, sizeA - 1)];
    }

    /** Primer bloque libre de la columna a no más de {@code reach} del de al lado, o {@link #UNKNOWN}. */
    private static int surface(ModelGrid grid, VdmStroke stroke, int a, int b, int near, int reach) {
        if (solid(grid, stroke, a, b, near - 1) > 0) {
            for (int k = near; k <= near + reach; k++) {
                int solid = solid(grid, stroke, a, b, k);
                if (solid < 0) {
                    return UNKNOWN;
                }
                if (solid == 0) {
                    return k;
                }
            }
            return UNKNOWN;
        }
        for (int k = near - 2; k >= near - 1 - reach; k--) {
            int solid = solid(grid, stroke, a, b, k);
            if (solid < 0) {
                return UNKNOWN;
            }
            if (solid > 0) {
                return k + 1;
            }
        }
        return UNKNOWN;
    }

    /** 1 con masa, 0 libre y −1 fuera de lo leído. */
    private static int solid(ModelGrid grid, VdmStroke stroke, int a, int b, int k) {
        VdmFrame frame = stroke.frame();
        int x = stroke.centerX() + frame.x(a, b, k);
        int y = stroke.centerY() + frame.y(a, b, k);
        int z = stroke.centerZ() + frame.z(a, b, k);
        return !grid.contains(x, y, z) ? -1 : grid.solid(x, y, z) ? 1 : 0;
    }

    /** Las columnas sin altura toman la media de las vecinas que ya la tienen, de fuera adentro. */
    private static void spread(int[] level, int sizeA, int sizeB) {
        int[] ring = new int[level.length];
        double[] height = new double[level.length];
        boolean[] known = new boolean[level.length];
        boolean[] queued = new boolean[level.length];
        int count = 0;
        for (int column = 0; column < level.length; column++) {
            known[column] = level[column] != UNKNOWN;
            height[column] = level[column];
        }
        for (int column = 0; column < level.length; column++) {
            if (!known[column] && neighbors(known, height, sizeA, sizeB, column) != null) {
                queued[column] = true;
                ring[count++] = column;
            }
        }
        while (count > 0) {
            double[] values = new double[count];
            for (int index = 0; index < count; index++) {
                double[] sum = neighbors(known, height, sizeA, sizeB, ring[index]);
                values[index] = sum[0] / sum[1];
            }
            for (int index = 0; index < count; index++) {
                known[ring[index]] = true;
                height[ring[index]] = values[index];
            }
            int[] next = new int[level.length];
            int found = 0;
            for (int index = 0; index < count; index++) {
                int a = ring[index] % sizeA;
                int b = ring[index] / sizeA;
                for (int nb = Math.max(0, b - 1); nb <= Math.min(sizeB - 1, b + 1); nb++) {
                    for (int na = Math.max(0, a - 1); na <= Math.min(sizeA - 1, a + 1); na++) {
                        int column = nb * sizeA + na;
                        if (!known[column] && !queued[column]) {
                            queued[column] = true;
                            next[found++] = column;
                        }
                    }
                }
            }
            ring = next;
            count = found;
        }
        for (int column = 0; column < level.length; column++) {
            level[column] = (int) Math.round(height[column]);
        }
    }

    /** Suma y número de las ocho vecinas conocidas, o {@code null} si no hay ninguna. */
    private static double[] neighbors(boolean[] known, double[] height, int sizeA, int sizeB, int column) {
        int a = column % sizeA;
        int b = column / sizeA;
        double sum = 0.0;
        int count = 0;
        for (int nb = Math.max(0, b - 1); nb <= Math.min(sizeB - 1, b + 1); nb++) {
            for (int na = Math.max(0, a - 1); na <= Math.min(sizeA - 1, a + 1); na++) {
                if (known[nb * sizeA + na]) {
                    sum += height[nb * sizeA + na];
                    count++;
                }
            }
        }
        return count == 0 ? null : new double[]{sum, count};
    }
}

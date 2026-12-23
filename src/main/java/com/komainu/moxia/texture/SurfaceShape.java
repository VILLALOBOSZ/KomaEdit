package com.komainu.moxia.texture;

/**
 * La forma de una superficie de bloques alrededor de cada uno: hacia dónde mira (la normal) y cuánto se curva (la
 * curvatura media). La usan {@code texture normal}, {@code texture curvature -media} y el pincel de pintura.
 *
 * <p>La ocupación (1 dentro, 0 fuera) se desenfoca con una gaussiana, y lo que queda es un campo suave cuya normal es
 * {@code n = -∇φ/|∇φ|} y cuya curvatura media es {@code H = ½·div n}. Así una ladera lisa sale llana con cualquier
 * inclinación, aunque esté hecha de escalones, y una bola de radio {@code R} mide {@code 1/R}. Se mide en el centro de
 * cada cara al aire y no en el del bloque: las dos caras de un muro de un bloque de grueso son llanas.</p>
 *
 * <p>Java puro: sirve en el worker y en las pruebas.</p>
 */
public final class SurfaceShape {
    public static final int MAX_RADIUS = 16;
    /** Las seis caras de un bloque, empezando por la de arriba. No se cambia. */
    public static final int[][] FACES = {{0, 1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}};
    /** Con menos pendiente en el campo no se sabe hacia dónde mira la cara. */
    private static final double FLAT_FIELD = 1.0E-7;

    /** Si hay material en esa posición; se pregunta hasta {@link #margin} bloques fuera de la caja. */
    @FunctionalInterface
    public interface Solid {
        boolean at(int x, int y, int z);
    }

    /** La medida de un bloque. */
    @FunctionalInterface
    interface Measure {
        double at(SurfaceShape shape, int x, int y, int z);
    }

    private final Solid solid;
    private final int radius;
    private final float[] field;
    private final int originX;
    private final int originY;
    private final int originZ;
    private final int strideZ;
    private final int strideY;

    private SurfaceShape(Solid solid, int radius, float[] field, int originX, int originY, int originZ, int sizeX,
                         int sizeZ) {
        this.solid = solid;
        this.radius = radius;
        this.field = field;
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.strideZ = sizeX;
        this.strideY = sizeX * sizeZ;
    }

    private static double sigma(int radius) {
        return (radius + 1) / 2.0;
    }

    private static int reach(int radius) {
        return (int) Math.ceil(sigma(radius) * 2.5);
    }

    /** Cuántos bloques alrededor de los medidos hay que conocer. */
    public static int margin(int radius) {
        // Dos más: la cara al aire es del bloque de al lado y las derivadas miran otro más allá.
        return reach(clamp(radius)) + 2;
    }

    private static int clamp(int radius) {
        return Math.clamp(radius, 1, MAX_RADIUS);
    }

    /**
     * Prepara la medida de los bloques de una caja (las dos esquinas incluidas).
     *
     * @param radius         cuántos bloques alrededor cuentan: con más, se ven formas más grandes y menos detalle
     * @param checkCancelled se llama de vez en cuando; lanza para cortar
     */
    public static SurfaceShape of(int minimumX, int minimumY, int minimumZ, int maximumX, int maximumY, int maximumZ,
                                  int radius, Solid solid, Runnable checkCancelled) {
        int used = clamp(radius);
        int margin = margin(used);
        int originX = minimumX - margin;
        int originY = minimumY - margin;
        int originZ = minimumZ - margin;
        int sizeX = maximumX - minimumX + 1 + 2 * margin;
        int sizeY = maximumY - minimumY + 1 + 2 * margin;
        int sizeZ = maximumZ - minimumZ + 1 + 2 * margin;
        int volume = Math.multiplyExact(Math.multiplyExact(sizeX, sizeY), sizeZ);
        float[] source = new float[volume];
        for (int y = 0, index = 0; y < sizeY; y++) {
            checkCancelled.run();
            for (int z = 0; z < sizeZ; z++) {
                for (int x = 0; x < sizeX; x++, index++) {
                    source[index] = solid.at(originX + x, originY + y, originZ + z) ? 1.0F : 0.0F;
                }
            }
        }
        float[] field = blur(source, sizeX, sizeY, sizeZ, used, checkCancelled);
        return new SurfaceShape(solid, used, field, originX, originY, originZ, sizeX, sizeZ);
    }

    /** Si el bloque está en la caja pedida; fuera de ella no se puede medir. */
    public boolean measures(int x, int y, int z) {
        int margin = margin(radius);
        int localX = x - originX - margin;
        int localY = y - originY - margin;
        int localZ = z - originZ - margin;
        return localX >= 0 && localY >= 0 && localZ >= 0 && localX < strideZ - 2 * margin
                && localZ < strideY / strideZ - 2 * margin && localY < field.length / strideY - 2 * margin;
    }

    /** Mide cada bloque de superficie de una textura; los demás se quedan como están ({@code NaN}). */
    static double[] evaluate(TextureContext context, int radius, Measure measure) {
        double[] values = context.empty();
        int[] low = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        int[] high = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (int index = 0; index < context.size(); index++) {
            if (context.surface(index)) {
                int[] block = {context.x(index), context.y(index), context.z(index)};
                for (int axis = 0; axis < 3; axis++) {
                    low[axis] = Math.min(low[axis], block[axis]);
                    high[axis] = Math.max(high[axis], block[axis]);
                }
            }
        }
        if (context.surfaceCount() == 0) {
            return values;
        }
        SurfaceShape shape = of(low[0], low[1], low[2], high[0], high[1], high[2], radius, context::solid,
                context::checkCancelledNow);
        for (int index = 0; index < values.length; index++) {
            context.checkCancelled();
            if (context.surface(index)) {
                values[index] = measure.at(shape, context.x(index), context.y(index), context.z(index));
            }
        }
        return values;
    }

    /**
     * La gaussiana, un eje detrás de otro. Cada pasada deja sin calcular el borde al que no le llegan vecinos: con el
     * margen, lo que se mide nunca lo toca.
     */
    private static float[] blur(float[] source, int sizeX, int sizeY, int sizeZ, int radius, Runnable checkCancelled) {
        int reach = reach(radius);
        float[] weights = weights(radius, reach);
        int strideY = sizeX * sizeZ;
        float[] other = new float[source.length];
        for (int y = 0; y < sizeY; y++) {
            checkCancelled.run();
            for (int z = 0; z < sizeZ; z++) {
                int row = y * strideY + z * sizeX;
                for (int x = reach; x < sizeX - reach; x++) {
                    float total = 0.0F;
                    for (int step = -reach; step <= reach; step++) {
                        total += source[row + x + step] * weights[step + reach];
                    }
                    other[row + x] = total;
                }
            }
        }
        java.util.Arrays.fill(source, 0.0F);
        for (int y = 0; y < sizeY; y++) {
            checkCancelled.run();
            for (int z = reach; z < sizeZ - reach; z++) {
                addRows(other, source, y * strideY + z * sizeX, sizeX, sizeX, weights, reach);
            }
        }
        java.util.Arrays.fill(other, 0.0F);
        for (int y = reach; y < sizeY - reach; y++) {
            checkCancelled.run();
            for (int z = reach; z < sizeZ - reach; z++) {
                addRows(source, other, y * strideY + z * sizeX, sizeX, strideY, weights, reach);
            }
        }
        return other;
    }

    /** Suma en la fila que empieza en {@code row} las que tiene a los lados, a saltos de {@code stride}. */
    private static void addRows(float[] from, float[] to, int row, int length, int stride, float[] weights,
                                int reach) {
        for (int step = -reach; step <= reach; step++) {
            float weight = weights[step + reach];
            int side = row + step * stride;
            for (int x = 0; x < length; x++) {
                to[row + x] += from[side + x] * weight;
            }
        }
    }

    private static float[] weights(int radius, int reach) {
        double sigma = sigma(radius);
        double[] exact = new double[reach * 2 + 1];
        double total = 0.0;
        for (int step = -reach; step <= reach; step++) {
            exact[step + reach] = Math.exp(-step * step / (2.0 * sigma * sigma));
            total += exact[step + reach];
        }
        float[] weights = new float[exact.length];
        for (int index = 0; index < weights.length; index++) {
            weights[index] = (float) (exact[index] / total);
        }
        return weights;
    }

    /**
     * Curvatura media del bloque, en 1/bloques: positiva si sobresale, negativa si se hunde y 0 si es llano. Es la
     * media de sus caras al aire; {@code NaN} si no tiene ninguna.
     */
    public double curvature(int x, int y, int z) {
        double total = 0.0;
        int count = 0;
        double[] slope = new double[3];
        for (int[] face : FACES) {
            if (solid.at(x + face[0], y + face[1], z + face[2])) {
                continue;
            }
            int inside = index(x, y, z);
            int outside = index(x + face[0], y + face[1], z + face[2]);
            double length = slope(inside, outside, slope);
            if (length > FLAT_FIELD) {
                total += curvature(inside, outside, slope, length);
            }
            count++;
        }
        return count == 0 ? Double.NaN : total / count;
    }

    /**
     * La curvatura como posición en la paleta: 0,5 lo llano, hacia 1 lo que sobresale y hacia 0 lo que se hunde. Una
     * bola del doble del radio de la medida ya llega al final.
     */
    public double curvatureTone(int x, int y, int z) {
        return Math.clamp(0.5 + curvature(x, y, z) * radius, 0.0, 1.0);
    }

    /**
     * El ángulo entre la normal del bloque y una dirección como posición en la paleta: 0 a {@code low} grados o menos y
     * 1 a {@code high} o más. Un bloque con caras a varios lados cuenta por la que más mira hacia la dirección;
     * {@code NaN} si no tiene ninguna al aire.
     *
     * @param direction vector unitario
     */
    public double facingTone(int x, int y, int z, double[] direction, double low, double high) {
        double best = Double.NaN;
        double[] slope = new double[3];
        for (int[] face : FACES) {
            if (solid.at(x + face[0], y + face[1], z + face[2])) {
                continue;
            }
            double length = slope(index(x, y, z), index(x + face[0], y + face[1], z + face[2]), slope);
            double along = length > FLAT_FIELD ? -Vectors.dot(slope, direction) / length
                    : face[0] * direction[0] + face[1] * direction[1] + face[2] * direction[2];
            best = Double.isNaN(best) ? along : Math.max(best, along);
        }
        if (Double.isNaN(best)) {
            return best;
        }
        double degrees = Math.toDegrees(Math.acos(Math.clamp(best, -1.0, 1.0)));
        if (high - low < 1.0E-9) {
            return degrees <= low ? 0.0 : 1.0;
        }
        return Math.clamp((degrees - low) / (high - low), 0.0, 1.0);
    }

    private int index(int x, int y, int z) {
        return (y - originY) * strideY + (z - originZ) * strideZ + (x - originX);
    }

    /** El gradiente del campo en el centro de la cara (media de sus dos lados) y su largo. */
    private double slope(int inside, int outside, double[] slope) {
        slope[0] = (first(inside, 1) + first(outside, 1)) / 2.0;
        slope[1] = (first(inside, strideY) + first(outside, strideY)) / 2.0;
        slope[2] = (first(inside, strideZ) + first(outside, strideZ)) / 2.0;
        return Math.sqrt(Vectors.dot(slope, slope));
    }

    private double curvature(int inside, int outside, double[] slope, double length) {
        double xx = (second(inside, 1) + second(outside, 1)) / 2.0;
        double yy = (second(inside, strideY) + second(outside, strideY)) / 2.0;
        double zz = (second(inside, strideZ) + second(outside, strideZ)) / 2.0;
        double xy = (mixed(inside, 1, strideY) + mixed(outside, 1, strideY)) / 2.0;
        double xz = (mixed(inside, 1, strideZ) + mixed(outside, 1, strideZ)) / 2.0;
        double yz = (mixed(inside, strideY, strideZ) + mixed(outside, strideY, strideZ)) / 2.0;
        double x = slope[0];
        double y = slope[1];
        double z = slope[2];
        double along = x * x * xx + y * y * yy + z * z * zz + 2.0 * (x * y * xy + x * z * xz + y * z * yz);
        return -(length * length * (xx + yy + zz) - along) / (2.0 * length * length * length);
    }

    private double first(int index, int stride) {
        return (field[index + stride] - field[index - stride]) / 2.0;
    }

    private double second(int index, int stride) {
        return field[index + stride] - 2.0 * field[index] + field[index - stride];
    }

    private double mixed(int index, int first, int second) {
        return (field[index + first + second] - field[index + first - second] - field[index - first + second]
                + field[index - first - second]) / 4.0;
    }
}

package com.komainu.moxia.vdm;

import java.util.ArrayList;
import java.util.List;

/**
 * Un VDM (mapa de desplazamiento vectorial) listo para estampar: un trozo de plano en el que cada punto se mueve hacia
 * la derecha, hacia arriba y hacia fuera. Un mapa de alturas solo puede subir; este también empuja de lado, así que
 * dibuja salientes, arcos y cuevas.
 *
 * <p>Las unidades son radios del pincel: el plano va de −1 a 1 y un punto con {@code (0, 0, 1)} sale un radio entero.
 * Es como los exporta Blender. En la imagen, R es derecha, G arriba y B fuera, y la primera fila es la de arriba.</p>
 */
public final class VdmMap {
    /** Lado mayor que se guarda: de sobra para los 64 bloques de ancho del pincel más grande. */
    public static final int MAX_SIDE = 256;
    /** Un punto que se mueve más que esto no está en radios (ZBrush exporta en sus unidades): se encoge todo. */
    public static final double MAX_REACH = 3.0;
    private static final int MIN_SIDE = 4;

    private final String name;
    private final double halfWidth;
    private final double halfHeight;
    private final boolean rescaled;
    /** De más fino a más grueso, cada uno la mitad: así un pincel pequeño lee la media y no puntos sueltos. */
    private final List<Level> levels;

    /** Los tres números de cada punto, seguidos. */
    private record Level(int width, int height, float[] values) {
    }

    private VdmMap(String name, double halfWidth, double halfHeight, boolean rescaled, List<Level> levels) {
        this.name = name;
        this.halfWidth = halfWidth;
        this.halfHeight = halfHeight;
        this.rescaled = rescaled;
        this.levels = levels;
    }

    public static VdmMap of(String name, ExrImage image) {
        return of(name, image.width(), image.height(), image.red(), image.green(), image.blue());
    }

    /** @throws IllegalArgumentException si es demasiado pequeña o no mueve nada */
    public static VdmMap of(String name, int width, int height, float[] x, float[] y, float[] z) {
        if (Math.min(width, height) < MIN_SIDE) {
            throw new IllegalArgumentException("El VDM " + name + " mide " + width + " × " + height
                    + "; hacen falta al menos " + MIN_SIDE + " × " + MIN_SIDE);
        }
        float[] values = new float[width * height * 3];
        double longest = 0.0;
        for (int index = 0; index < width * height; index++) {
            values[index * 3] = x[index];
            values[index * 3 + 1] = y[index];
            values[index * 3 + 2] = z[index];
            longest = Math.max(longest, Math.sqrt((double) x[index] * x[index] + (double) y[index] * y[index]
                    + (double) z[index] * z[index]));
        }
        if (longest < 1.0E-4) {
            throw new IllegalArgumentException("El VDM " + name + " no mueve ningún punto (¿es un EXR normal?)");
        }
        boolean rescaled = longest > MAX_REACH;
        if (rescaled) {
            for (int index = 0; index < values.length; index++) {
                values[index] = (float) (values[index] / longest);
            }
        }
        List<Level> levels = new ArrayList<>();
        Level level = new Level(width, height, values);
        levels.add(level);
        while (Math.min(level.width, level.height) >= 16) {
            level = half(level);
            levels.add(level);
        }
        double side = Math.max(width, height);
        return new VdmMap(name, width / side, height / side, rescaled, List.copyOf(levels));
    }

    private static Level half(Level from) {
        int width = (from.width + 1) / 2;
        int height = (from.height + 1) / 2;
        float[] values = new float[width * height * 3];
        for (int row = 0; row < height; row++) {
            int up = row * 2;
            int down = Math.min(from.height - 1, up + 1);
            for (int column = 0; column < width; column++) {
                int left = column * 2;
                int right = Math.min(from.width - 1, left + 1);
                for (int component = 0; component < 3; component++) {
                    values[(row * width + column) * 3 + component] = (from.values[(up * from.width + left) * 3
                            + component] + from.values[(up * from.width + right) * 3 + component]
                            + from.values[(down * from.width + left) * 3 + component]
                            + from.values[(down * from.width + right) * 3 + component]) * 0.25F;
                }
            }
        }
        return new Level(width, height, values);
    }

    public String name() {
        return name;
    }

    /** Medio ancho del plano en radios (1 si es cuadrado o apaisado). */
    public double halfWidth() {
        return halfWidth;
    }

    public double halfHeight() {
        return halfHeight;
    }

    /** Si venía en otras unidades y se encogió para que su punto más lejano salga un radio. */
    public boolean rescaled() {
        return rescaled;
    }

    /**
     * Hacia dónde se mueve un punto del plano; fuera de la imagen, nada (aunque la imagen no llegue a cero).
     *
     * @param u    de −1 (izquierda) a 1 (derecha), en radios
     * @param v    de −1 (abajo) a 1 (arriba), en radios
     * @param step separación entre los puntos que se van a leer, en radios: decide cuánto se promedia
     * @param out  derecha, arriba y fuera
     */
    public void sample(double u, double v, double step, double[] out) {
        out[0] = 0.0;
        out[1] = 0.0;
        out[2] = 0.0;
        if (!(Math.abs(u) <= halfWidth && Math.abs(v) <= halfHeight)) {
            return;
        }
        Level finest = levels.getFirst();
        double texel = 2.0 * halfWidth / finest.width;
        int depth = step <= texel ? 0
                : Math.min(levels.size() - 1, (int) Math.round(Math.log(step / texel) / Math.log(2.0)));
        Level level = levels.get(depth);
        double x = (u / halfWidth + 1.0) * 0.5 * level.width - 0.5;
        double y = (1.0 - v / halfHeight) * 0.5 * level.height - 0.5;
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        double fx = x - x0;
        double fy = y - y0;
        add(level, x0, y0, (1.0 - fx) * (1.0 - fy), out);
        add(level, x0 + 1, y0, fx * (1.0 - fy), out);
        add(level, x0, y0 + 1, (1.0 - fx) * fy, out);
        add(level, x0 + 1, y0 + 1, fx * fy, out);
    }

    private static void add(Level level, int x, int y, double weight, double[] out) {
        int index = (Math.clamp(y, 0, level.height - 1) * level.width + Math.clamp(x, 0, level.width - 1)) * 3;
        out[0] += level.values[index] * weight;
        out[1] += level.values[index + 1] * weight;
        out[2] += level.values[index + 2] * weight;
    }

    /**
     * La caja que ocupa ya estampado, en bloques desde el centro: {@code {mín a, máx a, mín b, máx b, mín fuera,
     * máx fuera}}. Cuenta de dónde sale y adónde llega cada punto que se mueve, así que sirve para saber qué leer del
     * mundo.
     *
     * @param rightA   cuánto de «derecha» va por el eje a (y {@code rightB} por el b); lo mismo «arriba»
     * @param radius   radio en bloques
     * @param strength cuánto se exagera el desplazamiento (1 = tal cual)
     */
    public double[] bounds(double rightA, double rightB, double upA, double upB, double radius, double strength) {
        double[] bounds = new double[6];
        Level level = levels.getFirst();
        int step = Math.max(1, Math.max(level.width, level.height) / 96);
        for (int row = 0; row < level.height; row += step) {
            double v = (1.0 - (row + 0.5) / level.height * 2.0) * halfHeight;
            for (int column = 0; column < level.width; column += step) {
                double u = ((column + 0.5) / level.width * 2.0 - 1.0) * halfWidth;
                int index = (row * level.width + column) * 3;
                double x = level.values[index];
                double y = level.values[index + 1];
                double z = level.values[index + 2];
                if (x == 0.0 && y == 0.0 && z == 0.0) {
                    continue;
                }
                include(bounds, (u * rightA + v * upA) * radius, (u * rightB + v * upB) * radius, 0.0);
                double right = u + x * strength;
                double up = v + y * strength;
                include(bounds, (right * rightA + up * upA) * radius, (right * rightB + up * upB) * radius,
                        z * strength * radius);
            }
        }
        return bounds;
    }

    private static void include(double[] bounds, double a, double b, double out) {
        bounds[0] = Math.min(bounds[0], a);
        bounds[1] = Math.max(bounds[1], a);
        bounds[2] = Math.min(bounds[2], b);
        bounds[3] = Math.max(bounds[3], b);
        bounds[4] = Math.min(bounds[4], out);
        bounds[5] = Math.max(bounds[5], out);
    }

    static double smoothstep(double value) {
        double t = Math.clamp(value, 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }
}

package com.komainu.moxia.vdm;

import com.komainu.moxia.terrain.stamp.StampNoise;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Los VDM de serie: ocho formas de terreno con voladizo, calculadas con fórmulas (no hay archivos). Las formas de una
 * pieza (peñasco, seta, colmillo, arco, estratos y cueva) son un disco del plano estirado a lo largo de un eje, como
 * un dedo de guante; la cornisa y la ola son un perfil repetido a lo ancho.
 */
public final class VdmLibrary {
    private static final int SIDE = VdmMap.MAX_SIDE;
    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();
    private static final Map<String, VdmMap> READY = new ConcurrentHashMap<>();

    static {
        entry("penasco", "Peñasco con la base más estrecha que la panza", (u, v, out) -> body(u, v, 0.0, 0.0, 0.52,
                new double[][]{{0, 0, 0}, {0, 0, 0.12}, {0.02, 0.03, 0.42}, {0.03, 0.05, 0.75}, {0.02, 0.04, 0.95}},
                new double[]{0.52, 0.46, 0.63, 0.5, 0.0}, 0.34, 1.7, 11L, out));
        entry("seta", "Roca en forma de seta: cuello fino y sombrero ancho", (u, v, out) -> body(u, v, 0.0, 0.0, 0.5,
                new double[][]{{0, 0, 0}, {0, 0, 0.18}, {0.02, 0, 0.5}, {0.04, 0.02, 0.62}, {0.04, 0.03, 0.8},
                        {0.03, 0.02, 0.98}},
                new double[]{0.5, 0.27, 0.22, 0.55, 0.6, 0.0}, 0.24, 1.9, 23L, out));
        entry("colmillo", "Pico curvo que se inclina hacia arriba de la imagen", (u, v, out) -> body(u, v, 0.0, -0.35,
                0.46,
                new double[][]{{0, 0, 0}, {0, 0.03, 0.35}, {0, 0.16, 0.7}, {0, 0.42, 1.0}, {0, 0.8, 1.15}},
                new double[]{0.46, 0.34, 0.27, 0.18, 0.0}, 0.3, 1.8, 37L, out));
        entry("arco", "Arco de roca que se apoya en dos pies", (u, v, out) -> body(u, v, -0.58, 0.0, 0.34,
                new double[][]{{0, 0, 0}, {0.02, 0, 0.3}, {0.16, 0.01, 0.6}, {0.45, 0.03, 0.78}, {0.75, 0.03, 0.74},
                        {1.02, 0.01, 0.5}, {1.13, 0, 0.18}, {1.16, 0, -0.2}},
                new double[]{0.34, 0.24, 0.2, 0.19, 0.2, 0.24, 0.3, 0.0}, 0.3, 1.8, 41L, out));
        entry("cornisa", "Saliente alargado, plano por arriba y con la panza en cuña", (u, v, out) -> sweep(u, v, 0.9,
                new double[][]{{0.6, 0.0}, {0.3, 0.04}, {0.34, 0.2}, {0.42, 0.45}, {0.44, 0.7}, {0.32, 0.82},
                        {0.12, 0.72}, {-0.05, 0.48}, {-0.2, 0.26}, {-0.45, 0.1}, {-0.75, 0.0}}, 0.22, 53L, out));
        entry("ola", "Ola que rompe hacia abajo de la imagen", (u, v, out) -> sweep(u, v, 0.88,
                new double[][]{{0.85, 0.0}, {0.55, 0.16}, {0.3, 0.42}, {0.05, 0.72}, {-0.28, 0.86}, {-0.56, 0.74},
                        {-0.62, 0.54}, {-0.5, 0.5}, {-0.34, 0.6}, {-0.12, 0.52}, {0.0, 0.28}, {-0.1, 0.06},
                        {-0.18, 0.0}, {-0.85, 0.0}}, 0.08, 67L, out));
        entry("estratos", "Pila de losas con las capas blandas comidas por la erosión", (u, v, out) -> body(u, v, 0.0,
                0.0, 0.58,
                new double[][]{{0, 0, 0}, {0, 0, 0.06}, {0.01, 0, 0.24}, {0.03, 0.02, 0.29}, {0.04, 0.02, 0.48},
                        {0.03, 0.02, 0.53}, {0.03, 0.03, 0.7}, {0.08, 0.04, 0.75}, {0.09, 0.04, 0.95},
                        {0.09, 0.04, 1.02}},
                new double[]{0.58, 0.38, 0.34, 0.72, 0.7, 0.3, 0.27, 0.58, 0.5, 0.0}, 0.26, 1.2, 71L, out));
        entry("cueva", "Hueco más ancho por dentro que en la boca", (u, v, out) -> body(u, v, 0.0, 0.0, 0.4,
                new double[][]{{0, 0, 0}, {0, 0, -0.12}, {0, 0.02, -0.35}, {0.02, 0.03, -0.62}, {0.03, 0.04, -0.85}},
                new double[]{0.4, 0.36, 0.6, 0.5, 0.0}, 0.3, 1.8, 83L, out));
    }

    /** Hacia dónde se mueve cada punto del plano. */
    @FunctionalInterface
    private interface Shape {
        void at(double u, double v, double[] out);
    }

    private record Entry(String description, Shape shape) {
    }

    private VdmLibrary() {
    }

    private static void entry(String name, String description, Shape shape) {
        ENTRIES.put(name, new Entry(description, shape));
    }

    /** Los nombres, en el orden de la galería. */
    public static List<String> names() {
        return List.copyOf(ENTRIES.keySet());
    }

    public static boolean has(String name) {
        return ENTRIES.containsKey(name);
    }

    /** Qué es, o {@code null} si no es de serie. */
    public static String description(String name) {
        Entry entry = ENTRIES.get(name);
        return entry == null ? null : entry.description;
    }

    public static VdmMap get(String name) {
        Entry entry = ENTRIES.get(name);
        if (entry == null) {
            throw new IllegalArgumentException("No hay ningún VDM de serie llamado " + name);
        }
        return READY.computeIfAbsent(name, key -> paint(key, entry.shape));
    }

    private static VdmMap paint(String name, Shape shape) {
        float[][] channels = new float[3][SIDE * SIDE];
        double[] out = new double[3];
        for (int row = 0; row < SIDE; row++) {
            for (int column = 0; column < SIDE; column++) {
                shape.at((column + 0.5) / SIDE * 2.0 - 1.0, 1.0 - (row + 0.5) / SIDE * 2.0, out);
                for (int component = 0; component < 3; component++) {
                    channels[component][row * SIDE + column] = (float) out[component];
                }
            }
        }
        return VdmMap.of(name, SIDE, SIDE, channels[0], channels[1], channels[2]);
    }

    /**
     * Un disco del plano estirado a lo largo de un eje: el borde del disco se queda en su sitio y el centro acaba en
     * la punta.
     *
     * @param radii  grosor en cada punto del eje; el primero es el radio del disco y el último, la punta
     * @param rough  cuánto cambia el grosor con el ruido
     * @param grain  frecuencia del ruido
     */
    private static void body(double u, double v, double centerU, double centerV, double disc, double[][] axis,
                             double[] radii, double rough, double grain, long seed, double[] out) {
        double du = u - centerU;
        double dv = v - centerV;
        double distance = Math.hypot(du, dv) / disc;
        out[0] = 0.0;
        out[1] = 0.0;
        out[2] = 0.0;
        if (distance >= 1.0) {
            return;
        }
        double along = 1.0 - distance;
        double[] point = spline(axis, along);
        double[] ahead = spline(axis, Math.min(1.0, along + 0.02));
        double[] behind = spline(axis, Math.max(0.0, along - 0.02));
        double tu = ahead[0] - behind[0];
        double tv = ahead[1] - behind[1];
        double tn = ahead[2] - behind[2];
        double length = Math.max(1.0E-9, Math.sqrt(tu * tu + tv * tv + tn * tn));
        // El eje se dobla poco a poco: en la base la sección es el propio disco.
        double bend = VdmMap.smoothstep(along * 3.0);
        double sign = tn < 0.0 && Math.abs(tn) >= Math.hypot(tu, tv) && axis[axis.length - 1][2] < 0.0
                && axis[1][2] < 0.0 ? -1.0 : 1.0;
        double[] turned = turn(distance < 1.0E-9 ? 0.0 : du / (disc * distance),
                distance < 1.0E-9 ? 0.0 : dv / (disc * distance), tu / length * bend * sign, tv / length * bend * sign,
                1.0 + (tn / length * sign - 1.0) * bend);
        // El ruido va sobre todo con la dirección, no con la altura: las aristas suben de la base a la punta.
        double around = grain * (0.65 + 0.35 * distance) / Math.max(1.0E-9, distance);
        double noise = StampNoise.fbm(du / disc * around, dv / disc * around, seed, 4);
        double thickness = radius(radii, along) * (1.0 + rough * noise * VdmMap.smoothstep(along * 5.0) * 1.8);
        out[0] = centerU + point[0] + turned[0] * thickness - u;
        out[1] = centerV + point[1] + turned[1] * thickness - v;
        out[2] = point[2] + turned[2] * thickness;
    }

    /** Gira una dirección del plano lo mismo que gira «fuera» hasta la dirección del eje (el giro más corto). */
    private static double[] turn(double x, double y, double axisX, double axisY, double axisZ) {
        double length = Math.sqrt(axisX * axisX + axisY * axisY + axisZ * axisZ);
        double ax = axisX / length;
        double ay = axisY / length;
        double az = axisZ / length;
        // Rodrigues con el eje (0,0,1) × a.
        double factor = 1.0 / Math.max(1.0E-9, 1.0 + az);
        double dot = ax * x + ay * y;
        return new double[]{x - ax * dot * factor, y - ay * dot * factor, -dot};
    }

    /**
     * Un perfil repetido a lo ancho de la imagen: {@code profile} son puntos (arriba, fuera) desde el borde de arriba
     * hasta el de abajo. Hacia los lados se va aplanando.
     */
    private static void sweep(double u, double v, double halfWidth, double[][] profile, double rough, long seed,
                              double[] out) {
        out[0] = 0.0;
        out[1] = 0.0;
        out[2] = 0.0;
        double first = profile[0][0];
        double last = profile[profile.length - 1][0];
        double along = (first - v) / (first - last);
        double side = Math.abs(u) / halfWidth;
        if (along <= 0.0 || along >= 1.0 || side >= 1.0) {
            return;
        }
        double noise = StampNoise.fbm(u * 2.6 + 7.0, v * 1.4, seed, 4);
        double weight = VdmMap.smoothstep((1.0 - side) * 2.4) * (1.0 + noise * rough * 2.0);
        double[] point = spline(profile, along);
        out[1] = (point[0] - v) * weight;
        out[2] = point[1] * weight;
    }

    /** Curva suave (Catmull-Rom) por los puntos; cada tramo ocupa la misma parte de la lámina. */
    private static double[] spline(double[][] points, double along) {
        double wanted = Math.clamp(along, 0.0, 1.0) * (points.length - 1);
        int segment = Math.min(points.length - 2, (int) wanted);
        double t = wanted - segment;
        double[] before = points[Math.max(0, segment - 1)];
        double[] from = points[segment];
        double[] to = points[segment + 1];
        double[] after = points[Math.min(points.length - 1, segment + 2)];
        double[] result = new double[from.length];
        for (int axis = 0; axis < result.length; axis++) {
            result[axis] = catmull(before[axis], from[axis], to[axis], after[axis], t);
        }
        return result;
    }

    private static double radius(double[] radii, double along) {
        double wanted = along * (radii.length - 1);
        int segment = Math.min(radii.length - 2, (int) wanted);
        double t = wanted - segment;
        if (segment == radii.length - 2) {
            // La punta, redonda.
            return radii[segment] * Math.sqrt(Math.max(0.0, 1.0 - t * t));
        }
        return Math.max(0.0, catmull(radii[Math.max(0, segment - 1)], radii[segment], radii[segment + 1],
                radii[Math.min(radii.length - 1, segment + 2)], t));
    }

    private static double catmull(double before, double from, double to, double after, double t) {
        return from + 0.5 * t * (to - before + t * (2.0 * before - 5.0 * from + 4.0 * to - after
                + t * (3.0 * (from - to) + after - before)));
    }
}

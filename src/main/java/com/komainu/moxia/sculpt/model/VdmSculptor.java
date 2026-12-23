package com.komainu.moxia.sculpt.model;

import java.util.Arrays;

/**
 * Estampa un VDM en una rejilla. La superficie del terreno se trata como una lámina ({@link VdmSheet}) que el VDM
 * estira; un bloque queda lleno si está por debajo de ella, contando los pliegues: se cuentan las veces que la recta
 * que sale del bloque la cruza hacia fuera menos las que la cruza hacia dentro.
 *
 * <p>Solo cambian los bloques que la lámina estirada deja al otro lado que la del terreno: las cuevas de debajo, los
 * árboles, los techos y los muros de al lado se quedan como están.</p>
 */
public final class VdmSculptor {
    /** Las rectas van un pelo descentradas para no pasar justo por un vértice de la lámina. */
    private static final double OFF_A = 7.3E-7;
    private static final double OFF_B = 4.1E-7;

    /** Desenfoque de la soldadura del pie con Fundir al 100 %: por bloque de radio, y como mucho en bloques. */
    private static final double WELD = 0.28;
    private static final double MAX_WELD = 6.0;
    /** Parte de lo que hay alrededor que tiene que haber cambiado para soldar ahí. */
    private static final double WELD_NEAR = 0.06;

    /** Lo que baja la hierba con el suelo: en un hueco más hondo que esto, el fondo es de lo que haya. */
    private static final int SKIN_DEPTH = 4;

    private VdmSculptor() {
    }

    /** @param added material de lo que aparece (el de alrededor o una paleta) */
    public static ModelSculptor.Result apply(ModelGrid grid, VdmStroke stroke, MaterialChooser added,
                                             Runnable checkCancelled) {
        boolean[] before = new boolean[grid.size()];
        for (int index = 0; index < before.length; index++) {
            before[index] = grid.material[index] != ModelGrid.FREE;
        }
        VdmGround ground = VdmGround.follow(grid, stroke);
        VdmSheet sheet = VdmSheet.stretch(ground, stroke, checkCancelled);
        boolean[] after = before.clone();
        if (sheet != null) {
            checkCancelled.run();
            fill(grid, stroke, ground, Crossings.of(sheet, ground), after);
            checkCancelled.run();
            weld(grid, stroke, ground, before, after);
            checkCancelled.run();
            dropLoose(grid, before, after);
        }
        return ModelSculptor.materials(grid, before, after, null, added, MaterialChooser.AIR, SKIN_DEPTH);
    }

    private static void fill(ModelGrid grid, VdmStroke stroke, VdmGround ground, Crossings crossings,
                             boolean[] after) {
        VdmFrame frame = stroke.frame();
        int lowX = grid.minimumX - stroke.centerX();
        int lowY = grid.minimumY - stroke.centerY();
        int lowZ = grid.minimumZ - stroke.centerZ();
        int highK = frame.k(lowX + grid.sizeX - 1, lowY + grid.sizeY - 1, lowZ + grid.sizeZ - 1);
        int lowK = Math.min(frame.k(lowX, lowY, lowZ), highK);
        highK = Math.max(frame.k(lowX, lowY, lowZ), highK);
        for (int column = 0; column < ground.level.length; column++) {
            int from = crossings.starts[column];
            int to = crossings.starts[column + 1];
            int level = ground.level[column];
            int total = 0;
            for (int crossing = from; crossing < to; crossing++) {
                total += crossings.signs[crossing];
            }
            if (from == to || total < 0 || total > 1) {
                continue;
            }
            int a = ground.minA + column % ground.sizeA;
            int b = ground.minB + column / ground.sizeA;
            for (int k = lowK; k <= highK; k++) {
                // Fuera de la lámina el terreno sigue: se cuenta como un cruce más a su altura.
                int above = total == 0 && k < level ? 1 : 0;
                for (int crossing = from; crossing < to; crossing++) {
                    if (crossings.heights[crossing] > k) {
                        above += crossings.signs[crossing];
                    }
                }
                boolean solid = above > 0;
                if (solid == k < level) {
                    continue;
                }
                int index = grid.index(stroke.centerX() + frame.x(a, b, k), stroke.centerY() + frame.y(a, b, k),
                        stroke.centerZ() + frame.z(a, b, k));
                if (grid.editable[index]) {
                    after[index] = solid;
                }
            }
        }
    }

    /**
     * Suelda el pie: a ras del terreno rellena el rincón entre la forma y el suelo (o redondea la boca de lo que se
     * hunde), con el desenfoque y el umbral de {@code soldar} y {@code fundir}. Se va apagando al alejarse del suelo,
     * así que la forma no pierde detalle, y solo actúa donde el VDM ha cambiado algo cerca.
     */
    private static void weld(ModelGrid grid, VdmStroke stroke, VdmGround ground, boolean[] before, boolean[] after) {
        double sigma = stroke.blend() * Math.min(WELD * stroke.radius(), MAX_WELD);
        if (sigma < 0.4) {
            return;
        }
        float[] mass = new float[after.length];
        float[] change = new float[after.length];
        for (int index = 0; index < after.length; index++) {
            mass[index] = after[index] ? 1.0F : 0.0F;
            change[index] = after[index] == before[index] ? 0.0F : after[index] ? 1.0F : -1.0F;
        }
        float[] around = ModelFields.gaussian(grid, mass, sigma);
        float[] influence = ModelFields.gaussian(grid, change, sigma);
        VdmFrame frame = stroke.frame();
        double reach = 3.0 * sigma + 1.0;
        for (int index = 0; index < after.length; index++) {
            if (!grid.editable[index] || Math.abs(influence[index]) < WELD_NEAR || after[index] == influence[index] > 0) {
                continue;
            }
            int x = grid.x(index) - stroke.centerX();
            int y = grid.y(index) - stroke.centerY();
            int z = grid.z(index) - stroke.centerZ();
            double away = Math.abs(frame.k(x, y, z) + 0.5 - ground.level(frame.a(x, y, z), frame.b(x, y, z))) / reach;
            if (away < 1.0) {
                double weight = 1.0 - away * away * (3.0 - 2.0 * away);
                after[index] = ModelFields.lerp(mass[index], around[index], weight) > 0.5;
            }
        }
    }

    /**
     * Quita las migas: grupos de bloques nuevos que no tocan nada de lo que había (un brazo demasiado fino para el
     * radio se rompe en trozos) y burbujas que no dan al aire.
     */
    private static void dropLoose(ModelGrid grid, boolean[] before, boolean[] after) {
        boolean[] seen = new boolean[after.length];
        int[] queue = new int[64];
        for (int start = 0; start < after.length; start++) {
            if (seen[start] || after[start] == before[start]) {
                continue;
            }
            boolean solid = after[start];
            boolean attached = false;
            int written = 0;
            queue[written++] = start;
            seen[start] = true;
            for (int read = 0; read < written; read++) {
                int x = grid.x(queue[read]);
                int y = grid.y(queue[read]);
                int z = grid.z(queue[read]);
                for (int[] offset : ModelGrid.Neighbors.FACES) {
                    if (!grid.contains(x + offset[0], y + offset[1], z + offset[2])) {
                        continue;
                    }
                    int next = grid.index(x + offset[0], y + offset[1], z + offset[2]);
                    if (after[next] == before[next]) {
                        attached |= before[next] == solid;
                    } else if (!seen[next] && after[next] == solid) {
                        seen[next] = true;
                        if (written == queue.length) {
                            queue = Arrays.copyOf(queue, queue.length * 2);
                        }
                        queue[written++] = next;
                    }
                }
            }
            if (!attached) {
                for (int index = 0; index < written; index++) {
                    after[queue[index]] = !solid;
                }
            }
        }
    }

    /** Dónde cruza la lámina la recta de cada columna: altura y si se sale (1) o se entra (−1) al ir hacia fuera. */
    private static final class Crossings {
        /** Los cruces de la columna {@code c} van de {@code starts[c]} a {@code starts[c + 1]}. */
        private final int[] starts;
        private final double[] heights;
        private final byte[] signs;

        private Crossings(int[] starts, double[] heights, byte[] signs) {
            this.starts = starts;
            this.heights = heights;
            this.signs = signs;
        }

        static Crossings of(VdmSheet sheet, VdmGround ground) {
            Collector found = new Collector(sheet, ground);
            for (int row = 0; row < sheet.sizeB - 1; row++) {
                for (int column = 0; column < sheet.sizeA - 1; column++) {
                    int node = row * sheet.sizeA + column;
                    found.triangle(node, node + 1, node + sheet.sizeA + 1);
                    found.triangle(node, node + sheet.sizeA + 1, node + sheet.sizeA);
                }
            }
            int[] starts = new int[ground.level.length + 1];
            for (int index = 0; index < found.count; index++) {
                starts[found.columns[index] + 1]++;
            }
            for (int column = 0; column < ground.level.length; column++) {
                starts[column + 1] += starts[column];
            }
            int[] next = starts.clone();
            double[] heights = new double[found.count];
            byte[] signs = new byte[found.count];
            for (int index = 0; index < found.count; index++) {
                int slot = next[found.columns[index]]++;
                heights[slot] = found.heights[index];
                signs[slot] = found.signs[index];
            }
            return new Crossings(starts, heights, signs);
        }
    }

    private static final class Collector {
        private final VdmSheet sheet;
        private final VdmGround ground;
        private int[] columns = new int[4096];
        private double[] heights = new double[4096];
        private byte[] signs = new byte[4096];
        private int count;

        Collector(VdmSheet sheet, VdmGround ground) {
            this.sheet = sheet;
            this.ground = ground;
        }

        /** Un triángulo de la lámina; sin estirar, sus vértices van en sentido contrario al reloj. */
        void triangle(int first, int second, int third) {
            double[] a = sheet.a;
            double[] b = sheet.b;
            int minA = Math.max(ground.minA, (int) Math.ceil(Math.min(a[first], Math.min(a[second], a[third]))
                    - OFF_A));
            int maxA = Math.min(ground.minA + ground.sizeA - 1, (int) Math.floor(Math.max(a[first],
                    Math.max(a[second], a[third])) - OFF_A));
            int minB = Math.max(ground.minB, (int) Math.ceil(Math.min(b[first], Math.min(b[second], b[third]))
                    - OFF_B));
            int maxB = Math.min(ground.minB + ground.sizeB - 1, (int) Math.floor(Math.max(b[first],
                    Math.max(b[second], b[third])) - OFF_B));
            for (int atB = minB; atB <= maxB; atB++) {
                for (int atA = minA; atA <= maxA; atA++) {
                    double x = atA + OFF_A;
                    double y = atB + OFF_B;
                    boolean side = left(first, second, x, y);
                    if (side == left(second, third, x, y) && side == left(third, first, x, y)) {
                        add((atB - ground.minB) * ground.sizeA + atA - ground.minA, height(first, second, third, x, y),
                                side);
                    }
                }
            }
        }

        /**
         * De qué lado de una arista cae la recta. Se calcula siempre en el mismo orden de vértices, así los dos
         * triángulos que comparten la arista nunca se contradicen: ni huecos ni cruces dobles.
         */
        private boolean left(int from, int to, double x, double y) {
            return from < to ? cross(from, to, x, y) >= 0.0 : !(cross(to, from, x, y) >= 0.0);
        }

        private double cross(int from, int to, double x, double y) {
            return (sheet.a[to] - sheet.a[from]) * (y - sheet.b[from]) - (sheet.b[to] - sheet.b[from])
                    * (x - sheet.a[from]);
        }

        private double height(int first, int second, int third, double x, double y) {
            double toFirst = cross(second, third, x, y);
            double toSecond = cross(third, first, x, y);
            double toThird = cross(first, second, x, y);
            double area = toFirst + toSecond + toThird;
            if (Math.abs(area) < 1.0E-15) {
                return (sheet.height[first] + sheet.height[second] + sheet.height[third]) / 3.0;
            }
            return (sheet.height[first] * toFirst + sheet.height[second] * toSecond + sheet.height[third] * toThird)
                    / area;
        }

        private void add(int column, double height, boolean outward) {
            if (count == columns.length) {
                columns = Arrays.copyOf(columns, count * 2);
                heights = Arrays.copyOf(heights, count * 2);
                signs = Arrays.copyOf(signs, count * 2);
            }
            columns[count] = column;
            heights[count] = height;
            signs[count++] = (byte) (outward ? 1 : -1);
        }
    }
}

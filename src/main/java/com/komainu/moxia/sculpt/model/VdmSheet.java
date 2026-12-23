package com.komainu.moxia.sculpt.model;

import com.komainu.moxia.terrain.stamp.StampNoise;

import java.util.Arrays;

/**
 * La superficie del terreno como una lámina de puntos, ya estirada por un VDM y fundida con lo de alrededor.
 *
 * <p>La mezcla es laplaciana: lo que el VDM cambia se separa en bandas, de la forma grande al detalle, y cada una se
 * apaga en su propia franja alrededor del borde del contenido, ancha para la forma grande y estrecha para el detalle.
 * Con una sola franja para todo, o se ve la costura (franja estrecha) o el detalle se emborrona (franja ancha).</p>
 */
final class VdmSheet {
    /** Puntos por lado como mucho: con radios grandes la lámina es menos fina, nunca menos de dos por bloque. */
    private static final int MAX_NODES = 420;
    /** Un punto que sale o se hunde menos que esto (en bloques) no cuenta como contenido. */
    private static final double CONTENT = 0.35;
    /** La franja más estrecha, en bloques. */
    private static final double NARROWEST = 0.6;
    private static final int MAX_BANDS = 5;
    private static final double NOISE_FREQUENCY = 3.0;

    /** Primera columna de la lámina y cuántos puntos hay por bloque. */
    final int minA;
    final int minB;
    final int density;
    final int sizeA;
    final int sizeB;
    /** Dónde acaba cada punto: a, b y altura hacia fuera (el centro del bloque pulsado es el 0). */
    final double[] a;
    final double[] b;
    final double[] height;

    private VdmSheet(int minA, int minB, int density, int sizeA, int sizeB) {
        this.minA = minA;
        this.minB = minB;
        this.density = density;
        this.sizeA = sizeA;
        this.sizeB = sizeB;
        this.a = new double[sizeA * sizeB];
        this.b = new double[sizeA * sizeB];
        this.height = new double[sizeA * sizeB];
    }

    /** La lámina estirada, o {@code null} si el VDM no llega a mover nada. */
    static VdmSheet stretch(VdmGround ground, VdmStroke stroke, Runnable cancel) {
        VdmFrame frame = stroke.frame();
        double wide = stroke.radius() * stroke.map().halfWidth();
        double high = stroke.radius() * stroke.map().halfHeight();
        int halfA = (int) Math.ceil(wide * Math.abs(frame.rightA()) + high * Math.abs(frame.upA())) + stroke.margin();
        int halfB = (int) Math.ceil(wide * Math.abs(frame.rightB()) + high * Math.abs(frame.upB())) + stroke.margin();
        int density = Math.clamp(MAX_NODES / (Math.max(halfA, halfB) * 2), 2, 10);
        VdmSheet sheet = new VdmSheet(-halfA, -halfB, density, halfA * 2 * density + 1, halfB * 2 * density + 1);
        ModelGrid plane = ModelGrid.create(0, 0, 0, sheet.sizeA, 1, sheet.sizeB);
        float[] rest = sheet.rest(ground);
        float[][] change = new float[3][rest.length];
        boolean[] content = sheet.displace(stroke, change);
        if (content == null) {
            return null;
        }
        if (stroke.blend() > 0.0) {
            sheet.extend(content, change);
        }
        cancel.run();
        // El VDM se apoya en el terreno alisado (sus baches quedan debajo), y cada punto en el de donde cae, no en el de
        // donde sale: en una cuesta, lo que se empuja de lado sube y baja con ella.
        float[] base = ModelFields.gaussian(plane, rest, Math.max(1.0, stroke.radius() * 0.25) * density);
        for (int node = 0; node < rest.length; node++) {
            change[2][node] += sheet.at(base, node % sheet.sizeA + change[0][node] * density,
                    node / sheet.sizeA + change[1][node] * density) - rest[node];
        }
        cancel.run();
        sheet.blend(plane, content, change, stroke, cancel);
        for (int node = 0; node < rest.length; node++) {
            sheet.a[node] = sheet.minA + (node % sheet.sizeA) / (double) density + change[0][node];
            sheet.b[node] = sheet.minB + (node / sheet.sizeA) / (double) density + change[1][node];
            sheet.height[node] = rest[node] + change[2][node];
        }
        return sheet;
    }

    /** Valor de un campo entre los puntos {@code column} y {@code row} (con decimales); fuera, el del borde. */
    private double at(float[] values, double column, double row) {
        double x = Math.clamp(column, 0.0, sizeA - 1.0);
        double y = Math.clamp(row, 0.0, sizeB - 1.0);
        int left = Math.min(sizeA - 2, (int) x);
        int top = Math.min(sizeB - 2, (int) y);
        int node = top * sizeA + left;
        return ModelFields.lerp(ModelFields.lerp(values[node], values[node + 1], x - left),
                ModelFields.lerp(values[node + sizeA], values[node + sizeA + 1], x - left), y - top);
    }

    /** La superficie del terreno en cada punto: exacta en el centro de cada columna. */
    private float[] rest(VdmGround ground) {
        float[] rest = new float[a.length];
        for (int row = 0; row < sizeB; row++) {
            int columnB = minB + row / density;
            double fb = row % density / (double) density;
            for (int column = 0; column < sizeA; column++) {
                int columnA = minA + column / density;
                double fa = column % density / (double) density;
                double near = ModelFields.lerp(ground.level(columnA, columnB), ground.level(columnA + 1, columnB),
                        fa);
                double far = ModelFields.lerp(ground.level(columnA, columnB + 1),
                        ground.level(columnA + 1, columnB + 1), fa);
                rest[row * sizeA + column] = (float) (ModelFields.lerp(near, far, fb) - 0.5);
            }
        }
        return rest;
    }

    /**
     * Pone en {@code change} hacia dónde mueve el VDM cada punto (a, b, fuera) y devuelve los que son contenido: los
     * que salen o se hunden y los que quedan rodeados por ellos. Los que solo resbalan por el plano no cambian nada.
     */
    private boolean[] displace(VdmStroke stroke, float[][] change) {
        VdmFrame frame = stroke.frame();
        double radius = stroke.radius();
        double scale = radius * stroke.strength();
        double step = Math.max(0.5, 1.0 / density) / radius;
        double mirror = stroke.mirrored() ? -1.0 : 1.0;
        double outward = stroke.invert() ? -1.0 : 1.0;
        boolean[] moved = new boolean[a.length];
        boolean any = false;
        double[] out = new double[3];
        for (int row = 0; row < sizeB; row++) {
            double atB = minB + row / (double) density;
            for (int column = 0; column < sizeA; column++) {
                double atA = minA + column / (double) density;
                double u = (atA * frame.rightA() + atB * frame.rightB()) / radius * mirror;
                double v = (atA * frame.upA() + atB * frame.upB()) / radius;
                stroke.map().sample(u, v, step, out);
                if (out[0] == 0.0 && out[1] == 0.0 && out[2] == 0.0) {
                    continue;
                }
                double size = scale;
                if (stroke.detail() > 0.0) {
                    size *= 1.0 + stroke.detail() * StampNoise.fbm(u * NOISE_FREQUENCY, v * NOISE_FREQUENCY,
                            stroke.detailSeed(), 3);
                }
                double right = out[0] * mirror * size;
                double up = out[1] * size;
                double lift = out[2] * outward * size;
                int node = row * sizeA + column;
                change[0][node] = (float) (right * frame.rightA() + up * frame.upA());
                change[1][node] = (float) (right * frame.rightB() + up * frame.upB());
                change[2][node] = (float) lift;
                moved[node] = Math.abs(lift) > CONTENT;
                any |= moved[node];
            }
        }
        return any ? enclosed(moved) : null;
    }

    /** Los puntos marcados más los huecos que rodean: todo lo que no se alcanza desde el borde. */
    private boolean[] enclosed(boolean[] marked) {
        boolean[] outside = new boolean[marked.length];
        int[] queue = new int[marked.length];
        int written = 0;
        for (int node = 0; node < marked.length; node++) {
            int column = node % sizeA;
            int row = node / sizeA;
            if ((column == 0 || row == 0 || column == sizeA - 1 || row == sizeB - 1) && !marked[node]) {
                outside[node] = true;
                queue[written++] = node;
            }
        }
        for (int read = 0; read < written; read++) {
            int node = queue[read];
            int column = node % sizeA;
            int row = node / sizeA;
            for (int side = 0; side < 4; side++) {
                int nextColumn = column + (side == 0 ? 1 : side == 1 ? -1 : 0);
                int nextRow = row + (side == 2 ? 1 : side == 3 ? -1 : 0);
                if (nextColumn < 0 || nextRow < 0 || nextColumn >= sizeA || nextRow >= sizeB) {
                    continue;
                }
                int next = nextRow * sizeA + nextColumn;
                if (!outside[next] && !marked[next]) {
                    outside[next] = true;
                    queue[written++] = next;
                }
            }
        }
        boolean[] inside = new boolean[marked.length];
        for (int node = 0; node < inside.length; node++) {
            inside[node] = !outside[node];
        }
        return inside;
    }

    /**
     * Prolonga el contenido hacia fuera con el valor de su borde. Un VDM que llega hasta el borde de la imagen se corta
     * ahí de golpe, y ese corte es detalle fino: sin esto la mezcla lo conservaría como una costura. Los que acaban en
     * cero no cambian.
     */
    private void extend(boolean[] content, float[][] change) {
        boolean[] done = content.clone();
        int[] queue = new int[content.length];
        int written = 0;
        for (int node = 0; node < done.length; node++) {
            if (done[node]) {
                queue[written++] = node;
            }
        }
        for (int read = 0; read < written; read++) {
            int node = queue[read];
            int column = node % sizeA;
            int row = node / sizeA;
            for (int nextRow = Math.max(0, row - 1); nextRow <= Math.min(sizeB - 1, row + 1); nextRow++) {
                for (int nextColumn = Math.max(0, column - 1); nextColumn <= Math.min(sizeA - 1, column + 1);
                     nextColumn++) {
                    int next = nextRow * sizeA + nextColumn;
                    if (!done[next]) {
                        done[next] = true;
                        queue[written++] = next;
                        for (float[] values : change) {
                            values[next] = values[node];
                        }
                    }
                }
            }
        }
    }

    /** Deja en {@code change} solo lo que toca en cada punto, banda a banda. */
    private void blend(ModelGrid plane, boolean[] content, float[][] change, VdmStroke stroke, Runnable cancel) {
        boolean[] rest = new boolean[content.length];
        for (int node = 0; node < rest.length; node++) {
            rest[node] = !content[node];
        }
        float[] toRest = ModelFields.squaredDistance(plane, rest);
        float[] toContent = ModelFields.squaredDistance(plane, content);
        // Distancia al borde del contenido, en bloques: positiva dentro.
        float[] border = new float[content.length];
        double deepest = 0.0;
        for (int node = 0; node < border.length; node++) {
            double distance = (content[node] ? Math.sqrt(toRest[node]) - 0.5 : 0.5 - Math.sqrt(toContent[node]))
                    / density;
            border[node] = (float) distance;
            deepest = Math.max(deepest, distance);
        }
        // Nunca más ancha que el contenido: el centro conserva la forma entera aunque sea un pie estrecho.
        double widest = stroke.blend() * Math.min(VdmStroke.WIDEST_BLEND * stroke.radius(), deepest * 0.9);
        if (widest < NARROWEST * 0.5) {
            for (float[] values : change) {
                for (int node = 0; node < values.length; node++) {
                    values[node] = content[node] ? values[node] : 0.0F;
                }
            }
            return;
        }
        int bands = Math.clamp((int) Math.floor(Math.log(widest / NARROWEST) / Math.log(2.0)), 0, MAX_BANDS);
        for (float[] values : change) {
            float[] whole = values.clone();
            float[] current = whole;
            Arrays.fill(values, 0.0F);
            for (int band = 0; band <= bands; band++) {
                cancel.run();
                double width = widest / (1 << (bands - band));
                float[] coarser = band == bands ? null
                        : ModelFields.gaussian(plane, whole, width * density);
                for (int node = 0; node < values.length; node++) {
                    double part = Math.clamp(0.5 + 0.5 * border[node] / width, 0.0, 1.0);
                    if (part > 0.0) {
                        double detail = coarser == null ? current[node] : current[node] - coarser[node];
                        values[node] += (float) (part * part * (3.0 - 2.0 * part) * detail);
                    }
                }
                current = coarser;
            }
        }
    }
}

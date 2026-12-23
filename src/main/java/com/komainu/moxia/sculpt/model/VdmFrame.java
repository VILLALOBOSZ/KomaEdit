package com.komainu.moxia.sculpt.model;

/**
 * Cómo se apoya un VDM en la cara pulsada: hacia dónde sale y qué dirección del mundo es la derecha y la de arriba de
 * la imagen. Se ve derecho desde donde está el jugador: en una pared, arriba es arriba; en el suelo, lo de arriba de
 * la imagen queda más lejos; en un techo, más cerca.
 *
 * <p>El plano de la cara se mide en dos ejes del mundo, <em>a</em> y <em>b</em>: x y z en suelo y techo, z e y en las
 * paredes este y oeste, x e y en las del norte y el sur.</p>
 *
 * @param normalX hacia dónde mira la cara (uno de los tres es ±1 y los otros 0)
 * @param rightA  la derecha de la imagen en el eje a
 * @param upA     arriba de la imagen en el eje a
 */
public record VdmFrame(int normalX, int normalY, int normalZ, double rightA, double rightB, double upA, double upB) {
    public VdmFrame {
        if (Math.abs(normalX) + Math.abs(normalY) + Math.abs(normalZ) != 1) {
            throw new IllegalArgumentException("La cara debe mirar a lo largo de un eje");
        }
    }

    /**
     * @param yaw  hacia dónde mira el jugador, en grados de Minecraft (180 es el norte); en las paredes no cuenta
     * @param turn giro de más, en radianes y en el sentido del reloj visto de frente
     */
    public static VdmFrame of(int normalX, int normalY, int normalZ, double yaw, double turn) {
        double forwardX = -Math.sin(Math.toRadians(yaw));
        double forwardZ = Math.cos(Math.toRadians(yaw));
        double[] up = normalY == 0 ? new double[]{0.0, 1.0, 0.0}
                : new double[]{forwardX * normalY, 0.0, forwardZ * normalY};
        // Mirando a la cara de frente, la derecha es (−normal) × arriba.
        double[] right = {-normalY * up[2] + normalZ * up[1], -normalZ * up[0] + normalX * up[2],
                -normalX * up[1] + normalY * up[0]};
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        double[] turnedUp = new double[3];
        double[] turnedRight = new double[3];
        for (int axis = 0; axis < 3; axis++) {
            turnedUp[axis] = up[axis] * cos + right[axis] * sin;
            turnedRight[axis] = right[axis] * cos - up[axis] * sin;
        }
        VdmFrame axes = new VdmFrame(normalX, normalY, normalZ, 1.0, 0.0, 0.0, 1.0);
        return new VdmFrame(normalX, normalY, normalZ, axes.a(turnedRight), axes.b(turnedRight), axes.a(turnedUp),
                axes.b(turnedUp));
    }

    private double a(double[] vector) {
        return normalX != 0 ? vector[2] : vector[0];
    }

    private double b(double[] vector) {
        return normalY != 0 ? vector[2] : vector[1];
    }

    /** La x del bloque que está a {@code (a, b)} en el plano y {@code k} bloques hacia fuera del pulsado. */
    int x(int a, int b, int k) {
        return normalX != 0 ? k * normalX : a;
    }

    int y(int a, int b, int k) {
        return normalY != 0 ? k * normalY : b;
    }

    int z(int a, int b, int k) {
        return normalZ != 0 ? k * normalZ : normalX != 0 ? a : b;
    }

    /** Lo contrario: a, b y cuánto hacia fuera de un desplazamiento del mundo. */
    int a(int x, int y, int z) {
        return normalX != 0 ? z : x;
    }

    int b(int x, int y, int z) {
        return normalY != 0 ? z : y;
    }

    int k(int x, int y, int z) {
        return x * normalX + y * normalY + z * normalZ;
    }
}

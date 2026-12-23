package com.komainu.moxia.vdm;

import com.komainu.moxia.brush.ez.BrushOptions;
import com.komainu.moxia.sculpt.model.VdmFrame;
import com.komainu.moxia.sculpt.model.VdmStroke;
import com.komainu.moxia.terrain.stamp.StampPlacement;
import com.komainu.moxia.terrain.stamp.StampVariation;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Ajustes del pincel VDM ({@code /komaedit pincel vdm}): {@code <nombre> [radio] [fuerza] [paleta] [-f fundir]
 * [-r giro] [-x variación] [-s semilla] [-k] [-m máscara] [-p]}. El giro, la variación y la semilla son los del pincel
 * de relieve.
 */
public final class VdmBrush {
    public static final int DEFAULT_RADIUS = 12;
    public static final int MIN_RADIUS = 3;
    public static final int MAX_RADIUS = 32;
    /** Por ciento. */
    public static final int MIN_STRENGTH = 10;
    public static final int MAX_STRENGTH = 300;
    public static final int DEFAULT_BLEND = 60;
    public static final String AUTO_PALETTE = "auto";
    private static final double NORTH = 180.0;

    private VdmBrush() {
    }

    public enum Rotation {
        AIM, RANDOM, FIXED
    }

    /**
     * @param strength     cuánto se exagera el desplazamiento (1 = tal cual)
     * @param palette      paleta de superficie o lista de bloques, sin leer; {@code null}: los de alrededor
     * @param blend        cuánto se funde con el terreno, de 0 a 1
     * @param angleDegrees giro fijo (con {@link Rotation#FIXED})
     * @param mask         la {@code -m} tal como se escribió, o {@code null}
     */
    public record Config(String name, int radius, double strength, String palette, double blend, Rotation rotation,
                         double angleDegrees, StampVariation variation, long seed, boolean locked, String mask) {
    }

    public static Config parse(BrushOptions options) {
        String name = VdmCatalog.normalize(options.required(0, "el VDM (" + String.join(", ", VdmLibrary.names())
                + " o el nombre de un EXR)"));
        int radius = DEFAULT_RADIUS;
        double strength = 1.0;
        String palette = null;
        int numbers = 0;
        for (int index = 1; index < options.count(); index++) {
            String token = options.positional(index);
            if (!BrushOptions.isNumber(token)) {
                if (palette != null) {
                    throw new IllegalArgumentException("No entiendo «" + token + "»");
                }
                palette = token;
            } else if (numbers == 0) {
                radius = options.integer(index, DEFAULT_RADIUS, MIN_RADIUS, MAX_RADIUS, "El radio");
                numbers++;
            } else if (numbers == 1) {
                strength = options.decimal(index, 100.0, MIN_STRENGTH, MAX_STRENGTH, "La fuerza (por ciento)") / 100.0;
                numbers++;
            } else {
                throw new IllegalArgumentException("Sobra el número " + token
                        + " (pincel vdm <nombre> [radio] [fuerza] [paleta])");
            }
        }
        Rotation rotation = Rotation.AIM;
        double angle = 0.0;
        if (options.has('r')) {
            switch (options.flag('r').toLowerCase(Locale.ROOT)) {
                case "mirada", "aim", "look", "vista" -> rotation = Rotation.AIM;
                case "azar", "random", "aleatorio" -> rotation = Rotation.RANDOM;
                default -> {
                    rotation = Rotation.FIXED;
                    angle = options.flagDecimal('r', 0.0, -360.0, 360.0, "El giro");
                }
            }
        }
        StampVariation variation = options.has('x')
                ? StampVariation.percent(options.flagDecimal('x', 0.0, 0.0, 100.0, "La variación"))
                : StampVariation.DEFAULT;
        long seed = options.has('s') ? (long) options.flagDecimal('s', 0.0, 0.0, 1.0E15, "La semilla")
                : ThreadLocalRandom.current().nextInt(1_000_000);
        return new Config(name, radius, strength, AUTO_PALETTE.equalsIgnoreCase(palette) ? null : palette,
                options.flagDecimal('f', DEFAULT_BLEND, 0.0, 100.0, "Fundir (-f)") / 100.0, rotation, angle,
                variation, seed, options.has('k'), options.has('m') ? options.flag('m') : null);
    }

    /**
     * El VDM de un clic, ya colocado.
     *
     * @param normalX hacia dónde mira la cara pulsada
     * @param yaw     hacia dónde mira el jugador (grados de Minecraft)
     * @param quarter cuartos de vuelta de más (la F)
     * @param click   número de clic desde que se eligió el pincel o se cambió la semilla
     */
    public static VdmStroke stroke(Config config, VdmMap map, int x, int y, int z, int normalX, int normalY,
                                   int normalZ, float yaw, int quarter, long seed, int click, boolean invert) {
        StampPlacement placement = config.variation.place(config.radius, config.rotation == Rotation.FIXED
                        ? Math.toRadians(config.angleDegrees) : 0.0, config.rotation == Rotation.RANDOM, seed,
                config.locked ? 0 : click);
        VdmFrame frame = VdmFrame.of(normalX, normalY, normalZ, config.rotation == Rotation.AIM ? yaw : NORTH,
                placement.angle() + quarter * Math.PI / 2.0);
        return new VdmStroke(map, x, y, z, frame, placement.extent(), config.strength, config.blend, invert,
                placement.mirrored(), placement.detail(), placement.detailSeed());
    }

    public static String controls(Config config, long seed, int quarter) {
        String rotation = switch (config.rotation) {
            case AIM -> "girado hacia donde miras (derecho en las paredes)";
            case RANDOM -> "girado al azar";
            case FIXED -> "girado " + Math.round(config.angleDegrees) + "°";
        };
        return "VDM " + config.name + ", fuerza " + Math.round(config.strength * 100.0) + " %, fundido "
                + Math.round(config.blend * 100.0) + " %, " + rotation
                + (quarter == 0 ? "" : " más " + quarter * 90 + "°") + ", "
                + (config.variation.amount() <= 0.0 ? "sin variación"
                : "variación " + Math.round(config.variation.amount() * 100.0) + " %") + ", semilla " + seed
                + (config.locked ? " bloqueada" : "") + " · clic derecho: hacia fuera · clic izquierdo: hacia dentro"
                + " · F: gira 90° · Mayús+F: semilla nueva";
    }
}

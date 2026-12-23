package com.komainu.moxia.share;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * El bloque de este servidor más parecido a uno que no existe aquí (de un mod que falta o de otra versión), por su
 * nombre: {@code biomesoplenty:fir_stairs} → {@code minecraft:oak_stairs}, {@code create:andesite_casing} →
 * {@code minecraft:andesite}. Primero el mismo nombre en Minecraft; si no, la misma forma (escalera, losa, muro…)
 * con más palabras en común y menos de sobra. Si no se parece a nada, aire.
 */
public final class BlockSubstitutes {
    public static final String AIR = "minecraft:air";
    /**
     * Bloques de administración que nunca entran por un paquete: guardan órdenes o estructuras. Se cambian por aire y
     * tampoco se proponen como parecidos.
     */
    public static final Set<String> RESTRICTED = Set.of("minecraft:command_block", "minecraft:chain_command_block",
            "minecraft:repeating_command_block", "minecraft:structure_block", "minecraft:jigsaw",
            "minecraft:structure_void");
    /** Formas de bloque: lo que decide si encaja en el mismo sitio. Las de dos palabras van antes. */
    private static final List<String> FAMILIES = List.of("fence_gate", "pressure_plate", "hanging_sign",
            "wall_hanging_sign", "wall_sign", "glass_pane", "wall_banner", "stairs", "slab", "wall", "fence", "door",
            "trapdoor", "button", "sign", "banner", "log", "wood", "stem", "hyphae", "planks", "leaves", "sapling",
            "pane", "glass", "carpet", "wool", "concrete", "powder", "terracotta", "bricks", "tiles", "pillar", "lamp",
            "torch", "lantern", "candle", "bed", "ore", "flower", "mushroom", "grass", "vine", "chest", "barrel");
    /** Si nada más se parece, el de serie de cada forma (el mismo que un jugador pondría a ojo). */
    private static final Map<String, String> DEFAULTS = Map.ofEntries(
            Map.entry("stairs", "oak_stairs"), Map.entry("slab", "oak_slab"), Map.entry("wall", "cobblestone_wall"),
            Map.entry("fence", "oak_fence"), Map.entry("fence_gate", "oak_fence_gate"),
            Map.entry("door", "oak_door"), Map.entry("trapdoor", "oak_trapdoor"), Map.entry("button", "oak_button"),
            Map.entry("pressure_plate", "oak_pressure_plate"), Map.entry("sign", "oak_sign"),
            Map.entry("wall_sign", "oak_wall_sign"), Map.entry("hanging_sign", "oak_hanging_sign"),
            Map.entry("wall_hanging_sign", "oak_wall_hanging_sign"), Map.entry("log", "oak_log"),
            Map.entry("wood", "oak_wood"), Map.entry("planks", "oak_planks"), Map.entry("leaves", "oak_leaves"),
            Map.entry("sapling", "oak_sapling"), Map.entry("glass_pane", "glass_pane"), Map.entry("pane", "glass_pane"),
            Map.entry("glass", "glass"), Map.entry("carpet", "white_carpet"), Map.entry("wool", "white_wool"),
            Map.entry("concrete", "white_concrete"), Map.entry("terracotta", "terracotta"),
            Map.entry("bricks", "stone_bricks"), Map.entry("tiles", "deepslate_tiles"), Map.entry("ore", "stone"),
            Map.entry("lantern", "lantern"), Map.entry("torch", "torch"), Map.entry("chest", "chest"),
            Map.entry("barrel", "barrel"));

    /** Palabras que no dicen nada del material ({@code moss_block}, {@code block_of_x}). */
    private static final Set<String> GENERIC = Set.of("block", "of", "the");

    /** ¿Es un bloque que no puede entrar por un paquete? */
    public static boolean restricted(String id) {
        return RESTRICTED.contains(id);
    }

    /** El más parecido a {@code missing} (con espacio de nombres) que existe en {@code catalog}, o aire. Para uno solo. */
    public static String best(String missing, BlockCatalog catalog) {
        return new BlockSubstitutes(catalog).best(missing);
    }

    /** Un bloque del catálogo con su nombre ya cortado en forma y palabras. */
    private record Candidate(String id, String family, Set<String> words, int base) {
        /** Lo que se parece con {@code shared} palabras en común; ver {@link #best(String)}. */
        int score(String wanted, int shared) {
            int score = base + shared * 11;
            if (wanted != null && wanted.equals(family)) {
                return score + 100;
            }
            // Otra forma (una losa por un bloque entero) cambia lo que se ve: solo si no hay nada mejor.
            return wanted != null || family != null ? score - 50 : score;
        }
    }

    /** Lo que decide el parecido: la forma y las palabras que algún bloque de aquí también tiene. */
    private record Wanted(String family, Set<String> words) {
    }

    private final BlockCatalog catalog;
    /** Los bloques de aquí por cada palabra de su nombre. */
    private final Map<String, List<Candidate>> byWord = new HashMap<>();
    /** El que se pone de cada forma si no hay ninguna palabra en común. */
    private final Map<String, Candidate> byFamily = new HashMap<>();
    private final Map<Wanted, String> found = new HashMap<>();

    /**
     * Lee el catálogo una vez para buscar muchos parecidos: un esquema puede traer miles de nombres que no existen
     * aquí. No vale para varios hilos a la vez.
     */
    BlockSubstitutes(BlockCatalog catalog) {
        this.catalog = catalog;
        for (String id : catalog.ids()) {
            if (restricted(id) || air(id)) {
                continue;
            }
            String path = path(id);
            String family = family(path);
            Set<String> words = words(path, family);
            Candidate candidate = new Candidate(id, family, words,
                    (id.startsWith("minecraft:") ? 1 : 0) - words.size());
            for (String word : words) {
                byWord.computeIfAbsent(word, key -> new ArrayList<>()).add(candidate);
            }
            if (family != null) {
                byFamily.merge(family, candidate, (one, other) -> better(other, plain(other), one, plain(one))
                        ? other : one);
            }
        }
    }

    /** Lo que puntúa entre los de su forma sin palabras en común: el de serie, primero. */
    private static int plain(Candidate candidate) {
        return candidate.score(candidate.family, 0) + (isDefault(path(candidate.id), candidate.family) ? 5 : 0);
    }

    static boolean isDefault(String path, String family) {
        return path.equals(DEFAULTS.get(family));
    }

    /** Más puntos o, con los mismos, antes por orden alfabético. */
    private static boolean better(Candidate candidate, int score, Candidate than, int thanScore) {
        return than == null || score > thanScore || score == thanScore && candidate.id.compareTo(than.id) < 0;
    }

    /** El más parecido a {@code missing}, un bloque que no está en el catálogo, o aire. */
    String best(String missing) {
        String path = path(missing);
        String vanilla = "minecraft:" + path;
        if (!vanilla.equals(missing) && catalog.has(vanilla) && !restricted(vanilla)) {
            return vanilla;
        }
        String family = family(path);
        Set<String> words = words(path, family);
        words.retainAll(byWord.keySet());
        return found.computeIfAbsent(new Wanted(family, words), this::search);
    }

    private String search(Wanted wanted) {
        Candidate best = wanted.family == null ? null : byFamily.get(wanted.family);
        int bestScore = best == null ? 0 : plain(best);
        for (String word : wanted.words) {
            for (Candidate candidate : byWord.get(word)) {
                int shared = 0;
                for (String own : candidate.words) {
                    if (wanted.words.contains(own)) {
                        shared++;
                    }
                }
                int score = candidate.score(wanted.family, shared);
                if (better(candidate, score, best, bestScore)) {
                    best = candidate;
                    bestScore = score;
                }
            }
        }
        return best == null ? AIR : best.id;
    }

    private static String path(String id) {
        int colon = id.indexOf(':');
        return colon < 0 ? id : id.substring(colon + 1);
    }

    /** La forma del bloque por la última o las dos últimas palabras, o {@code null}. */
    static String family(String path) {
        for (String family : FAMILIES) {
            if (path.equals(family) || path.endsWith("_" + family)) {
                return family;
            }
        }
        return null;
    }

    static Set<String> words(String path, String family) {
        String body = family == null ? path : path.equals(family) ? "" : path.substring(0,
                path.length() - family.length() - 1);
        Set<String> words = new HashSet<>();
        for (String word : body.split("[_/.-]+")) {
            if (!word.isEmpty() && !GENERIC.contains(word)) {
                words.add(word);
            }
        }
        return words;
    }

    private static boolean air(String id) {
        return id.equals(AIR) || id.equals("minecraft:cave_air") || id.equals("minecraft:void_air");
    }

    /** Las propiedades de {@code properties} que existen en {@code id} con ese valor; las demás, a {@code dropped}. */
    static Map<String, String> keepValid(String id, Map<String, String> properties, BlockCatalog catalog,
                                         List<String> dropped) {
        Map<String, List<String>> valid = catalog.properties(id);
        Map<String, String> kept = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : properties.entrySet()) {
            List<String> values = valid.get(entry.getKey());
            if (values != null && values.contains(entry.getValue())) {
                kept.put(entry.getKey(), entry.getValue());
            } else if (dropped != null) {
                dropped.add(entry.getKey() + "=" + entry.getValue());
            }
        }
        return kept;
    }
}

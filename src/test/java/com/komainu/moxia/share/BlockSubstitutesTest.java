package com.komainu.moxia.share;

import org.junit.jupiter.api.Test;

import java.util.AbstractCollection;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockSubstitutesTest {
    private final BlockCatalog catalog = ShareFixtures.catalog();

    @Test
    void theSameNameInMinecraftWins() {
        assertEquals("minecraft:andesite", BlockSubstitutes.best("create:andesite", catalog));
    }

    @Test
    void theShapeMattersMoreThanTheMaterial() {
        assertEquals("minecraft:oak_stairs", BlockSubstitutes.best("biomesoplenty:fir_stairs", catalog));
        assertEquals("minecraft:spruce_stairs", BlockSubstitutes.best("mod:spruce_stairs", catalog));
        assertEquals("minecraft:andesite_slab", BlockSubstitutes.best("create:andesite_slab", catalog));
    }

    @Test
    void sharedWordsPickTheMaterial() {
        assertEquals("minecraft:andesite", BlockSubstitutes.best("create:andesite_casing", catalog));
        assertEquals("minecraft:moss_block", BlockSubstitutes.best("quark:thick_moss_block", catalog));
    }

    @Test
    void nothingAlikeIsAir() {
        assertEquals(BlockSubstitutes.AIR, BlockSubstitutes.best("mod:qwerty_zxcv", catalog));
    }

    @Test
    void adminBlocksAreNeverProposed() {
        assertEquals(BlockSubstitutes.AIR, BlockSubstitutes.best("mod:command_block", catalog));
        assertTrue(BlockSubstitutes.restricted("minecraft:command_block"));
        assertTrue(BlockSubstitutes.restricted("minecraft:structure_block"));
    }

    @Test
    void checkKeepsThePropertiesThatStillExist() {
        ShareCheck check = ShareFixtures.check();
        check.begin();
        assertEquals("minecraft:oak_stairs[facing=east,half=top]",
                check.block("biomesoplenty:fir_stairs[facing=east,half=top,mossy=true]"));
        assertEquals("minecraft:stone", check.block("stone[nonsense=1]"));
        assertEquals("minecraft:air", check.block("minecraft:command_block[facing=up]"));
        List<String> warnings = check.warnings();
        assertTrue(warnings.getFirst().contains("biomesoplenty:fir_stairs → oak_stairs"), warnings.toString());
        assertTrue(warnings.stream().anyMatch(warning -> warning.contains("nonsense=1")), warnings.toString());
        assertTrue(warnings.stream().anyMatch(warning -> warning.contains("administración")), warnings.toString());
    }

    /** Un catálogo que cuenta cuántos ids se recorren buscando parecidos. */
    private static BlockCatalog counting(BlockCatalog catalog, long[] visited) {
        return new BlockCatalog() {
            @Override
            public boolean has(String id) {
                return catalog.has(id);
            }

            @Override
            public Collection<String> ids() {
                return new AbstractCollection<>() {
                    @Override
                    public Iterator<String> iterator() {
                        Iterator<String> ids = catalog.ids().iterator();
                        return new Iterator<>() {
                            @Override
                            public boolean hasNext() {
                                return ids.hasNext();
                            }

                            @Override
                            public String next() {
                                visited[0]++;
                                return ids.next();
                            }
                        };
                    }

                    @Override
                    public int size() {
                        return catalog.ids().size();
                    }
                };
            }

            @Override
            public Map<String, List<String>> properties(String id) {
                return catalog.properties(id);
            }
        };
    }

    /**
     * Un esquema puede traer 65 000 nombres inventados, y por cada uno se volvía a leer, cortar en palabras y clasificar
     * el nombre de todos los bloques del servidor: minuto y medio con el juego base, más con mods.
     */
    @Test
    void thousandsOfMissingBlocksReadTheCatalogueOnce() {
        long[] visited = {0L};
        ShareCheck check = new ShareCheck(counting(catalog, visited), ShareLimits.DEFAULT);
        check.begin();
        for (int index = 0; index < 5_000; index++) {
            check.block("mod" + index % 7 + ":thing" + index + (index % 2 == 0 ? "_stairs" : "_stone"));
        }
        assertTrue(visited[0] <= catalog.ids().size(), visited[0] + " nombres leídos de un catálogo de "
                + catalog.ids().size());
    }

    /** Un esquema con miles de bloques que faltan no manda un mensaje de megas al chat: los primeros y cuántos más. */
    @Test
    void theWarningsStayShortHoweverManyBlocksAreMissing() {
        ShareCheck check = ShareFixtures.check();
        check.begin();
        for (int index = 0; index < 3_000; index++) {
            check.block("mod:thing" + index + "_stairs");
            check.warn("Aviso " + index);
            check.warn("Aviso " + index);
        }
        List<String> warnings = check.warnings();
        assertTrue(warnings.size() <= 50, warnings.size() + " avisos");
        assertTrue(warnings.stream().mapToInt(String::length).sum() < 5_000);
        assertTrue(warnings.getFirst().startsWith("Bloques que no hay en este servidor: mod:thing0_stairs → oak_stairs, "),
                warnings.getFirst());
        assertTrue(warnings.getFirst().endsWith(" más"), warnings.getFirst());
        assertTrue(warnings.getLast().endsWith("avisos más"), warnings.getLast());
    }

    /** Buscar por palabras y formas da lo mismo que comparar con todos los bloques, uno a uno. */
    @Test
    void searchingByWordsGivesTheSameAsComparingWithEveryBlock() {
        List<String> materials = List.of("oak", "dark_oak", "stone", "polished_andesite", "red_sand", "moss", "lapis",
                "waxed_cut_copper", "fir");
        List<String> shapes = List.of("", "_stairs", "_slab", "_wall", "_block", "_bricks", "_log", "_fence_gate",
                "_pressure_plate", "_casing", "_ore");
        Map<String, Map<String, List<String>>> blocks = new LinkedHashMap<>();
        for (int material = 0; material < materials.size() - 1; material++) {
            for (int shape = 0; shape < shapes.size(); shape++) {
                if ((material * 7 + shape * 3) % 4 != 0) {
                    blocks.put((material % 3 == 0 ? "create:" : "minecraft:") + materials.get(material)
                            + shapes.get(shape), Map.of());
                }
            }
        }
        BlockCatalog mixed = BlockCatalog.of(blocks);
        ShareCheck check = new ShareCheck(mixed, ShareLimits.DEFAULT);
        int compared = 0;
        for (String prefix : List.of("", "thick_", "stone_", "mossy_red_")) {
            for (String material : materials) {
                for (String shape : shapes) {
                    String missing = "mod:" + prefix + material + shape;
                    check.begin();
                    assertEquals(bruteForce(missing, mixed), check.block(missing), missing);
                    compared++;
                }
            }
        }
        assertEquals(4 * 9 * 11, compared);
    }

    /** La cuenta de siempre, comparando con cada bloque del catálogo. */
    private static String bruteForce(String missing, BlockCatalog catalog) {
        String path = missing.substring(missing.indexOf(':') + 1);
        if (catalog.has("minecraft:" + path)) {
            return "minecraft:" + path;
        }
        String family = BlockSubstitutes.family(path);
        Set<String> words = BlockSubstitutes.words(path, family);
        String best = null;
        int bestScore = Integer.MIN_VALUE;
        for (String candidate : catalog.ids()) {
            String candidatePath = candidate.substring(candidate.indexOf(':') + 1);
            String candidateFamily = BlockSubstitutes.family(candidatePath);
            Set<String> candidateWords = BlockSubstitutes.words(candidatePath, candidateFamily);
            int shared = (int) candidateWords.stream().filter(words::contains).count();
            boolean sameFamily = family != null && family.equals(candidateFamily);
            if (shared == 0 && !sameFamily) {
                continue;
            }
            int score = shared * 10 - (candidateWords.size() - shared) + (candidate.startsWith("minecraft:") ? 1 : 0)
                    + (sameFamily ? 100 : family != null || candidateFamily != null ? -50 : 0)
                    + (shared == 0 && BlockSubstitutes.isDefault(candidatePath, family) ? 5 : 0);
            if (score > bestScore || score == bestScore && candidate.compareTo(best) < 0) {
                best = candidate;
                bestScore = score;
            }
        }
        return best == null ? BlockSubstitutes.AIR : best;
    }
}

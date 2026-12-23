package com.komainu.moxia.recipe;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.komainu.moxia.edit.PackedBlockPlan;
import com.komainu.moxia.path.PathSnapshot;
import com.sk89q.worldedit.math.BlockVector3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Las instancias guardan la dimensión donde se construyeron: retirar una del Nether desde el mundo normal borraba lo
 * que coincidiera allí y olvidaba la de verdad. Las guardadas por versiones anteriores no la llevan y se siguen
 * leyendo.
 */
class ProceduralInstanceStoreTest {
    private static final String ID = "0a1b2c3d-0000-4000-8000-000000000001";
    private static final String NETHER = "minecraft:the_nether";
    private static final String OVERWORLD = "minecraft:overworld";
    private static final int STONE = 7;

    @TempDir
    Path folder;

    private void save(String dimension) {
        PackedBlockPlan.Builder geometry = PackedBlockPlan.builder(4);
        for (int x = 0; x < 4; x++) {
            geometry.addPattern(x, 64, -3);
        }
        ProceduralInstanceStore.save(folder, ID, dimension, ProceduralRecipe.defaults().withName("arco"),
                new PathSnapshot(List.of(BlockVector3.at(0, 64, -3), BlockVector3.at(3, 64, -3)), false, "puntos"),
                geometry.build(), new int[]{STONE, STONE, 8, 9});
    }

    @Test
    void theDimensionIsKeptWithTheInstance() {
        save(NETHER);
        ProceduralInstance read = ProceduralInstanceStore.load(folder, ID);
        assertEquals(NETHER, read.dimension());
        assertEquals(InstancePlace.Verdict.HERE, InstancePlace.verdict(read, NETHER, world(Map.of())));
        assertEquals(InstancePlace.Verdict.ELSEWHERE, InstancePlace.verdict(read, OVERWORLD, world(Map.of())),
                "aunque allí haya lo mismo");
    }

    /** El JSON de la versión anterior (formato 3) es el mismo sin la dimensión. */
    @Test
    void anInstanceSavedWithoutDimensionIsStillRead() throws IOException {
        save(NETHER);
        Path metadata = folder.resolve(ID + ".json");
        JsonObject root = JsonParser.parseString(Files.readString(metadata)).getAsJsonObject();
        root.remove("dimension");
        Files.writeString(metadata, root.toString());
        ProceduralInstance read = ProceduralInstanceStore.load(folder, ID);
        assertNull(read.dimension());
        assertEquals("arco", read.recipe().name());
        assertArrayEquals(new int[]{STONE, STONE, 8, 9}, read.stateIds());
        assertEquals(1, ProceduralInstanceStore.list(folder).size());
        assertEquals(4, ProceduralInstanceStore.list(folder).getFirst().blockCount());
    }

    /** Y el formato 1, que ni siquiera guardaba los estados. */
    @Test
    void theFirstFormatIsStillRead() throws IOException {
        save(OVERWORLD);
        Path metadata = folder.resolve(ID + ".json");
        JsonObject root = JsonParser.parseString(Files.readString(metadata)).getAsJsonObject();
        for (String added : List.of("dimension", "blocksSha256", "blockCount")) {
            root.remove(added);
        }
        root.addProperty("version", 1);
        Files.writeString(metadata, root.toString());
        try (DataOutputStream output = new DataOutputStream(new GZIPOutputStream(
                Files.newOutputStream(folder.resolve(ID + ".blocks.gz"))))) {
            output.writeInt(2);
            output.writeLong(PackedBlockPlan.pack(5, 70, 5));
            output.writeLong(PackedBlockPlan.pack(6, 70, 5));
        }
        ProceduralInstance read = ProceduralInstanceStore.load(folder, ID);
        assertNull(read.dimension());
        assertArrayEquals(new int[]{-1, -1}, read.stateIds());
        assertEquals(2, ProceduralInstanceStore.list(folder).getFirst().blockCount());
        // Sin estados que comparar basta con que haya algo: esta versión se retira sin mirar qué hay.
        assertEquals(InstancePlace.Verdict.UNSURE, InstancePlace.verdict(read, OVERWORLD, world(Map.of())));
        assertEquals(InstancePlace.Verdict.HERE, InstancePlace.verdict(read, OVERWORLD,
                world(Map.of(PackedBlockPlan.pack(5, 70, 5), STONE))));
    }

    @Test
    void withoutDimensionItIsHereIfItsBlocksAre() {
        save(null);
        ProceduralInstance old = ProceduralInstanceStore.load(folder, ID);
        assertNull(old.dimension());
        Map<Long, Integer> blocks = new HashMap<>();
        assertEquals(InstancePlace.Verdict.UNSURE, InstancePlace.verdict(old, OVERWORLD, world(blocks)));
        blocks.put(PackedBlockPlan.pack(0, 64, -3), STONE);
        assertEquals(InstancePlace.Verdict.UNSURE, InstancePlace.verdict(old, OVERWORLD, world(blocks)),
                "un bloque que coincide no basta");
        blocks.put(PackedBlockPlan.pack(1, 64, -3), STONE);
        blocks.put(PackedBlockPlan.pack(2, 64, -3), STONE);
        assertEquals(InstancePlace.Verdict.HERE, InstancePlace.verdict(old, OVERWORLD, world(blocks)),
                "la mitad sigue como se colocó; el resto lo cambió el jugador");
        assertEquals(InstancePlace.Verdict.UNSURE, InstancePlace.verdict(old, OVERWORLD, new InstancePlace.Blocks() {
            @Override
            public int stateAt(int x, int y, int z) {
                return InstancePlace.NOT_LOADED;
            }

            @Override
            public boolean isAir(int state) {
                throw new AssertionError("no hay nada que mirar");
            }
        }), "con los chunks sin cargar no se sabe");
    }

    /** Lo que se mira tiene tope: una instancia puede tener 1 500 000 bloques y esto corre en el hilo del servidor. */
    @Test
    void aHugeInstanceIsSampled() {
        int size = 300_000;
        PackedBlockPlan.Builder geometry = PackedBlockPlan.builder(size);
        int[] states = new int[size];
        for (int index = 0; index < size; index++) {
            geometry.addPattern(index % 1000, 64, index / 1000);
            states[index] = STONE;
        }
        ProceduralInstanceStore.save(folder, ID, null, ProceduralRecipe.defaults(),
                new PathSnapshot(List.of(BlockVector3.at(0, 64, 0), BlockVector3.at(3, 64, 0)), false, "puntos"),
                geometry.build(), states);
        int[] reads = {0};
        assertEquals(InstancePlace.Verdict.HERE, InstancePlace.verdict(ProceduralInstanceStore.load(folder, ID),
                OVERWORLD, new InstancePlace.Blocks() {
                    @Override
                    public int stateAt(int x, int y, int z) {
                        reads[0]++;
                        return STONE;
                    }

                    @Override
                    public boolean isAir(int state) {
                        return false;
                    }
                }));
        assertEquals(true, reads[0] > 1_000 && reads[0] <= InstancePlace.SAMPLE, "miró " + reads[0]);
    }

    private static InstancePlace.Blocks world(Map<Long, Integer> blocks) {
        return new InstancePlace.Blocks() {
            @Override
            public int stateAt(int x, int y, int z) {
                return blocks.getOrDefault(PackedBlockPlan.pack(x, y, z), 0);
            }

            @Override
            public boolean isAir(int state) {
                return state == 0;
            }
        };
    }
}

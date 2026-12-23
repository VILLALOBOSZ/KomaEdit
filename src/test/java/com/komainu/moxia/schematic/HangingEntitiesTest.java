package com.komainu.moxia.schematic;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Marcos y cuadros guardan, además de su posición, el bloque al que van ({@code TileX/Y/Z}), y al pegar WorldEdit solo
 * mira ese. Se mide en el {@code sponge.3} que recibe WorldEdit, donde la esquina del esquema está en
 * {@code Origin + Offset}: el bloque tiene que caer dentro del esquema, venga del formato que venga.
 */
class HangingEntitiesTest {
    private static final SchematicLimits LIMITS = SchematicLimits.DEFAULT;
    private static final int CURRENT = 3955;
    /** La obra se guardó en (1200, 64, -340): mide 4 × 3 × 2, con un cuadro de 2 × 2 en (2, 1, 0) y un marco en (3, 2, 1). */
    private static final int[] WORLD = {1200, 64, -340};
    private static final int[] PAINTING = {2, 1, 0};
    private static final int[] FRAME = {3, 2, 1};
    /** Los de lado par quedan medio bloque más allá: el bloque donde está la posición ya no es el del cuadro. */
    private static final double[] PAINTING_POS = {3.0, 2.0, 0.96875};
    private static final double[] FRAME_POS = {3.5, 2.5, 1.03125};

    @Test
    void fromAStructureFile() {
        for (boolean ownPosition : new boolean[]{true, false}) {
            NbtCompound root = StructureCodec.write(empty(CURRENT));
            NbtList entities = new NbtList();
            entities.add(structureEntity("minecraft:painting", PAINTING, PAINTING_POS, ownPosition));
            entities.add(structureEntity("minecraft:item_frame", FRAME, FRAME_POS, ownPosition));
            root.put("entities", entities);
            assertInPlace(StructureCodec.read(root, LIMITS, new ArrayList<>()), ownPosition ? "con Pos" : "sin Pos");
        }
    }

    @Test
    void fromAnOldWorldEditSchematic() {
        for (int version = 1; version <= 2; version++) {
            NbtCompound root = new NbtCompound();
            root.putInt("Version", version);
            root.putInt("DataVersion", CURRENT);
            root.putShort("Width", (short) 4);
            root.putShort("Height", (short) 3);
            root.putShort("Length", (short) 2);
            root.putIntArray("Offset", WORLD);
            NbtCompound palette = new NbtCompound();
            palette.putInt("minecraft:air", 0);
            root.put("Palette", palette);
            root.putByteArray("BlockData", new byte[24]);
            NbtList entities = new NbtList();
            for (NbtCompound entity : List.of(worldEntity("minecraft:painting", PAINTING, PAINTING_POS),
                    worldEntity("minecraft:item_frame", FRAME, FRAME_POS))) {
                entity.putString("Id", entity.getString("id"));
                entity.remove("id");
                entities.add(entity);
            }
            root.put("Entities", entities);
            assertInPlace(SpongeCodec.read(root, LIMITS, new ArrayList<>()), "sponge." + version);
        }
    }

    /** Un {@code sponge.3} de otra versión de Minecraft se vuelve a escribir, con el origen en otro sitio. */
    @Test
    void fromAWorldEditSchematicThatIsConverted() {
        NbtCompound root = SpongeCodec.write(empty(CURRENT));
        NbtCompound body = root.getCompound("Schematic");
        body.getCompound("Metadata").getCompound("WorldEdit").putIntArray("Origin",
                new int[]{WORLD[0] - 10, WORLD[1], WORLD[2] + 5});
        body.putIntArray("Offset", new int[]{10, 0, -5});
        NbtList entities = new NbtList();
        entities.add(spongeEntity("minecraft:painting", PAINTING, PAINTING_POS));
        entities.add(spongeEntity("minecraft:item_frame", FRAME, FRAME_POS));
        body.put("Entities", entities);
        SchematicData data = SpongeCodec.read(root, LIMITS, new ArrayList<>());
        assertEquals(10, data.offsetX());
        assertInPlace(data, "sponge.3");
    }

    /** Litematica lo guarda desde la {@code Position} de la región, como la posición; las versiones viejas, del mundo. */
    @Test
    void fromALitematic() {
        for (boolean absolute : new boolean[]{false, true}) {
            NbtCompound region = LitematicCodecTest.region(new int[]{5, 0, 7}, new int[]{-4, 3, -2},
                    List.of("minecraft:air"), new int[24]);
            // La Position (5, 0, 7) con tamaño negativo es la esquina (3, 0, 1) de la caja.
            NbtList entities = region.getList("Entities", NbtElement.COMPOUND_TYPE);
            for (NbtCompound entity : List.of(worldEntity("minecraft:painting", PAINTING, PAINTING_POS),
                    worldEntity("minecraft:item_frame", FRAME, FRAME_POS))) {
                NbtList pos = entity.getList("Pos", NbtElement.DOUBLE_TYPE);
                entity.put("Pos", SchematicNbt.doubles(pos.getDouble(0) - WORLD[0] - 3, pos.getDouble(1) - WORLD[1],
                        pos.getDouble(2) - WORLD[2] - 1));
                if (!absolute) {
                    tile(entity, new int[]{entity.getInt("TileX") - WORLD[0] - 3, entity.getInt("TileY") - WORLD[1],
                            entity.getInt("TileZ") - WORLD[2] - 1});
                } else if (entity.getString("id").equals("minecraft:painting")) {
                    // Sin saber de dónde salía el bloque solo queda el de la posición: con un cuadro impar, el suyo.
                    entity.put("Pos", SchematicNbt.doubles(2.5 - 3, 1.5, 0.96875 - 1));
                }
                entities.add(entity);
            }
            assertInPlace(LitematicCodec.read(LitematicCodecTest.file(region), LIMITS, "", new ArrayList<>()),
                    absolute ? "del mundo" : "de la región");
        }
    }

    /** Lo que escribe KomaEdit se vuelve a leer en su sitio, y la estructura dice el bloque de verdad del cuadro. */
    @Test
    void throughEveryFormat() {
        for (SchematicFormat format : SchematicFormat.values()) {
            NbtCompound root = StructureCodec.write(empty(CURRENT));
            NbtList entities = new NbtList();
            entities.add(structureEntity("minecraft:painting", PAINTING, PAINTING_POS, true));
            entities.add(structureEntity("minecraft:item_frame", FRAME, FRAME_POS, true));
            root.put("entities", entities);
            SchematicData data = StructureCodec.read(root, LIMITS, new ArrayList<>());
            SchematicData moved = new SchematicData(data.sizeX(), data.sizeY(), data.sizeZ(), data.palette(),
                    data.blocks(), data.blockEntities(), data.entities(), data.dataVersion(), -7, 3, 11, data.info());
            assertInPlace(moved, "con el origen en otro sitio");
            byte[] file = SchematicIo.write(moved, format, "obra");
            assertInPlace(SchematicIo.read(file, LIMITS, "").data(), format.label());
            if (format == SchematicFormat.STRUCTURE) {
                NbtCompound painting = SchematicNbt.read(file, LIMITS).getList("entities", NbtElement.COMPOUND_TYPE)
                        .getCompound(0);
                assertArrayEquals(PAINTING, SchematicNbt.vector(painting, "blockPos"));
            }
        }
    }

    /** El bloque de cada una, medido como WorldEdit: desde la esquina {@code Origin + Offset} del portapapeles. */
    private static void assertInPlace(SchematicData data, String message) {
        NbtCompound body = SpongeCodec.write(data).getCompound("Schematic");
        int[] offset = body.getIntArray("Offset");
        int[] origin = body.getCompound("Metadata").getCompound("WorldEdit").getIntArray("Origin");
        NbtList entities = body.getList("Entities", NbtElement.COMPOUND_TYPE);
        assertEquals(2, entities.size(), message);
        int[][] expected = {PAINTING, FRAME};
        for (int index = 0; index < 2; index++) {
            NbtCompound written = entities.getCompound(index).getCompound("Data");
            int[] tile = {written.getInt("TileX") - origin[0] - offset[0],
                    written.getInt("TileY") - origin[1] - offset[1], written.getInt("TileZ") - origin[2] - offset[2]};
            assertArrayEquals(expected[index], tile, message + ": " + entities.getCompound(index).getString("Id"));
        }
    }

    private static SchematicData empty(int dataVersion) {
        return new SchematicData(4, 3, 2, List.of(SchematicData.AIR), new int[24], List.of(), List.of(), dataVersion,
                0, 0, 0, SchematicData.Info.EMPTY);
    }

    /** Como la guarda Minecraft: con su posición y su bloque del mundo. */
    private static NbtCompound worldEntity(String id, int[] tile, double[] pos) {
        NbtCompound entity = new NbtCompound();
        entity.putString("id", id);
        entity.put("Pos", SchematicNbt.doubles(pos[0] + WORLD[0], pos[1] + WORLD[1], pos[2] + WORLD[2]));
        tile(entity, new int[]{tile[0] + WORLD[0], tile[1] + WORLD[1], tile[2] + WORLD[2]});
        return entity;
    }

    private static void tile(NbtCompound entity, int[] tile) {
        entity.putInt("TileX", tile[0]);
        entity.putInt("TileY", tile[1]);
        entity.putInt("TileZ", tile[2]);
    }

    private static NbtCompound structureEntity(String id, int[] tile, double[] pos, boolean ownPosition) {
        NbtCompound entry = new NbtCompound();
        entry.put("pos", SchematicNbt.doubles(pos[0], pos[1], pos[2]));
        entry.put("blockPos", SchematicNbt.ints(tile[0], tile[1], tile[2]));
        NbtCompound nbt = worldEntity(id, tile, pos);
        if (!ownPosition) {
            nbt.remove("Pos");
        }
        entry.put("nbt", nbt);
        return entry;
    }

    private static NbtCompound spongeEntity(String id, int[] tile, double[] pos) {
        NbtCompound entry = new NbtCompound();
        entry.putString("Id", id);
        entry.put("Pos", SchematicNbt.doubles(pos[0], pos[1], pos[2]));
        NbtCompound data = worldEntity(id, tile, pos);
        data.remove("id");
        data.remove("Pos");
        entry.put("Data", data);
        return entry;
    }
}

package com.komainu.moxia.share;

import com.google.gson.JsonParser;
import com.komainu.moxia.blueprint.BlueprintLibrary;
import com.komainu.moxia.blueprint.BlueprintLimits;
import com.komainu.moxia.blueprint.BlueprintMeta;
import com.komainu.moxia.blueprint.BlueprintScope;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtDouble;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.nbt.NbtString;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Esquemas {@code sponge.3} montados a mano con lo que un paquete malicioso o de otro servidor podría traer: bloques
 * de mods que faltan, bloques de órdenes, carteles que ejecutan órdenes al pulsarlos, cofres con objetos con datos,
 * generadores de criaturas y entidades que no son de decorado.
 */
class SchematicSanitizerTest {
    @TempDir
    Path root;

    /** 3×2×2: piedra, escalera de un mod, bloque de órdenes, cofre, cartel, generador y aire. */
    static byte[] schematic() throws IOException {
        List<String> palette = List.of("minecraft:stone", "biomesoplenty:fir_stairs[facing=east,half=bottom]",
                "minecraft:command_block[conditional=false,facing=up]", "minecraft:chest[facing=north,type=single]",
                "minecraft:oak_sign[rotation=0]", "minecraft:spawner", "minecraft:air");
        int[] blocks = {0, 1, 2, 3, 4, 5, 6, 0, 0, 1, 6, 6};
        NbtCompound body = new NbtCompound();
        body.putInt("Version", 3);
        body.putInt("DataVersion", 3955);
        body.putShort("Width", (short) 3);
        body.putShort("Height", (short) 2);
        body.putShort("Length", (short) 2);
        body.putIntArray("Offset", new int[]{0, 0, 0});
        NbtCompound blockContainer = paletted(palette, blocks);
        NbtList entities = new NbtList();
        entities.add(blockEntity("minecraft:command_block", new int[]{2, 0, 0}, command()));
        entities.add(blockEntity("minecraft:chest", new int[]{0, 0, 1}, chest()));
        entities.add(blockEntity("minecraft:sign", new int[]{1, 0, 1}, sign()));
        entities.add(blockEntity("minecraft:mob_spawner", new int[]{2, 0, 1}, new NbtCompound()));
        entities.add(blockEntity("ironchests:iron_chest", new int[]{0, 1, 0}, new NbtCompound()));
        entities.add(blockEntity("minecraft:chest", new int[]{9, 9, 9}, new NbtCompound()));
        blockContainer.put("BlockEntities", entities);
        body.put("Blocks", blockContainer);
        body.put("Biomes", paletted(List.of("minecraft:plains", "mod:strange_woods"),
                new int[]{0, 1, 0, 1, 0, 1, 0, 1, 0, 1, 0, 1}));
        NbtList mobs = new NbtList();
        mobs.add(entity("minecraft:painting", new NbtCompound()));
        NbtCompound frame = new NbtCompound();
        frame.put("Item", item("minecraft:written_book", true));
        frame.put("Tags", new NbtList());
        frame.put("Passengers", new NbtList());
        mobs.add(entity("minecraft:item_frame", frame));
        mobs.add(entity("minecraft:command_block_minecart", new NbtCompound()));
        mobs.add(entity("minecraft:villager", new NbtCompound()));
        body.put("Entities", mobs);
        NbtCompound root = new NbtCompound();
        root.put("Schematic", body);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        NbtIo.writeCompressed(root, output);
        return output.toByteArray();
    }

    private static NbtCompound paletted(List<String> keys, int[] values) {
        NbtCompound palette = new NbtCompound();
        for (int index = 0; index < keys.size(); index++) {
            palette.putInt(keys.get(index), index);
        }
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        for (int value : values) {
            data.write(value);
        }
        NbtCompound container = new NbtCompound();
        container.put("Palette", palette);
        container.putByteArray("Data", data.toByteArray());
        return container;
    }

    private static NbtCompound blockEntity(String id, int[] pos, NbtCompound data) {
        NbtCompound entry = new NbtCompound();
        entry.putString("Id", id);
        entry.putIntArray("Pos", pos);
        entry.put("Data", data);
        return entry;
    }

    private static NbtCompound entity(String id, NbtCompound data) {
        NbtCompound entry = new NbtCompound();
        entry.putString("Id", id);
        NbtList pos = new NbtList();
        pos.add(NbtDouble.of(0.5));
        pos.add(NbtDouble.of(1.0));
        pos.add(NbtDouble.of(0.5));
        entry.put("Pos", pos);
        entry.put("Data", data);
        return entry;
    }

    private static NbtCompound command() {
        NbtCompound data = new NbtCompound();
        data.putString("Command", "op Atacante");
        data.putByte("auto", (byte) 1);
        return data;
    }

    private static NbtCompound chest() {
        NbtCompound data = new NbtCompound();
        data.putString("LootTable", "minecraft:chests/end_city_treasure");
        data.putString("CustomName", "{\"text\":\"Tesoro\",\"color\":\"gold\",\"clickEvent\":{\"action\":"
                + "\"run_command\",\"value\":\"/op Atacante\"}}");
        NbtList items = new NbtList();
        items.add(item("minecraft:diamond_sword", true));
        items.add(item("minecraft:command_block", false));
        items.add(item("minecraft:bread", false));
        data.put("Items", items);
        return data;
    }

    private static NbtCompound item(String id, boolean components) {
        NbtCompound item = new NbtCompound();
        item.putString("id", id);
        item.putInt("count", 1);
        item.putByte("Slot", (byte) 0);
        if (components) {
            NbtCompound parts = new NbtCompound();
            parts.putString("minecraft:custom_name", "{\"text\":\"Excalibur\"}");
            parts.put("minecraft:enchantments", new NbtCompound());
            item.put("components", parts);
        }
        return item;
    }

    private static NbtCompound sign() {
        NbtCompound front = new NbtCompound();
        NbtList messages = new NbtList();
        messages.add(NbtString.of("{\"text\":\"Pulsa\",\"color\":\"red\",\"clickEvent\":{\"action\":\"run_command\","
                + "\"value\":\"/op Atacante\"}}"));
        messages.add(NbtString.of("{\"selector\":\"@a\"}"));
        messages.add(NbtString.of("{\"nbt\":\"Inventory\",\"entity\":\"@p\"}"));
        messages.add(NbtString.of("\"normal\""));
        front.put("messages", messages);
        NbtCompound data = new NbtCompound();
        data.put("front_text", front);
        return data;
    }

    private static NbtCompound read(byte[] data) throws IOException {
        return NbtIo.readCompressed(new ByteArrayInputStream(data), NbtSizeTracker.ofUnlimitedBytes())
                .getCompound("Schematic");
    }

    /** Los bloques en orden de los datos, con la paleta ya resuelta. */
    private static List<String> blocks(NbtCompound container) {
        NbtCompound palette = container.getCompound("Palette");
        Map<Integer, String> byIndex = new LinkedHashMap<>();
        palette.getKeys().forEach(key -> byIndex.put(palette.getInt(key), key));
        List<String> result = new ArrayList<>();
        byte[] data = container.getByteArray("Data");
        for (int position = 0; position < data.length; ) {
            int value = 0;
            int shift = 0;
            int read;
            do {
                read = data[position++];
                value |= (read & 0x7F) << shift;
                shift += 7;
            } while ((read & 0x80) != 0);
            result.add(byIndex.get(value));
        }
        return result;
    }

    @Test
    void sanitizesEverythingThatCouldDoSomething() throws IOException {
        ShareCheck check = ShareFixtures.check();
        check.begin();
        SchematicSanitizer.Result result = SchematicSanitizer.sanitize(schematic(), check, Long.MAX_VALUE);
        assertEquals(3, result.sizeX());
        assertEquals(2, result.sizeY());
        assertEquals(2, result.sizeZ());
        NbtCompound body = read(result.data());
        List<String> blocks = blocks(body.getCompound("Blocks"));
        assertEquals("minecraft:stone", blocks.get(0));
        assertEquals("minecraft:oak_stairs[facing=east,half=bottom]", blocks.get(1));
        assertEquals("minecraft:air", blocks.get(2), "el bloque de órdenes pasa a aire");
        assertEquals("minecraft:air", blocks.get(6));
        // El aire del bloque de órdenes y el de antes se juntan en una sola entrada de la paleta.
        assertEquals(6, body.getCompound("Blocks").getCompound("Palette").getSize());
        assertEquals(8, result.blocks(), "bloques que no son aire");

        NbtList entities = body.getCompound("Blocks").getList("BlockEntities", NbtElement.COMPOUND_TYPE);
        List<String> kept = new ArrayList<>();
        for (int index = 0; index < entities.size(); index++) {
            kept.add(entities.getCompound(index).getString("Id"));
        }
        assertEquals(List.of("minecraft:chest", "minecraft:sign"), kept);

        NbtCompound chest = entities.getCompound(0).getCompound("Data");
        assertFalse(chest.contains("LootTable"));
        assertFalse(chest.getString("CustomName").contains("clickEvent"));
        assertTrue(chest.getString("CustomName").contains("Tesoro"));
        NbtList items = chest.getList("Items", NbtElement.COMPOUND_TYPE);
        assertEquals(2, items.size(), "el bloque de órdenes no entra en el cofre");
        assertEquals("minecraft:diamond_sword", items.getCompound(0).getString("id"));
        assertFalse(items.getCompound(0).contains("components"));

        NbtList messages = entities.getCompound(1).getCompound("Data").getCompound("front_text")
                .getList("messages", NbtElement.STRING_TYPE);
        String first = messages.getString(0);
        assertFalse(first.contains("clickEvent"), first);
        assertEquals("red", JsonParser.parseString(first).getAsJsonObject().get("color").getAsString());
        assertFalse(messages.getString(1).contains("selector"), messages.getString(1));
        assertFalse(messages.getString(2).contains("nbt"), messages.getString(2));
        assertEquals("\"normal\"", messages.getString(3));

        NbtList mobs = body.getList("Entities", NbtElement.COMPOUND_TYPE);
        assertEquals(2, mobs.size(), "solo el cuadro y el marco");
        NbtCompound frame = mobs.getCompound(1).getCompound("Data");
        assertFalse(frame.contains("Tags"));
        assertFalse(frame.contains("Passengers"));
        assertFalse(frame.getCompound("Item").contains("components"));

        List<String> biomes = blocks(body.getCompound("Biomes"));
        assertTrue(biomes.stream().allMatch("minecraft:plains"::equals), biomes.toString());

        String warnings = String.join(" | ", check.warnings());
        assertTrue(warnings.contains("biomesoplenty:fir_stairs → oak_stairs"), warnings);
        assertTrue(warnings.contains("vacíos"), warnings);
        assertTrue(warnings.contains("entidades quitadas"), warnings);
        assertTrue(warnings.contains("llanura"), warnings);

        // Saneado otra vez queda igual.
        ShareCheck again = ShareFixtures.check();
        again.begin();
        assertEquals(result.blocks(), SchematicSanitizer.sanitize(result.data(), again, Long.MAX_VALUE).blocks());
    }

    /** 2×1×1 con la paleta, los bloques y los datos de bloque que se le den. */
    private static byte[] tiny(List<String> palette, int[] blocks, NbtList blockEntities) throws IOException {
        NbtCompound body = new NbtCompound();
        body.putInt("Version", 3);
        body.putInt("DataVersion", 3955);
        body.putShort("Width", (short) 2);
        body.putShort("Height", (short) 1);
        body.putShort("Length", (short) 1);
        body.putIntArray("Offset", new int[]{0, 0, 0});
        NbtCompound container = paletted(palette, blocks);
        container.put("BlockEntities", blockEntities);
        body.put("Blocks", container);
        NbtCompound root = new NbtCompound();
        root.put("Schematic", body);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        NbtIo.writeCompressed(root, output);
        return output.toByteArray();
    }

    /**
     * Sin {@code count}, Minecraft lee una unidad: el objeto existe igual. Antes el saneado no lo veía como objeto y
     * dejaba sus componentes (un libro con una orden al pulsar) y los objetos prohibidos.
     */
    @Test
    void itemsWithoutACountAreStillCleaned() throws IOException {
        NbtCompound book = new NbtCompound();
        book.putByte("Slot", (byte) 0);
        book.putString("id", "minecraft:written_book");
        NbtCompound content = new NbtCompound();
        NbtList pages = new NbtList();
        NbtCompound page = new NbtCompound();
        page.putString("raw", "{\"text\":\"x\",\"clickEvent\":{\"action\":\"run_command\",\"value\":\"/op a\"}}");
        pages.add(page);
        content.put("pages", pages);
        NbtCompound components = new NbtCompound();
        components.put("minecraft:written_book_content", content);
        book.put("components", components);
        NbtCompound order = new NbtCompound();
        order.putString("id", "minecraft:command_block");
        NbtCompound sword = new NbtCompound();
        sword.putString("id", "minecraft:diamond_sword");
        sword.put("components", new NbtCompound());
        NbtList items = new NbtList();
        items.add(book);
        items.add(order);
        NbtCompound chest = new NbtCompound();
        chest.put("Items", items);
        NbtCompound lectern = new NbtCompound();
        lectern.put("Book", sword);
        NbtList entities = new NbtList();
        entities.add(blockEntity("minecraft:chest", new int[]{0, 0, 0}, chest));
        // Un objeto suelto en un compuesto (como el libro de un atril), no en una lista.
        entities.add(blockEntity("minecraft:chest", new int[]{1, 0, 0}, lectern));
        ShareCheck check = ShareFixtures.check();
        check.begin();
        NbtCompound body = read(SchematicSanitizer.sanitize(tiny(List.of("minecraft:chest[facing=north,type=single]"),
                new int[]{0, 0}, entities), check, Long.MAX_VALUE).data());
        NbtList kept = body.getCompound("Blocks").getList("BlockEntities", NbtElement.COMPOUND_TYPE);
        NbtList cleanedItems = kept.getCompound(0).getCompound("Data").getList("Items", NbtElement.COMPOUND_TYPE);
        assertEquals(1, cleanedItems.size(), "el bloque de órdenes sin cantidad tampoco entra: " + cleanedItems);
        assertEquals("minecraft:written_book", cleanedItems.getCompound(0).getString("id"));
        assertFalse(cleanedItems.getCompound(0).contains("components"), cleanedItems.toString());
        assertEquals(2, kept.size());
        NbtCompound single = kept.getCompound(1).getCompound("Data").getCompound("Book");
        assertEquals("minecraft:diamond_sword", single.getString("id"));
        assertFalse(single.contains("components"), single.toString());
    }

    /**
     * Una paleta en la que nada se junta (sin aire, el bloque de órdenes pasa a aire y queda solo): antes la nueva no
     * se escribía y llegaba la de origen, con el bloque de órdenes dentro.
     */
    @Test
    void aSubstitutedPaletteIsWrittenEvenIfNothingMerges() throws IOException {
        ShareCheck check = ShareFixtures.check();
        check.begin();
        NbtCompound body = read(SchematicSanitizer.sanitize(tiny(List.of(
                "minecraft:command_block[conditional=false,facing=up]", "minecraft:stone"), new int[]{0, 1},
                new NbtList()), check, Long.MAX_VALUE).data());
        List<String> blocks = blocks(body.getCompound("Blocks"));
        assertEquals(List.of("minecraft:air", "minecraft:stone"), blocks);
        assertFalse(body.getCompound("Blocks").getCompound("Palette").getKeys().stream()
                .anyMatch(key -> key.contains("command_block")));
        NbtCompound modded = read(SchematicSanitizer.sanitize(tiny(List.of(
                "biomesoplenty:fir_stairs[facing=east,half=bottom]", "minecraft:stone"), new int[]{0, 1},
                new NbtList()), check, Long.MAX_VALUE).data());
        assertEquals(List.of("minecraft:oak_stairs[facing=east,half=bottom]", "minecraft:stone"),
                blocks(modded.getCompound("Blocks")));
    }

    @Test
    void brokenOrHugeSchematicsAreRefused() throws IOException {
        ShareCheck check = ShareFixtures.check();
        check.begin();
        ShareCodecTest.assertMessage("dañado", () -> SchematicSanitizer.sanitize(new byte[]{1, 2, 3}, check,
                Long.MAX_VALUE));
        ShareCodecTest.assertMessage("máximo", () -> SchematicSanitizer.sanitize(schematic(), check, 5));
        // Una bomba: un arreglo de ceros que se comprime en nada y descomprimido pasa del límite.
        NbtCompound body = new NbtCompound();
        body.putInt("Version", 3);
        body.putByteArray("Junk", new byte[8 * 1024 * 1024]);
        NbtCompound root = new NbtCompound();
        root.put("Schematic", body);
        ByteArrayOutputStream bomb = new ByteArrayOutputStream();
        NbtIo.writeCompressed(root, bomb);
        assertTrue(bomb.size() < 64 * 1024);
        ShareCheck small = new ShareCheck(ShareFixtures.catalog(), new ShareLimits(32_000, 1024 * 1024,
                16L * 1024 * 1024, 64, 1024 * 1024, 30, 60, true));
        ShareCodecTest.assertMessage("demasiado grande", () -> SchematicSanitizer.sanitize(bomb.toByteArray(), small,
                Long.MAX_VALUE));
        // Datos que apuntan fuera de la paleta o que no cuadran con el tamaño.
        ShareCodecTest.assertMessage("paleta", () -> SchematicSanitizer.sanitize(withData(new int[]{0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 99}), check, Long.MAX_VALUE));
        ShareCodecTest.assertMessage("faltan", () -> SchematicSanitizer.sanitize(withData(new int[]{0, 0, 0}), check,
                Long.MAX_VALUE));
    }

    private static byte[] withData(int[] values) throws IOException {
        NbtCompound root = NbtIo.readCompressed(new ByteArrayInputStream(schematic()),
                NbtSizeTracker.ofUnlimitedBytes());
        NbtCompound blocks = root.getCompound("Schematic").getCompound("Blocks");
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        for (int value : values) {
            data.write(value);
        }
        blocks.putByteArray("Data", data.toByteArray());
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        NbtIo.writeCompressed(root, output);
        return output.toByteArray();
    }

    @Test
    void blueprintsTravelWithoutTheirDangerousParts() throws IOException {
        ShareTarget alice = ShareFixtures.player(ShareFixtures.ALICE, "Alicia");
        ShareTarget bruno = ShareFixtures.player(ShareFixtures.BRUNO, "Bruno");
        BlueprintLibrary library = new BlueprintLibrary(root.resolve("blueprints"));
        library.save(new BlueprintMeta("torre", BlueprintScope.PLAYER, alice.id(), "Alicia", 1L, 1L, 3, 2, 2, 7,
                List.of("medieval", "torre"), "", "sponge.3", "", 0L), schematic(), new byte[0],
                BlueprintLimits.DEFAULT, false);
        List<BlueprintKind.Imported> saved = new ArrayList<>();
        ShareKinds.Registry kinds = new ShareKinds.Registry();
        kinds.register(new BlueprintKind(() -> library, (target, blueprint, replace) -> {
            saved.add(blueprint);
            return "se guardó";
        }));
        SharePack pack = new ShareExport(List.of("plano:torre"), "", true).build(alice, kinds::find, "test", 1L,
                ShareLimits.DEFAULT);
        SharePack received = ShareCodec.fromFile(ShareCodec.toFile(pack), ShareLimits.DEFAULT);
        ShareImport plan = ShareImport.prepare(received, bruno, kinds::find, ShareFixtures.check());
        assertEquals(ShareImport.Status.NEW, plan.entries().getFirst().status(), plan.entries().toString());
        plan.apply(bruno, ShareImport.Policy.RENAME);
        BlueprintKind.Imported imported = saved.getFirst();
        assertEquals("torre", imported.name());
        assertEquals("Alicia", imported.author());
        assertEquals(List.of("medieval", "torre"), imported.tags());
        assertEquals(8, imported.blocks());
        NbtCompound body = read(imported.schematic());
        assertFalse(blocks(body.getCompound("Blocks")).stream().anyMatch(block -> block.contains("command")));

        // Sin el permiso de guardar planos no entra.
        ShareTarget noBlueprints = ShareFixtures.player(ShareFixtures.BRUNO, "Bruno", "komaedit.blueprint.save");
        assertEquals(ShareImport.Status.DENIED, ShareImport.prepare(received, noBlueprints, kinds::find,
                ShareFixtures.check()).entries().getFirst().status());
    }

    /**
     * El esquema dice de cada dato qué tipo es ({@code Id}) y Minecraft no le hace caso: lee los datos con el bloque
     * que hay. Un cartel declarado como cofre conservaba la orden de sus clics, y un generador, su criatura.
     */
    @Test
    void dataThatDoesNotBelongToItsBlockIsDropped() throws IOException {
        NbtCompound spawner = new NbtCompound();
        spawner.put("SpawnData", new NbtCompound());
        NbtList entities = new NbtList();
        entities.add(blockEntity("minecraft:chest", new int[]{0, 0, 0}, sign()));
        entities.add(blockEntity("minecraft:chest", new int[]{1, 0, 0}, spawner));
        ShareCheck check = ShareFixtures.check();
        check.begin();
        NbtCompound body = read(SchematicSanitizer.sanitize(tiny(List.of("minecraft:oak_sign[rotation=0]",
                "minecraft:spawner"), new int[]{0, 1}, entities), check, Long.MAX_VALUE).data());
        NbtList kept = body.getCompound("Blocks").getList("BlockEntities", NbtElement.COMPOUND_TYPE);
        assertEquals(0, kept.size(), kept.toString());
        assertTrue(String.join(" | ", check.warnings()).contains("vacíos"), check.warnings().toString());
    }

    /** Cada bloque con datos de los que se quedan, con el tipo que le pone Minecraft (y nada que se le parezca). */
    @Test
    void everyKeptTypeKnowsItsBlocks() {
        for (String[] pair : new String[][]{
                {"minecraft:sign", "minecraft:oak_sign[rotation=0]"}, {"minecraft:sign", "minecraft:oak_wall_sign"},
                {"minecraft:hanging_sign", "minecraft:oak_hanging_sign"},
                {"minecraft:hanging_sign", "minecraft:cherry_wall_hanging_sign[facing=north]"},
                {"minecraft:chest", "minecraft:chest[type=left]"},
                {"minecraft:trapped_chest", "minecraft:trapped_chest"},
                {"minecraft:shulker_box", "minecraft:shulker_box"},
                {"minecraft:shulker_box", "minecraft:lime_shulker_box[facing=up]"},
                {"minecraft:campfire", "minecraft:soul_campfire[lit=true]"},
                {"minecraft:brushable_block", "minecraft:suspicious_gravel[dusted=0]"},
                {"minecraft:banner", "minecraft:red_wall_banner[facing=east]"},
                {"minecraft:skull", "minecraft:player_head[rotation=3]"},
                {"minecraft:skull", "minecraft:wither_skeleton_wall_skull"},
                {"minecraft:bed", "minecraft:blue_bed[part=head]"}, {"minecraft:beehive", "minecraft:bee_nest"},
                {"minecraft:piston", "minecraft:moving_piston"}, {"minecraft:crafter", "minecraft:crafter"}}) {
            assertTrue(SchematicSanitizer.belongs(pair[0], pair[1]), pair[0] + " en " + pair[1]);
        }
        for (String[] pair : new String[][]{
                {"minecraft:chest", "minecraft:oak_sign"}, {"minecraft:sign", "minecraft:oak_hanging_sign"},
                {"minecraft:hanging_sign", "minecraft:oak_sign"}, {"minecraft:chest", "minecraft:trapped_chest"},
                {"minecraft:chest", "minecraft:spawner"}, {"minecraft:skull", "minecraft:piston_head"},
                {"minecraft:chest", "minecraft:air"}, {"minecraft:bed", "minecraft:bedrock"}}) {
            assertFalse(SchematicSanitizer.belongs(pair[0], pair[1]), pair[0] + " en " + pair[1]);
        }
    }

    /** Las posiciones van en el orden de Sponge (X, luego Z, luego Y) aunque la paleta pase de 127 bloques. */
    @Test
    void dataIsCheckedAgainstTheBlockAtItsOwnPosition() throws IOException {
        ShareCheck check = ShareFixtures.check();
        check.begin();
        NbtCompound body = read(SchematicSanitizer.sanitize(schematic(), check, Long.MAX_VALUE).data());
        NbtList kept = body.getCompound("Blocks").getList("BlockEntities", NbtElement.COMPOUND_TYPE);
        assertEquals(List.of(0, 0, 1), java.util.Arrays.stream(kept.getCompound(0).getIntArray("Pos")).boxed().toList());
        assertEquals("minecraft:chest", kept.getCompound(0).getString("Id"));
        assertEquals("minecraft:sign", kept.getCompound(1).getString("Id"));
    }
}

package com.komainu.moxia.display;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** La foto con la que se deshace: tiene que decir también lo que Minecraft calla (sin etiquetas, montado en otro). */
class DisplayStateTest {
    private static final UUID BASE = new UUID(0, 1);
    private static final UUID TOP = new UUID(0, 2);

    private static NbtCompound display(UUID id) {
        NbtCompound data = new NbtCompound();
        data.putString("id", "minecraft:block_display");
        data.putUuid("UUID", id);
        return data;
    }

    @Test
    void aDisplayWithoutTagsSaysSo() {
        NbtCompound state = DisplayState.complete(display(BASE), null, 1, 2, 3);
        assertTrue(state.contains("Tags", NbtElement.LIST_TYPE),
                "Entity.readNbt solo quita las etiquetas de antes si la foto lleva Tags");
        assertTrue(state.getList("Tags", NbtElement.STRING_TYPE).isEmpty());
        assertFalse(state.contains("Pos"), "suelto, la posición es la que escribe Minecraft");

        NbtCompound tagged = display(BASE);
        NbtList tags = new NbtList();
        tags.add(NbtString.of("grupo"));
        tagged.put("Tags", tags);
        assertEquals("grupo", DisplayState.complete(tagged, null, 1, 2, 3)
                .getList("Tags", NbtElement.STRING_TYPE).getString(0));
    }

    @Test
    void aRidingDisplayRemembersWhereAndOnWhat() {
        NbtCompound state = DisplayState.complete(display(TOP), BASE, 1.5, 70.25, -3);
        assertEquals(Optional.of(BASE), DisplayState.vehicle(state));
        NbtList pos = state.getList("Pos", NbtElement.DOUBLE_TYPE);
        assertEquals(List.of(1.5, 70.25, -3.0), List.of(pos.getDouble(0), pos.getDouble(1), pos.getDouble(2)));
        NbtCompound copy = DisplayState.loose(state);
        assertEquals(Optional.empty(), DisplayState.vehicle(copy), "la copia va suelta");
        assertFalse(copy.containsUuid("UUID"));
        assertEquals(Optional.of(BASE), DisplayState.vehicle(state), "sin tocar la foto");
    }

    /** Borrar una pila de displays (uno montado en otro) y deshacer: vuelven montados, en cualquier orden. */
    @Test
    void aStackComesBackMountedInAnyOrder() {
        NbtCompound top = DisplayState.complete(display(TOP), BASE, 0, 1, 0);
        NbtCompound base = DisplayState.complete(display(BASE), null, 0, 0, 0);
        for (List<UUID> order : List.of(List.of(BASE, TOP), List.of(TOP, BASE))) {
            DisplayState.Mounts mounts = new DisplayState.Mounts();
            order.forEach(id -> mounts.spawned(id, id.equals(TOP) ? top : base));
            assertEquals(Map.of(TOP, BASE), settled(mounts));
        }
    }

    /** Borrar solo el de debajo deja al de encima suelto en el mundo; al deshacer vuelve a montar. */
    @Test
    void theOneBelowGetsItsRidersBack() {
        NbtCompound base = display(BASE);
        NbtList passengers = new NbtList();
        passengers.add(display(TOP));
        base.put("Passengers", passengers);
        DisplayState.Mounts mounts = new DisplayState.Mounts();
        mounts.spawned(BASE, DisplayState.complete(base, null, 0, 0, 0));
        assertEquals(Map.of(TOP, BASE), settled(mounts));
    }

    private static Map<UUID, UUID> settled(DisplayState.Mounts mounts) {
        Map<UUID, UUID> result = new LinkedHashMap<>();
        mounts.settle(result::put);
        return result;
    }
}

package com.komainu.moxia.display;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtDouble;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * La foto de un display para el historial: su NBT con lo que Minecraft no escribe, para que al ponerla quede igual.
 * Un display sin etiquetas no lleva la clave {@code Tags}, y al leerlo se quedan las que tuviera (deshacer «Agrupar»
 * no quitaba el grupo); y uno montado en otra entidad no dice en cuál va.
 */
final class DisplayState {
    /** La entidad en la que va montado. */
    private static final String VEHICLE = "komaedit:vehicle";

    private DisplayState() {
    }

    /** Completa el NBT de un display; {@code vehicle}, en qué entidad va montado, o {@code null}. */
    static NbtCompound complete(NbtCompound data, UUID vehicle, double x, double y, double z) {
        if (!data.contains("Tags", NbtElement.LIST_TYPE)) {
            data.put("Tags", new NbtList());
        }
        if (vehicle != null) {
            data.putUuid(VEHICLE, vehicle);
            // Montado, Minecraft escribe la posición del de debajo.
            NbtList position = new NbtList();
            for (double value : new double[]{x, y, z}) {
                position.add(NbtDouble.of(value));
            }
            data.put("Pos", position);
        }
        return data;
    }

    /** La foto para una copia: suelta y con otro UUID. */
    static NbtCompound loose(NbtCompound state) {
        NbtCompound data = state.copy();
        data.remove("UUID");
        data.remove(VEHICLE);
        return data;
    }

    static Optional<UUID> vehicle(NbtCompound state) {
        return state.containsUuid(VEHICLE) ? Optional.of(state.getUuid(VEHICLE)) : Optional.empty();
    }

    /** Las entidades que iban montadas en él. */
    static List<UUID> riders(NbtCompound state) {
        List<UUID> riders = new ArrayList<>();
        for (NbtElement element : state.getList("Passengers", NbtElement.COMPOUND_TYPE)) {
            if (element instanceof NbtCompound rider && rider.containsUuid("UUID")) {
                riders.add(rider.getUuid("UUID"));
            }
        }
        return riders;
    }

    /**
     * Quién vuelve a montar en quién al deshacer. Se hace al final, con todos ya en el mundo: el que va encima puede
     * volver antes que el de debajo.
     */
    static final class Mounts {
        private final Map<UUID, UUID> vehicles = new LinkedHashMap<>();

        /** Volvió al mundo con esa foto. */
        void spawned(UUID id, NbtCompound state) {
            vehicle(state).ifPresent(vehicle -> vehicles.put(id, vehicle));
            riders(state).forEach(rider -> vehicles.put(rider, id));
        }

        /** @param mount recibe el que va encima y el de debajo */
        void settle(BiConsumer<UUID, UUID> mount) {
            vehicles.forEach(mount);
            vehicles.clear();
        }
    }
}

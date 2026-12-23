package com.komainu.moxia.region;

import com.komainu.moxia.edit.BatchEditService;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.Region;
import net.minecraft.server.world.ServerWorld;

import java.util.List;

/**
 * Una operación sobre la selección. Se ejecuta en un worker sobre una foto inmutable: no puede tocar el mundo,
 * solo leer {@link RegionSnapshot} y escribir en {@link RegionEdits}. Dentro de bucles largos conviene llamar a
 * {@link RegionEdits#checkCancelled()}.
 */
@FunctionalInterface
public interface RegionOperation {
    void apply(RegionSnapshot snapshot, RegionEdits edits);

    /** Si la operación necesita los niveles de luz en la foto; leerlos hace la captura algo más lenta. */
    default boolean needsLight() {
        return false;
    }

    /**
     * Bloques que cambian por sus datos y no por su estado (la cera de un cartel): no salen en la foto, así que se
     * buscan en el hilo del servidor antes de calcular y van en el mismo plan que lo demás.
     *
     * @param positions dónde están
     * @param pattern   el bloque con sus datos nuevos; se pide al enseñarlo y otra vez al escribirlo, en el hilo del
     *                  servidor
     */
    record DataChanges(List<BlockVector3> positions, BatchEditService.PositionPattern pattern) {
        public static final DataChanges NONE = new DataChanges(List.of(), null);
    }

    default DataChanges dataChanges(ServerWorld world, Region selection) {
        return DataChanges.NONE;
    }
}

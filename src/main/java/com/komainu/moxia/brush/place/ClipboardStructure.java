package com.komainu.moxia.brush.place;

import com.komainu.moxia.edit.BlockBounds;
import com.komainu.moxia.progress.ProgressLine;
import com.komainu.moxia.worldedit.WorldEditService;
import com.sk89q.worldedit.EmptyClipboardException;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.Region;
import com.sk89q.worldedit.world.block.BlockState;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Estructura {@code Clipboard} ({@code Cl}): el portapapeles de WorldEdit ({@code //copy}).
 *
 * <ul>
 *     <li>{@code Origin}/{@code O}: {@code INHERENT} (I, el punto desde el que se copió) o {@code CENTER} (C, el
 *     centro de la copia).</li>
 *     <li>{@code Rotation}/{@code R}: giro previo alrededor del «arriba», en múltiplos de 90°.</li>
 *     <li>{@code PasteMethod}/{@code PM}: solo {@code FAST}; el remuestreo suave llegará con los giros libres.</li>
 * </ul>
 */
public record ClipboardStructure(boolean center, int quarterTurns) implements StructureSource {
    public static final int MAX_BLOCKS = 1_000_000;

    public static ClipboardStructure parse(StructureSpec spec) {
        String origin = spec.option("origin", "o");
        boolean center = false;
        if (origin != null) {
            center = switch (origin.toLowerCase(Locale.ROOT)) {
                case "inherent", "i" -> false;
                case "center", "c", "centro" -> true;
                default -> throw new IllegalArgumentException("Origen desconocido: " + origin + " (INHERENT o CENTER)");
            };
        }
        String method = spec.option("pastemethod", "pm");
        if (method != null && !method.equalsIgnoreCase("fast")) {
            throw new IllegalArgumentException("De momento el pincel solo pega con PasteMethod:FAST");
        }
        return new ClipboardStructure(center, rotation(spec.option("rotation", "r")));
    }

    static int rotation(String value) {
        if (value == null) {
            return 0;
        }
        try {
            int degrees = (int) Math.round(Double.parseDouble(value));
            if (Math.floorMod(degrees, 90) != 0) {
                throw new IllegalArgumentException("El giro va en múltiplos de 90°: " + value);
            }
            return Math.floorMod(degrees / 90, 4);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Giro inválido: " + value);
        }
    }

    @Override
    public String describe() {
        return "portapapeles";
    }

    private static void tooBig(long volume) {
        if (volume > MAX_BLOCKS) {
            throw new IllegalArgumentException("El portapapeles es demasiado grande para el pincel ("
                    + ProgressLine.group(volume) + " bloques; máximo " + MAX_BLOCKS + ")");
        }
    }

    @Override
    public PlacementTemplate prepare(ServerPlayerEntity player, long seed) {
        Clipboard clipboard;
        try {
            // El tamaño, antes de aplicar el //rotate pendiente (que copia el portapapeles entero): en cada clic.
            clipboard = WorldEditService.clipboard(player, volume -> tooBig(volume));
        } catch (EmptyClipboardException exception) {
            throw new IllegalArgumentException("El portapapeles está vacío: copia algo con //copy");
        }
        return template(clipboard, center);
    }

    /** Los bloques del portapapeles, desde su origen o desde su centro. */
    static PlacementTemplate template(Clipboard clipboard, boolean center) {
        Region region = clipboard.getRegion();
        long volume = region.getVolume();
        tooBig(volume);
        BlockVector3 origin = center
                ? BlockBounds.middle(region.getMinimumPoint(), region.getMaximumPoint())
                : clipboard.getOrigin();
        // El volumen de una esfera o un polígono es el de su fórmula: al recorrerlos salen algunos bloques más.
        int expected = (int) volume;
        IntArrayList xs = new IntArrayList(expected);
        IntArrayList ys = new IntArrayList(expected);
        IntArrayList zs = new IntArrayList(expected);
        List<BlockState> states = new ArrayList<>(expected);
        for (BlockVector3 position : region) {
            BlockVector3 local = position.subtract(origin);
            xs.add(local.x());
            ys.add(local.y());
            zs.add(local.z());
            states.add(clipboard.getBlock(position));
        }
        return new Snapshot(xs, ys, zs, states);
    }

    private record Snapshot(IntArrayList xs, IntArrayList ys, IntArrayList zs, List<BlockState> states)
            implements PlacementTemplate {
        @Override
        public int size() {
            return states.size();
        }

        @Override
        public void forEach(Visitor visitor) {
            for (int index = 0; index < states.size(); index++) {
                visitor.accept(xs.getInt(index), ys.getInt(index), zs.getInt(index), states.get(index));
            }
        }
    }
}

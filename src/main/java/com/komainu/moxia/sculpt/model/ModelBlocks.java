package com.komainu.moxia.sculpt.model;

import com.komainu.moxia.edit.PackedBlockPlan;
import com.komainu.moxia.progress.ProgressLine;
import com.komainu.moxia.sculpt.WorldSnapshot;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.world.block.BlockState;
import com.sk89q.worldedit.world.block.BlockType;
import com.sk89q.worldedit.world.block.BlockTypes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * La foto de una pasada de modelado traducida a una {@link ModelGrid} y de vuelta a un plan: los estados de la foto
 * con masa, los de la paleta y, si hace falta, el patrón, cada uno con su número.
 */
final class ModelBlocks {
    static final BlockState AIR = Objects.requireNonNull(BlockTypes.AIR).getDefaultState();
    /** Lo que se cubre al enterrarse: la hierba tapada pasa a tierra; el nilio, a netherrack. */
    private static final Map<String, String> BURIED = Map.of(
            "minecraft:grass_block", "minecraft:dirt",
            "minecraft:mycelium", "minecraft:dirt",
            "minecraft:podzol", "minecraft:dirt",
            "minecraft:dirt_path", "minecraft:dirt",
            "minecraft:farmland", "minecraft:dirt",
            "minecraft:crimson_nylium", "minecraft:netherrack",
            "minecraft:warped_nylium", "minecraft:netherrack");

    private final List<BlockState> states = new ArrayList<>(List.of(AIR));
    private final IdentityHashMap<BlockState, Integer> ids = new IdentityHashMap<>();
    private int patternId = -1;
    private ModelGrid grid;

    private ModelBlocks() {
    }

    /** La foto entera como rejilla, con la máscara ya evaluada. */
    static ModelBlocks read(WorldSnapshot snapshot, ModelOperation.CellMask mask, Runnable checkCancelled) {
        BlockVector3 minimum = snapshot.minimum();
        BlockVector3 maximum = snapshot.maximum();
        return read(snapshot, mask, new int[]{minimum.x(), minimum.y(), minimum.z(), maximum.x(), maximum.y(),
                maximum.z()}, checkCancelled);
    }

    /** Solo la parte de la foto que cae en la caja {@code {x, y, z, x, y, z}} (esquinas incluidas). */
    static ModelBlocks read(WorldSnapshot snapshot, ModelOperation.CellMask mask, int[] box,
                            Runnable checkCancelled) {
        mask.bind(snapshot);
        ModelBlocks blocks = new ModelBlocks();
        int minX = Math.max(box[0], snapshot.minimum().x());
        int minY = Math.max(box[1], snapshot.minimum().y());
        int minZ = Math.max(box[2], snapshot.minimum().z());
        int maxX = Math.min(box[3], snapshot.maximum().x());
        int maxY = Math.min(box[4], snapshot.maximum().y());
        int maxZ = Math.min(box[5], snapshot.maximum().z());
        ModelGrid grid = ModelGrid.create(minX, minY, minZ, maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1);
        IdentityHashMap<BlockState, Integer> numbers = new IdentityHashMap<>();
        for (BlockState state : snapshot.distinctStates()) {
            numbers.put(state, ModelOperation.mass(state) ? blocks.id(state) : ModelGrid.FREE);
        }
        for (int y = minY; y <= maxY; y++) {
            checkCancelled.run();
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = minX; x <= maxX; x++) {
                    BlockState state = snapshot.get(x, y, z);
                    int id = numbers.get(state);
                    grid.set(x, y, z, id);
                    grid.setEditable(x, y, z, mask.allows(snapshot, x, y, z, state, id != ModelGrid.FREE));
                }
            }
        }
        blocks.grid = grid;
        return blocks;
    }

    ModelGrid grid() {
        return grid;
    }

    int id(BlockState state) {
        return ids.computeIfAbsent(state, key -> {
            states.add(key);
            return states.size() - 1;
        });
    }

    BlockState state(int id) {
        return states.get(id);
    }

    /** El bloque que no se cae en lugar de este ({@link HangingBlocks}); el mismo si no se cae. */
    int firm(int id) {
        String replacement = HangingBlocks.firm(state(id).getBlockType().id());
        BlockType type = replacement == null ? null : BlockTypes.get(replacement);
        return type == null ? id : id(type.getDefaultState());
    }

    boolean liquid(int id) {
        return state(id).getBlockType().getMaterial().isLiquid();
    }

    MaterialChooser chooser(ModelMaterial material, long seed) {
        if (material.air()) {
            return MaterialChooser.AIR;
        }
        if (material.pattern() != null) {
            states.add(null);
            patternId = states.size() - 1;
            int pattern = patternId;
            return (x, y, z, inherited, covered) -> pattern;
        }
        List<BlockState> palette = material.palette();
        if (!palette.isEmpty()) {
            int[] palettes = palette.stream().mapToInt(this::id).toArray();
            return (x, y, z, inherited, covered) -> palettes[Math.min(palettes.length - 1,
                    (int) (ModelFields.unit(x, y, z, seed) * palettes.length))];
        }
        Map<Integer, Integer> buried = new HashMap<>();
        return (x, y, z, inherited, covered) -> {
            if (!covered || inherited == ModelGrid.FREE) {
                return inherited;
            }
            return buried.computeIfAbsent(inherited, key -> {
                String replacement = BURIED.get(states.get(key).getBlockType().id());
                BlockType type = replacement == null ? null : BlockTypes.get(replacement);
                return type == null ? key : id(type.getDefaultState());
            });
        };
    }

    /** El plan de la pasada, abierto por si hay que añadir algo más. */
    PackedBlockPlan.Builder plan(ModelSculptor.Result result) {
        if (result.changes() > ModelOperation.MAX_CHANGES) {
            throw new IllegalArgumentException("El pincel supera el límite de "
                    + ProgressLine.group(ModelOperation.MAX_CHANGES) + " bloques");
        }
        PackedBlockPlan.Builder builder = PackedBlockPlan.builder(Math.max(16, result.changes()));
        int[] after = result.after();
        for (int index = 0; index < after.length; index++) {
            if (!result.changed(index)) {
                continue;
            }
            int x = grid.x(index);
            int y = grid.y(index);
            int z = grid.z(index);
            int material = after[index];
            if (material == ModelGrid.FREE) {
                builder.addOverride(x, y, z, AIR);
            } else if (material == patternId) {
                builder.addPattern(x, y, z);
            } else {
                builder.addOverride(x, y, z, state(material));
            }
        }
        return builder;
    }
}

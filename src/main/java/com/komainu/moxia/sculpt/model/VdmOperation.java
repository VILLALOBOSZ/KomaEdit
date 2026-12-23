package com.komainu.moxia.sculpt.model;

import com.komainu.moxia.edit.PackedBlockPlan;
import com.komainu.moxia.sculpt.BrushOperation;
import com.komainu.moxia.sculpt.WorldSnapshot;
import com.komainu.moxia.terrain.SurfacePalette;
import com.komainu.moxia.terrain.TerrainBlocks;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.world.block.BlockState;

/**
 * Un clic del pincel VDM sobre el motor común de pinceles: lee la caja del sello, lo estampa con {@link VdmSculptor} en
 * un worker y da el plan, que va a la vista previa o a una sola entrada de //undo.
 *
 * @param material de qué es lo que aparece: lo de alrededor o una lista de bloques
 * @param surface  paleta de superficie, o {@code null}; entonces manda {@code material}
 * @param blocks   los bloques de esa paleta ya resueltos, o {@code null}
 */
public record VdmOperation(VdmStroke stroke, ModelMaterial material, SurfacePalette surface, TerrainBlocks blocks,
                           ModelOperation.CellMask mask) implements BrushOperation {
    @Override
    public String displayName() {
        return "Relieve VDM";
    }

    @Override
    public int previewColor() {
        return stroke.invert() ? 0xE57373 : 0x9CCC65;
    }

    @Override
    public Capture capture() {
        int[] box = stroke.box();
        int x = Math.floorDiv(box[0] + box[3], 2);
        int y = Math.floorDiv(box[1] + box[4], 2);
        int z = Math.floorDiv(box[2] + box[5], 2);
        return new Capture(BlockVector3.at(x, y, z), Math.max(box[3] - x, box[5] - z), box[4] - y);
    }

    @Override
    public PackedBlockPlan plan(WorldSnapshot snapshot) {
        ModelBlocks table = ModelBlocks.read(snapshot, mask, stroke.box(), ModelOperation::checkCancelled);
        ModelSculptor.Result result = VdmSculptor.apply(table.grid(), stroke, table.chooser(material,
                stroke.detailSeed()), ModelOperation::checkCancelled);
        if (surface != null) {
            VdmPaint.apply(result, surface, id -> table.id(blocks.state(id)));
        }
        flood(snapshot, table, result);
        HangingBlocks.hold(result, table::firm, table::liquid);
        PackedBlockPlan.Builder plan = table.plan(result);
        clearPlants(snapshot, result, plan);
        return plan.build();
    }

    /** Lo que se vacía justo debajo del agua (o la lava) se llena de ella en vez de dejar una bolsa de aire. */
    private static void flood(WorldSnapshot snapshot, ModelBlocks table, ModelSculptor.Result result) {
        ModelGrid grid = result.before();
        int[] after = result.after();
        int layer = grid.sizeX * grid.sizeZ;
        for (int index = after.length - 1; index >= 0; index--) {
            if (after[index] != ModelGrid.FREE || grid.materialAt(index) == ModelGrid.FREE
                    || index + layer >= after.length) {
                continue;
            }
            int above = index + layer;
            BlockState liquid = after[above] != ModelGrid.FREE ? table.state(after[above])
                    : snapshot.get(grid.x(above), grid.y(above), grid.z(above));
            if (liquid.getBlockType().getMaterial().isLiquid()) {
                after[index] = table.id(liquid.getBlockType().getDefaultState());
            }
        }
    }

    /** Las plantas que se quedan sin suelo se van con él. */
    private static void clearPlants(WorldSnapshot snapshot, ModelSculptor.Result result,
                                    PackedBlockPlan.Builder plan) {
        ModelGrid grid = result.before();
        int[] after = result.after();
        int layer = grid.sizeX * grid.sizeZ;
        for (int index = 0; index < after.length; index++) {
            if (after[index] != ModelGrid.FREE || grid.materialAt(index) == ModelGrid.FREE) {
                continue;
            }
            for (int above = index + layer; above < after.length && after[above] == ModelGrid.FREE
                    && grid.materialAt(above) == ModelGrid.FREE; above += layer) {
                int x = grid.x(above);
                int y = grid.y(above);
                int z = grid.z(above);
                var type = snapshot.get(x, y, z).getBlockType().getMaterial();
                if (type.isAir() || type.isLiquid() || !grid.editable(x, y, z)) {
                    break;
                }
                plan.addOverride(x, y, z, ModelBlocks.AIR);
            }
        }
    }
}

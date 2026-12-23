package com.komainu.moxia.sculpt.model;

import com.komainu.moxia.shape.smooth.PieceRender;
import com.komainu.moxia.vdm.VdmLibrary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static com.komainu.moxia.sculpt.model.ModelGrids.GRASS;
import static com.komainu.moxia.sculpt.model.ModelGrids.NO_CANCEL;
import static com.komainu.moxia.sculpt.model.ModelGrids.STONE;

/** Renders del pincel VDM fuera del juego, con {@code KOMAEDIT_SCULPT_RENDER=<carpeta>}; en el CI no hace nada. */
@EnabledIfEnvironmentVariable(named = "KOMAEDIT_SCULPT_RENDER", matches = ".+")
class VdmRenderTest {
    private static final int ANDESITE = 5;

    private static ModelGrid stamp(ModelGrid grid, String shape, int x, int y, int z, VdmFrame frame, double radius,
                                   double blend) {
        return VdmSculptor.apply(grid, new VdmStroke(VdmLibrary.get(shape), x, y, z, frame, radius, 1.0, blend, false,
                false, 0.0, 0L), (px, py, pz, inherited, covered) -> ANDESITE, NO_CANCEL).grid();
    }

    @Test
    void everyShapeOnTheFloor() throws IOException {
        List<BufferedImage> images = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (String shape : VdmLibrary.names()) {
            ModelGrid grid = ModelGrids.plane(20, 38, shape.equals("cueva") ? 18 : 6);
            int top = shape.equals("cueva") ? 17 : 5;
            // El render mira desde el sureste: así se ve el labio de la cornisa y de la ola.
            ModelGrid stamped = stamp(grid, shape, 0, top, 0, VdmFrame.of(0, 1, 0, 180.0, 0.0), 14, 0.6);
            if (shape.equals("cueva")) {
                // Cortada por la mitad para verla por dentro.
                ModelGrids.box(stamped, -20, 0, 1, 20, 37, 20, ModelGrid.FREE);
            }
            images.add(PieceRender.render(ModelRenderTest.cells(stamped), 6));
            labels.add(shape);
        }
        ModelRenderTest.write(PieceRender.sheet(images, labels, 4), "vdm_suelo.png");
    }

    @Test
    void onAWall() throws IOException {
        List<BufferedImage> images = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (String shape : List.of("cornisa", "penasco", "cueva", "arco")) {
            ModelGrid grid = ModelGrid.create(-20, 0, -14, 41, 38, 35);
            ModelGrids.box(grid, -20, 0, -14, 20, 3, 20, GRASS);
            ModelGrids.box(grid, -20, 4, -14, 20, 37, 0, STONE);
            images.add(PieceRender.render(ModelRenderTest.cells(stamp(grid, shape, 0, 20, 0,
                    VdmFrame.of(0, 0, 1, 0.0, 0.0), 13, 0.6)), 6));
            labels.add(shape + " en la pared");
        }
        ModelRenderTest.write(PieceRender.sheet(images, labels, 4), "vdm_pared.png");
    }

    @Test
    void theBlendOnRoughGround() throws IOException {
        List<BufferedImage> images = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (String shape : List.of("penasco", "ola")) {
            for (double blend : new double[]{0.0, 0.5, 1.0}) {
                ModelGrid grid = ModelRenderTest.hills(24, 46, 12);
                images.add(PieceRender.render(ModelRenderTest.cells(stamp(grid, shape, 0,
                        ModelRenderTest.top(grid, 0, 0), 0, VdmFrame.of(0, 1, 0, 180.0, 0.0), 15, blend)), 6));
                labels.add(shape + ", fundir " + Math.round(blend * 100) + " %");
            }
        }
        ModelRenderTest.write(PieceRender.sheet(images, labels, 3), "vdm_fundir.png");
    }
}

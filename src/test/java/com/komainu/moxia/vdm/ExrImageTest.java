package com.komainu.moxia.vdm;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * El lector de EXR contra archivos hechos con la biblioteca oficial (OpenEXR 3.5.5): 40 × 36 con
 * {@code R = (x−20)/16}, {@code G = (y−18)/8} y {@code B = x·y/256}, que caben justos en 16 bits.
 */
class ExrImageTest {
    @ParameterizedTest
    @ValueSource(strings = {"half_zip.exr", "float_zips.exr", "half_rle.exr", "float_none.exr", "layer_zip.exr"})
    void readsWhatTheOfficialLibraryWrites(String name) throws IOException {
        ExrImage image = ExrFixtures.read(ExrFixtures.resource(name), 256);
        assertEquals(40, image.width());
        assertEquals(36, image.height());
        for (int y = 0; y < 36; y++) {
            for (int x = 0; x < 40; x++) {
                int index = y * 40 + x;
                assertEquals((x - 20) / 16.0F, image.red()[index], 1.0E-6F, name + " R en " + x + "," + y);
                assertEquals((y - 18) / 8.0F, image.green()[index], 1.0E-6F, name + " G en " + x + "," + y);
                assertEquals(x * y / 256.0F, image.blue()[index], 1.0E-6F, name + " B en " + x + "," + y);
            }
        }
    }

    @Test
    void shrinksBigImagesByAveraging() throws IOException {
        ExrImage image = ExrFixtures.read(ExrFixtures.floats(0, 0, 64, 32, (channel, x, y) -> channel == 0 ? x
                : channel == 1 ? y : 1.0F), 16);
        assertEquals(16, image.width());
        assertEquals(8, image.height());
        // Cada punto es la media de su cuadro de 4 × 4.
        assertEquals(1.5F, image.red()[0], 1.0E-5F);
        assertEquals(61.5F, image.red()[15], 1.0E-5F);
        assertEquals(1.5F, image.green()[0], 1.0E-5F);
        assertEquals(29.5F, image.green()[7 * 16], 1.0E-5F);
        assertEquals(1.0F, image.blue()[40], 1.0E-6F);
    }

    @Test
    void readsADataWindowThatDoesNotStartAtZero() throws IOException {
        ExrImage image = ExrFixtures.read(ExrFixtures.floats(-7, 300, 5, 4, (channel, x, y) -> channel * 100 + y * 10
                + x), 256);
        assertEquals(5, image.width());
        assertEquals(4, image.height());
        assertEquals(32.0F, image.red()[3 * 5 + 2]);
        assertEquals(132.0F, image.green()[3 * 5 + 2]);
        assertEquals(232.0F, image.blue()[3 * 5 + 2]);
    }

    @Test
    void brokenNumbersCountAsZero() throws IOException {
        ExrImage image = ExrFixtures.read(ExrFixtures.floats(0, 0, 4, 4, (channel, x, y) -> x == 0 ? Float.NaN
                : x == 1 ? Float.POSITIVE_INFINITY : 0.5F), 256);
        assertEquals(0.0F, image.red()[0]);
        assertEquals(0.0F, image.blue()[1]);
        assertEquals(0.5F, image.green()[2]);
    }

    @Test
    void saysWhatToDoWithFormatsItDoesNotRead() throws IOException {
        assertTrue(message(ExrFixtures.resource("half_piz.exr")).contains("PIZ"));
        assertTrue(message(ExrFixtures.resource("half_piz.exr")).contains("ZIP"));
        assertTrue(message(ExrFixtures.resource("tiled_zip.exr")).contains("teselas"));
        assertTrue(message(ExrFixtures.resource("mono_zip.exr")).contains("R, G y B"));
        assertTrue(message(new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9}).contains("no es un EXR"));
        assertTrue(message(new byte[0]).contains("no es un EXR"));
    }

    @Test
    void rejectsAbsurdSizesWithoutReservingMemory() {
        byte[] exr = ExrFixtures.floats(0, 0, 8, 8, (channel, x, y) -> 0.0F);
        assertTrue(message(ExrFixtures.patch(exr, "dataWindow", 8, 2_000_000_000)).contains("4096"));
        assertTrue(message(ExrFixtures.patch(exr, "dataWindow", 8, Integer.MIN_VALUE)).length() > 5);
        assertTrue(message(ExrFixtures.patch(exr, "dataWindow", 0, Integer.MIN_VALUE)).length() > 5);
    }

    /** Cortado por cualquier sitio o con bytes cambiados: un error normal (o una imagen), nunca otra cosa. */
    @ParameterizedTest
    @ValueSource(strings = {"half_zip.exr", "half_rle.exr", "float_none.exr"})
    void damagedFilesFailCleanly(String name) throws IOException {
        byte[] good = ExrFixtures.resource(name);
        for (int length = 0; length < good.length; length += Math.max(1, good.length / 60)) {
            byte[] cut = Arrays.copyOf(good, length);
            assertThrows(IOException.class, () -> ExrFixtures.read(cut, 256), "cortado en " + length);
        }
        Random random = new Random(5);
        for (int round = 0; round < 300; round++) {
            byte[] bad = good.clone();
            for (int change = 0; change < 3; change++) {
                bad[random.nextInt(bad.length)] = (byte) random.nextInt(256);
            }
            assertDoesNotThrow(() -> {
                try {
                    ExrFixtures.read(bad, 256);
                } catch (IOException expected) {
                    // Un error de lectura explicado: lo esperado.
                }
            }, name + " ronda " + round);
        }
    }

    private static String message(byte[] exr) {
        return assertThrows(IOException.class, () -> ExrFixtures.read(exr, 256)).getMessage();
    }
}

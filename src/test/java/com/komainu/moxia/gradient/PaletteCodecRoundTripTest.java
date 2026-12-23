package com.komainu.moxia.gradient;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code /komaedit palette encode} y {@code decode}: cada paleta de serie vuelve igual, y un código que no es de
 * KomaEdit (como los de ezEdits, cuyo formato no está publicado) se rechaza explicando qué pegar en su lugar.
 */
class PaletteCodecRoundTripTest {
    @Test
    void everyDefaultPaletteComesBackTheSame() {
        for (GradientPalette palette : GradientPalette.values()) {
            String spec = "##" + palette.displayName();
            assertEquals(PaletteSpec.parse(spec), PaletteCodec.decode(PaletteCodec.encode(PaletteSpec.parse(spec))),
                    spec);
        }
        // Los bloques de mods conservan su espacio de nombres; el de Minecraft se quita para acortar el código.
        String modded = "create:andesite_casing,minecraft:oak_stairs[facing=east],stone";
        assertEquals(PaletteSpec.parse("create:andesite_casing,oak_stairs[facing=east],stone"),
                PaletteCodec.decode(PaletteCodec.encode(PaletteSpec.parse(modded))));
    }

    @Test
    void foreignCodesSayWhatToPasteInstead() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> PaletteCodec.decode("eNpLzs8tKEotLs5MztFLK8rPVUjKTM0rUUjOzM1JTEnNSU3OzEsBAP1lD3c"));
        assertTrue(error.getMessage().contains("kp1:"), error.getMessage());
        assertTrue(error.getMessage().contains("ezEdits"), error.getMessage());
    }

    /**
     * Una paleta corta de escribir puede ser larga una vez desplegada ({@code [##A,##B]*4}): su código se daba, pero al
     * descodificarlo salía «La paleta admite como mucho 1024 caracteres».
     */
    @Test
    void whatIsEncodedCanBeDecodedHoweverLongItUnfolds() {
        List<String> unfolded = PaletteSpec.parse("[minecraft:waxed_weathered_cut_copper_stairs[facing=east,half=top"
                + ",shape=straight,waterlogged=false],create:layered_polished_cut_andesite]*128");
        assertEquals(PaletteSpec.MAX_ENTRIES, unfolded.size());
        List<String> back = PaletteCodec.decode(PaletteCodec.encode(unfolded));
        assertEquals(PaletteSpec.MAX_ENTRIES, back.size());
        assertEquals("waxed_weathered_cut_copper_stairs[facing=east,half=top,shape=straight,waterlogged=false]",
                back.getFirst());
        assertEquals("create:layered_polished_cut_andesite", back.getLast());
        // Lo que se escribe a mano sigue teniendo su tope.
        assertThrows(IllegalArgumentException.class, () -> PaletteSpec.parse("stone,".repeat(200) + "stone"));
    }

    /** Un código preparado con miles de corchetes no agota la pila del hilo del servidor. */
    @Test
    void aCodeFullOfBracketsIsRefusedWithoutBreakingAnything() {
        for (int depth : new int[]{600, 6_000}) {
            String code = PaletteCodec.encode(List.of("[".repeat(depth) + "stone" + "]".repeat(depth)));
            IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                    () -> PaletteCodec.decode(code), depth + " corchetes");
            assertTrue(error.getMessage().contains("anida"), error.getMessage());
        }
    }
}

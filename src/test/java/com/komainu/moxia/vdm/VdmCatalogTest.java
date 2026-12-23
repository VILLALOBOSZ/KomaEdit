package com.komainu.moxia.vdm;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VdmCatalogTest {
    @TempDir
    Path folder;

    private void put(String name) throws IOException {
        Files.write(folder.resolve(name), ExrFixtures.resource("half_zip.exr"));
    }

    @Test
    void listsTheBuiltInOnesAndTheFilesOfTheFolder() throws IOException {
        put("Mi_Roca.EXR");
        put("seta.exr");
        put("con espacios.exr");
        Files.writeString(folder.resolve("LEEME.txt"), "hola");
        VdmCatalog catalog = new VdmCatalog(folder);
        assertEquals(List.of("mi_roca", "seta"), catalog.own());
        assertTrue(catalog.names().containsAll(VdmLibrary.names()));
        assertEquals(VdmLibrary.names().size() + 1, catalog.names().size());
        assertEquals(VdmLibrary.names(), new VdmCatalog(folder.resolve("no_existe")).names());
    }

    @Test
    void aFileReplacesTheBuiltInOneWithItsName() throws IOException {
        VdmCatalog catalog = new VdmCatalog(folder);
        assertSame(VdmLibrary.get("seta"), catalog.load("seta"));
        put("seta.exr");
        assertNotSame(VdmLibrary.get("seta"), catalog.load("Seta.exr"));
        Files.delete(folder.resolve("seta.exr"));
        assertSame(VdmLibrary.get("seta"), catalog.load("seta"));
    }

    @Test
    void readsAFileOnceUntilItChanges() throws IOException {
        put("roca.exr");
        VdmCatalog catalog = new VdmCatalog(folder);
        VdmMap first = catalog.load("roca");
        assertSame(first, catalog.load("roca"));
        assertTrue(catalog.ready("roca"));
        Files.setLastModifiedTime(folder.resolve("roca.exr"), FileTime.fromMillis(1_000_000L));
        assertNotSame(first, catalog.load("roca"));
    }

    /** Leer una carpeta llena de EXR no se queda con todos en memoria. */
    @Test
    void keepsOnlyTheLastOnesInMemory() throws IOException {
        VdmCatalog catalog = new VdmCatalog(folder);
        for (int index = 0; index <= VdmCatalog.MAX_READY; index++) {
            put("roca" + index + ".exr");
            catalog.load("roca" + index);
        }
        assertTrue(catalog.ready("roca" + VdmCatalog.MAX_READY));
        assertTrue(!catalog.ready("roca0"), "la primera ya no está");
    }

    @Test
    void theVersionOfAnEntryChangesWithTheFile() throws IOException {
        put("roca.exr");
        VdmCatalog catalog = new VdmCatalog(folder);
        VdmCatalog.Entry before = catalog.entries().getFirst();
        assertEquals("roca", before.name());
        assertEquals(before, catalog.entries().getFirst());
        Files.setLastModifiedTime(folder.resolve("roca.exr"), FileTime.fromMillis(1_000_000L));
        assertTrue(before.version() != catalog.entries().getFirst().version());
    }

    @Test
    void neverLeavesTheFolder() throws IOException {
        VdmCatalog catalog = new VdmCatalog(folder.resolve("dentro"));
        put("fuera.exr");
        for (String name : List.of("../fuera", "..\\fuera", "/etc/passwd", "a/b", "", "x".repeat(65))) {
            assertThrows(IllegalArgumentException.class, () -> catalog.load(name), name);
        }
    }

    @Test
    void saysWhatIsWrong() throws IOException {
        VdmCatalog catalog = new VdmCatalog(folder);
        String missing = assertThrows(IllegalArgumentException.class, () -> catalog.load("nada")).getMessage();
        assertTrue(missing.contains("nada") && missing.contains("penasco"), missing);
        Files.write(folder.resolve("piz.exr"), ExrFixtures.resource("half_piz.exr"));
        assertTrue(assertThrows(IOException.class, () -> catalog.load("piz")).getMessage().contains("PIZ"));
    }

    @Test
    void theFolderExplainsItself() throws IOException {
        VdmCatalog catalog = new VdmCatalog(folder.resolve("vdm"));
        assertTrue(catalog.writeReadme());
        String text = Files.readString(folder.resolve("vdm").resolve("LEEME.txt"));
        assertTrue(text.contains("EXR") && text.contains("/komaedit pincel vdm"));
        assertTrue(!catalog.writeReadme(), "no lo pisa");
    }
}

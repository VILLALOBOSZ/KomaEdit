package com.komainu.moxia.share;

import com.google.gson.JsonObject;
import com.komainu.moxia.terrain.OwnStamps;
import com.komainu.moxia.terrain.StampCatalog;
import com.komainu.moxia.terrain.StampImages;
import com.komainu.moxia.terrain.StampLibrary;
import com.komainu.moxia.terrain.StampService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Los permisos de un jugador se resuelven antes de pasar al hilo de los paquetes, solo los que cada tipo dice que mira.
 * Los de los sellos no estaban: quien administra no podía sustituir los de otros ni pasar del tope, y con solo el
 * permiso del pincel no se podía exportar.
 */
class StampPermissionsTest {
    @TempDir
    Path root;

    @Test
    void everyPermissionStampsAskForIsResolvedBeforehand() throws IOException {
        StampKind kind = new StampKind(() -> new OwnStamps(new StampCatalog(root)));
        Set<String> asked = new HashSet<>();
        ShareTarget admin = new ShareTarget(ShareFixtures.BRUNO, "Bruno", node -> {
            asked.add(node);
            return node.equals(StampService.MANAGE) || node.equals(StampService.UNLIMITED);
        });
        kind.save(admin, stamp(), "mi_loma", false);
        try {
            kind.export(admin, "mi_loma");
        } catch (IllegalArgumentException withoutPermission) {
            // Lo que cuenta es por qué permisos ha preguntado.
        }

        assertEquals(Set.of(StampService.USE, StampService.CAPTURE, StampService.MANAGE, StampService.UNLIMITED), asked);
        assertEquals(asked, new HashSet<>(kind.nodes()));
    }

    @Test
    void anAdminReplacesSomeoneElsesStampInAPack() throws IOException {
        StampKind kind = new StampKind(() -> new OwnStamps(new StampCatalog(root)));
        kind.save(ShareFixtures.player(ShareFixtures.ALICE, "Alice"), stamp(), "mi_loma", false);
        Set<String> resolved = new HashSet<>(kind.nodes());
        ShareTarget admin = new ShareTarget(ShareFixtures.BRUNO, "Bruno", resolved::contains);

        assertDoesNotThrow(() -> kind.save(admin, stamp(), "mi_loma", true));
    }

    private static SharePack.Item stamp() throws IOException {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        StampImages.write(StampLibrary.render("colina", 32), png);
        return new SharePack.Item("stamp", "mi_loma", 1, new JsonObject(), png.toByteArray());
    }
}

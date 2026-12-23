package com.komainu.moxia;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code fabric.mod.json}: un servidor carga todos los mixins sin {@code environment}. Al de desarrollo le faltan los
 * recursos del cliente, así que declarar los suyos para los dos lados impedía arrancar {@code ./gradlew runServer} (en
 * el JAR publicado sí están juntos).
 */
class ModMetadataTest {
    @Test
    void theServerOnlyLoadsTheMixinsItHas() throws IOException {
        ClassLoader resources = ModMetadataTest.class.getClassLoader();
        int client = 0;
        for (JsonElement mixin : json(resources, "fabric.mod.json").getAsJsonArray("mixins")) {
            if (mixin.isJsonPrimitive()) {
                JsonObject config = json(resources, mixin.getAsString());
                assertFalse(config.has("client"), mixin + " lleva mixins del cliente y lo carga también el servidor");
            } else {
                assertEquals("client", mixin.getAsJsonObject().get("environment").getAsString());
                assertTrue(json(resources, mixin.getAsJsonObject().get("config").getAsString()).has("client"));
                client++;
            }
        }
        assertEquals(1, client, "el de cliente sigue declarado");
    }

    private static JsonObject json(ClassLoader resources, String name) throws IOException {
        var stream = resources.getResourceAsStream(name);
        assertNotNull(stream, name);
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}

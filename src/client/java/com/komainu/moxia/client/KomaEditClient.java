package com.komainu.moxia.client;

import com.komainu.moxia.blueprint.BlueprintPayloads;
import com.komainu.moxia.client.blueprint.ClientBlueprintCatalog;
import com.komainu.moxia.client.brush.BrushToolControls;
import com.komainu.moxia.client.capability.CapabilityControls;
import com.komainu.moxia.client.hud.PathCaptureHud;
import com.komainu.moxia.client.gui.ProceduralStudioScreen;
import com.komainu.moxia.client.preview.PathHologramRenderer;
import com.komainu.moxia.client.preview.EditorOverlayRenderer;
import com.komainu.moxia.client.preview.ProceduralPreviewRenderer;
import com.komainu.moxia.client.recipe.ClientRecipeCatalog;
import com.komainu.moxia.client.recipe.ClientInstanceCatalog;
import com.komainu.moxia.client.world.WorldFeedbackClient;
import com.komainu.moxia.client.world.WorldSettingsScreen;
import com.komainu.moxia.path.PathHologramPayload;
import com.komainu.moxia.recipe.RecipeCatalogPayload;
import com.komainu.moxia.recipe.InstanceCatalogPayload;
import com.komainu.moxia.ui.QuickBuildPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class KomaEditClient implements ClientModInitializer {
    private static KeyBinding openEditor;
    private static KeyBinding togglePathCapture;

    @Override
    public void onInitializeClient() {
        ClientLeave.install();
        ClientPlayNetworking.registerGlobalReceiver(
                PathHologramPayload.ID,
                (payload, context) -> {
                    PathHologramRenderer.update(payload);
                    PathCaptureHud.update(payload);
                }
        );
        ClientPlayNetworking.registerGlobalReceiver(
                QuickBuildPayload.ID,
                (payload, context) -> context.client().execute(() -> openEditor(context.client()))
        );
        ClientPlayNetworking.registerGlobalReceiver(
                com.komainu.moxia.studio.net.StudioWelcomePayload.ID,
                (payload, context) -> context.client().execute(() -> ProceduralStudioScreen.openWelcome(context.client()))
        );
        ClientPlayNetworking.registerGlobalReceiver(
                RecipeCatalogPayload.ID,
                (payload, context) -> context.client().execute(() -> ClientRecipeCatalog.update(payload.recipes()))
        );
        ClientPlayNetworking.registerGlobalReceiver(
                InstanceCatalogPayload.ID,
                (payload, context) -> context.client().execute(() -> ClientInstanceCatalog.update(payload.instances()))
        );
        ClientPlayNetworking.registerGlobalReceiver(
                BlueprintPayloads.Catalog.ID,
                (payload, context) -> context.client().execute(() -> ClientBlueprintCatalog.update(payload))
        );
        ClientPlayNetworking.registerGlobalReceiver(
                BlueprintPayloads.Thumbnail.ID,
                (payload, context) -> context.client().execute(() -> ClientBlueprintCatalog.receive(payload.chunk()))
        );
        ClientPlayNetworking.registerGlobalReceiver(
                com.komainu.moxia.terrain.StampPayloads.StampsCatalog.ID,
                (payload, context) -> context.client().execute(
                        () -> com.komainu.moxia.client.terrain.ClientStampCatalog.update(payload))
        );
        ClientPlayNetworking.registerGlobalReceiver(
                com.komainu.moxia.terrain.StampPayloads.StampsPreview.ID,
                (payload, context) -> context.client().execute(
                        () -> com.komainu.moxia.client.terrain.ClientStampCatalog.receive(payload.preview()))
        );
        ClientPlayNetworking.registerGlobalReceiver(
                com.komainu.moxia.vdm.VdmPayloads.VdmNames.ID,
                (payload, context) -> context.client().execute(
                        () -> com.komainu.moxia.client.terrain.ClientVdmCatalog.update(payload))
        );
        ClientPlayNetworking.registerGlobalReceiver(
                com.komainu.moxia.vdm.VdmPayloads.VdmPreview.ID,
                (payload, context) -> context.client().execute(
                        () -> com.komainu.moxia.client.terrain.ClientVdmCatalog.receive(payload))
        );
        com.komainu.moxia.client.blueprint.ClientSchematicFiles.register();
        ClientLeave.register("pantalla del Studio", () -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.currentScreen instanceof ProceduralStudioScreen) {
                client.setScreen(null);
            }
        });
        ClientLeave.register("Studio", ProceduralStudioScreen::resetSession);
        ClientLeave.register("trayectoria", PathHologramRenderer::clear);
        ClientLeave.register("editor", EditorOverlayRenderer::clear);
        ClientLeave.register("holograma", ProceduralPreviewRenderer::clear);
        ClientLeave.register("captura de trayectoria", PathCaptureHud::clear);
        ClientLeave.register("recetas", ClientRecipeCatalog::clear);
        ClientLeave.register("instancias", ClientInstanceCatalog::clear);
        ClientLeave.register("planos", ClientBlueprintCatalog::clear);
        ClientLeave.register("sellos", com.komainu.moxia.client.terrain.ClientStampCatalog::clear);
        ClientLeave.register("VDM", com.komainu.moxia.client.terrain.ClientVdmCatalog::clear);
        WorldRenderEvents.AFTER_ENTITIES.register(PathHologramRenderer::render);
        WorldRenderEvents.AFTER_ENTITIES.register(EditorOverlayRenderer::render);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(ProceduralPreviewRenderer::render);
        PathCaptureHud.register();
        BrushToolControls.register();
        openEditor = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.komaedit.open",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_K,
                "category.komaedit"
        ));
        // Sin asignar en Controles: P es «Interacciones sociales» y Minecraft solo atiende una entrada por tecla.
        // Mientras siga sin asignar vale Ctrl+P (onKey).
        togglePathCapture = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.komaedit.path_capture",
                InputUtil.Type.KEYSYM,
                InputUtil.UNKNOWN_KEY.getCode(),
                "category.komaedit"
        ));
        CapabilityControls.register();
        com.komainu.moxia.client.hotbar.HotbarControls.register();
        com.komainu.moxia.client.gui.studio.ToolClientState.register();
        com.komainu.moxia.client.gui.studio.LiveClient.register();
        ButtonCommandClient.register();
        com.komainu.moxia.client.share.ClientShare.register();
        WorldFeedbackClient.register();
        com.komainu.moxia.client.gizmo.GhostClient.register();
        com.komainu.moxia.client.display.DisplayEditorClient.register();
        com.komainu.moxia.client.utility.UtilitiesClient.register();
        com.komainu.moxia.client.reference.ReferenceClient.register();
        LeftClick.register();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openEditor.wasPressed()) {
                openEditor(client);
            }
            while (togglePathCapture.wasPressed()) {
                togglePathCapture(client);
            }
            if (client.player != null && client.world != null) {
                ProceduralPreviewRenderer.request(
                        ProceduralStudioScreen.previewRecipe(),
                        PathHologramRenderer.points(),
                        PathHologramRenderer.closed()
                );
                ProceduralPreviewRenderer.tick(client);
            }
        });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                literal("kegui").executes(context -> {
                    openEditor(MinecraftClient.getInstance());
                    return 1;
                }).then(literal("ajustes").executes(context -> openWorldSettings()))
                        .then(literal("settings").executes(context -> openWorldSettings()))
        ));
    }

    /**
     * Ctrl+P en el mundo pone o quita la captura de trayectoria mientras su entrada de Controles siga sin asignar (P
     * sola sigue siendo de Minecraft).
     *
     * @return {@code true} si era nuestra y Minecraft no debe verla
     */
    public static boolean onKey(int key, int action, int modifiers) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (key != GLFW.GLFW_KEY_P || action != GLFW.GLFW_PRESS || (modifiers & GLFW.GLFW_MOD_CONTROL) == 0
                || togglePathCapture == null || !togglePathCapture.isUnbound() || client.currentScreen != null) {
            return false;
        }
        togglePathCapture(client);
        return true;
    }

    private static void togglePathCapture(MinecraftClient client) {
        ButtonCommandClient.send(client, "komaedit path mode toggle");
    }

    /** Los ajustes de lo que se ve en el mundo; después del comando, para que el chat no la cierre. */
    private static int openWorldSettings() {
        MinecraftClient client = MinecraftClient.getInstance();
        client.send(() -> client.setScreen(new WorldSettingsScreen(null)));
        return 1;
    }

    private static void openEditor(MinecraftClient client) {
        if (client.currentScreen instanceof ProceduralStudioScreen) {
            client.setScreen(null);
        } else if (client.player != null) {
            client.setScreen(new ProceduralStudioScreen());
        }
    }
}

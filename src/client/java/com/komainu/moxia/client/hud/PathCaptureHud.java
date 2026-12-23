package com.komainu.moxia.client.hud;

import com.komainu.moxia.client.gui.ProceduralStudioScreen;
import com.komainu.moxia.path.PathCard;
import com.komainu.moxia.path.PathHologramPayload;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

public final class PathCaptureHud {
    private static final int BACKGROUND = 0xFF14080B;
    private static final int BORDER = 0xFFE0445E;
    private static final int STATUS_BACKGROUND = 0xFF220B11;
    private static final int STATUS_ACTIVE = 0xFFFF6B82;
    private static final int[] POINT_COLORS = {
            0xFFFF5C78,
            0xFFFF8FA3,
            0xFFFFB3C1,
            0xFFE0445E,
            0xFFFF7A59,
            0xFFD66A8A,
            0xFFFFA36C,
            0xFFC94A63
    };
    private static volatile State state = State.clear();

    private PathCaptureHud() {
    }

    public static void register() {
        HudRenderCallback.EVENT.register(PathCaptureHud::render);
    }

    public static void update(PathHologramPayload payload) {
        if (!payload.active()) {
            clear();
            return;
        }
        List<HudLine> lines = new ArrayList<>(payload.points().size());
        for (int index = 0; index < payload.points().size(); index++) {
            BlockPos point = payload.points().get(index);
            String prefix = index == payload.points().size() - 1 ? "◆" : "◇";
            lines.add(new HudLine(
                    Text.literal(String.format(
                            "%s %02d   %d, %d, %d",
                            prefix,
                            index + 1,
                            point.getX(),
                            point.getY(),
                            point.getZ()
                    )),
                    POINT_COLORS[index % POINT_COLORS.length]
            ));
        }
        int count = payload.points().size();
        state = new State(
                true,
                Text.translatable(com.komainu.moxia.studio.Plural.key(payload.closed() ? "hud.komaedit.path.status.closed"
                        : "hud.komaedit.path.status", count), count),
                Text.translatable(payload.closed() ? "hud.komaedit.path.closed" : "hud.komaedit.path.open"),
                Text.translatable("hud.komaedit.path.hint"),
                List.copyOf(lines)
        );
    }

    public static void clear() {
        state = State.clear();
    }

    private static void render(DrawContext context, RenderTickCounter tickCounter) {
        State current = state;
        MinecraftClient client = MinecraftClient.getInstance();
        if (!current.active() || client.player == null || client.options.hudHidden) {
            return;
        }

        if (client.currentScreen instanceof ProceduralStudioScreen) {
            // El Studio enseña los nodos en su etapa Trayectoria: aquí solo taparía el mundo.
            return;
        }

        int windowWidth = client.getWindow().getScaledWidth();
        int windowHeight = client.getWindow().getScaledHeight();
        int statusWidth = client.textRenderer.getWidth(current.status()) + 20;
        int statusLeft = (windowWidth - statusWidth) / 2;
        int statusTop = windowHeight - 69;
        context.fill(statusLeft - 1, statusTop - 1, statusLeft + statusWidth + 1, statusTop + 14, BORDER);
        context.fill(statusLeft, statusTop, statusLeft + statusWidth, statusTop + 13, STATUS_BACKGROUND);
        context.drawTextWithShadow(client.textRenderer, current.status(), statusLeft + 10, statusTop + 3, STATUS_ACTIVE);

        PathCard card = new PathCard(current.lines().size());
        int cardWidth = card.width();
        int cardHeight = card.height();
        context.fill(7, 7, 7 + cardWidth, 7 + cardHeight, BORDER);
        context.fill(8, 8, 6 + cardWidth, 6 + cardHeight, BACKGROUND);
        context.drawTextWithShadow(client.textRenderer, Text.translatable("hud.komaedit.path.title"), 14, 13, 0xFFFF6B82);
        context.drawTextWithShadow(client.textRenderer, current.pathType(), 14, 25, 0xFFD3A1AA);

        for (int index = 0; index < current.lines().size(); index++) {
            HudLine line = current.lines().get(index);
            context.drawTextWithShadow(
                    client.textRenderer,
                    line.text(),
                    14 + card.column(index) * PathCard.COLUMN,
                    42 + card.row(index) * PathCard.LINE,
                    line.color()
            );
        }
        context.drawTextWithShadow(
                client.textRenderer,
                current.hint(),
                14,
                42 + card.rows() * PathCard.LINE + 3,
                0xFFB98992
        );
    }

    private record HudLine(Text text, int color) {
    }

    private record State(
            boolean active,
            Text status,
            Text pathType,
            Text hint,
            List<HudLine> lines
    ) {
        private static State clear() {
            return new State(false, Text.empty(), Text.empty(), Text.empty(), List.of());
        }
    }
}

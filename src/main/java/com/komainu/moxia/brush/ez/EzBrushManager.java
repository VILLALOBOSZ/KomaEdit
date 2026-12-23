package com.komainu.moxia.brush.ez;

import com.komainu.moxia.brush.BrushInput;
import com.komainu.moxia.feedback.Feedback;
import com.komainu.moxia.placement.PlacementService;
import com.komainu.moxia.placement.PlacementSettings;
import com.komainu.moxia.sculpt.BrushOperation;
import com.komainu.moxia.sculpt.SculptManager;
import com.komainu.moxia.studio.net.StudioAim;
import com.sk89q.worldedit.math.BlockVector3;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pinceles de cada jugador, uno por herramienta. Los puntos del degradado y del trazo pueden ser de la herramienta
 * (PER_ITEM) o compartidos por todas las del jugador (GLOBAL), como en ezEdits; la tecla F cambia entre los dos.
 */
public final class EzBrushManager {
    public static final double REACH = 192.0;
    private static final Map<UUID, PlayerState> PLAYERS = new ConcurrentHashMap<>();

    private EzBrushManager() {
    }

    public static void bind(ServerPlayerEntity player, String toolId, EzBrush brush) {
        bind(player.getUuid(), toolId, brush);
    }

    static void bind(UUID playerId, String toolId, EzBrush brush) {
        PlayerState state = PLAYERS.computeIfAbsent(playerId, id -> new PlayerState());
        state.tools.put(toolId, new ToolState(brush));
    }

    public static Optional<EzBrush> brush(UUID playerId, String toolId) {
        PlayerState state = PLAYERS.get(playerId);
        ToolState tool = state == null ? null : state.tools.get(toolId);
        return tool == null ? Optional.empty() : Optional.of(tool.brush);
    }

    /**
     * Lo que necesita el visualizador de la alineación si la herramienta lleva un pincel de colocación: sus ajustes,
     * la colocación que espera el clic de {@code ViewDiff} y los puntos del trazo (copiados), los de {@code world}.
     */
    static Optional<PlacementView> placement(UUID playerId, String toolId, RegistryKey<World> world) {
        PlayerState state = PLAYERS.get(playerId);
        ToolState tool = state == null ? null : state.tools.get(toolId);
        if (tool == null || !(tool.brush instanceof EzBrush.Placing placing)) {
            return Optional.empty();
        }
        return Optional.of(new PlacementView(placing.settings(), placing.pending(world),
                List.copyOf(new Session(null, state, tool, world, false).strokePoints())));
    }

    record PlacementView(PlacementSettings settings, PlacementService.BrushTarget pending,
                         List<BlockVector3> stroke) {
    }

    /** Lo que ve un pincel, sin jugador (las pruebas): solo valen los puntos. */
    static Session session(UUID playerId, String toolId, RegistryKey<World> world) {
        PlayerState state = PLAYERS.get(playerId);
        return new Session(null, state, state.tools.get(toolId), world, false);
    }

    public static boolean unbind(UUID playerId, String toolId) {
        PlayerState state = PLAYERS.get(playerId);
        return state != null && state.tools.remove(toolId) != null;
    }

    public static void remove(UUID playerId) {
        PLAYERS.remove(playerId);
    }

    public static void clearAll() {
        PLAYERS.clear();
    }

    /** Un clic con la herramienta {@code toolId}; los errores llegan al jugador como mensaje. */
    public static void handle(ServerPlayerEntity player, String toolId, BrushInput input, boolean pressed) {
        PlayerState state = PLAYERS.get(player.getUuid());
        ToolState tool = state == null ? null : state.tools.get(toolId);
        if (tool == null) {
            player.sendMessage(message("Esta herramienta no tiene pincel; configúralo con /komaedit pincel",
                    Formatting.YELLOW), true);
            return;
        }
        // El permiso de este pincel, en cada clic: si se lo quitan con el pincel en la mano, deja de funcionar ya.
        String node = permission(tool.brush.type());
        if (!com.komainu.moxia.permission.KomaPermissions.can(player, node)) {
            player.sendMessage(message(tool.brush.type().displayName() + ": te falta el permiso " + node,
                    Formatting.RED), true);
            return;
        }
        try {
            tool.brush.handle(new Session(player, state, tool, player.getServerWorld().getRegistryKey(),
                    pressed), input);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            player.sendMessage(message(tool.brush.type().displayName() + ": " + exception.getMessage(),
                    Formatting.RED), true);
        }
    }

    /** El nodo de cada pincel, el mismo que pide {@code /komaedit pincel} al ponerlo en la mano. */
    static String permission(EzBrushType type) {
        return com.komainu.moxia.permission.KomaPermissions.BUILD + ".brush." + type.id();
    }

    static Text message(String text, Formatting color) {
        return Feedback.prefix().append(Text.literal(text).formatted(color));
    }

    /** Puntos de un degradado. */
    public static final class Anchor {
        BlockVector3 start;
        BlockVector3 end;
    }

    /**
     * Los puntos marcados, los de cada dimensión por su lado: los marcados en el mundo normal no pintan ni colocan en
     * el Nether, y siguen ahí al volver.
     */
    private static final class Points {
        private final Map<RegistryKey<World>, Anchor> anchors = new HashMap<>();
        private final Map<RegistryKey<World>, List<BlockVector3>> strokes = new HashMap<>();
    }

    private static final class PlayerState {
        private final Map<String, ToolState> tools = new HashMap<>();
        private final Points global = new Points();
    }

    private static final class ToolState {
        private final EzBrush brush;
        private final Points points = new Points();
        private boolean global;

        private ToolState(EzBrush brush) {
            this.brush = brush;
        }
    }

    /** Lo que ve un pincel durante un clic. */
    public static final class Session {
        private final ServerPlayerEntity player;
        private final PlayerState state;
        private final ToolState tool;
        private final RegistryKey<World> world;
        private final boolean pressed;

        private Session(ServerPlayerEntity player, PlayerState state, ToolState tool, RegistryKey<World> world,
                        boolean pressed) {
            this.pressed = pressed;
            this.player = player;
            this.state = state;
            this.tool = tool;
            this.world = world;
        }

        public ServerPlayerEntity player() {
            return player;
        }

        /** El bloque al que apunta el pincel: donde se hizo clic con el Studio abierto o, si no, el que se mira. */
        public BlockHitResult hit() {
            HitResult result = StudioAim.target(player, REACH);
            if (!(result instanceof BlockHitResult hit) || result.getType() != HitResult.Type.BLOCK) {
                throw new IllegalArgumentException("Mira un bloque (hasta " + (int) REACH + " bloques)");
            }
            return hit;
        }

        public BlockVector3 target() {
            BlockHitResult hit = hit();
            return BlockVector3.at(hit.getBlockPos().getX(), hit.getBlockPos().getY(), hit.getBlockPos().getZ());
        }

        public BlockVector3 feet() {
            return BlockVector3.at(player.getBlockX(), player.getBlockY(), player.getBlockZ());
        }

        /** Seguro que el clic es una pulsación nueva (si no, puede ser la repetición de un botón mantenido). */
        boolean pressed() {
            return pressed;
        }

        /** La dimensión donde se hace el clic. */
        RegistryKey<World> world() {
            return world;
        }

        Anchor anchor() {
            return points().anchors.computeIfAbsent(world, key -> new Anchor());
        }

        List<BlockVector3> strokePoints() {
            return points().strokes.computeIfAbsent(world, key -> new ArrayList<>());
        }

        private Points points() {
            return tool.global ? state.global : tool.points;
        }

        void toggleScope() {
            tool.global = !tool.global;
            info(tool.global ? "Puntos GLOBAL: compartidos por todas tus herramientas"
                    : "Puntos PER_ITEM: solo de esta herramienta");
        }

        void run(BrushOperation operation) {
            SculptManager.run(player, operation, tool.brush.preview());
        }

        void info(String text) {
            player.sendMessage(message(text, Formatting.GRAY), true);
        }
    }
}

package com.komainu.moxia.biome;

import com.komainu.moxia.performance.PlayerLeave;
import com.komainu.moxia.worldedit.EditHistory;
import com.komainu.moxia.KomaEditMod;
import com.komainu.moxia.edit.PackedBlockPlan;
import com.komainu.moxia.performance.OperationPolicy;
import com.komainu.moxia.performance.ServerWork;
import com.komainu.moxia.progress.ProgressLine;
import com.komainu.moxia.region.SnapshotJobs;
import com.komainu.moxia.worldedit.WorldEditService;
import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.world.biome.BiomeType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Formatting;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Pinta biomas por lotes en el hilo del servidor con WorldEdit: cada celda es un {@code setBiome}, el trabajo se reparte
 * entre ticks y todo queda en una sola entrada de //undo. Cada turno escribe en su propia {@link EditSession} (ver
 * {@link BiomeRun}); al cerrarla, WorldEdit reenvía los biomas de los chunks tocados a los jugadores (también al
 * deshacer), así que se ve el cambio sin volver a entrar.
 */
public final class BiomeEditService {
    private static final Map<UUID, Job> JOBS = new LinkedHashMap<>();

    private BiomeEditService() {
    }

    public static void register() {
        // Trabajo pesado: se reparte por turnos con la lectura y la colocación de los demás.
        ServerWork.lane(new ServerWork.Lane() {
            @Override
            public void owners(Collection<UUID> into) {
                for (UUID owner : JOBS.keySet()) {
                    if (!ServerWork.paused(owner)) {
                        into.add(owner);
                    }
                }
            }

            @Override
            public boolean step(MinecraftServer server, UUID owner, long deadline) {
                Job job = JOBS.get(owner);
                return job != null && !ServerWork.paused(owner) && BiomeEditService.step(server, job, deadline);
            }
        });
        PlayerLeave.register((handler, server) -> finish(handler.player.getUuid(), true));
        // Con el mundo aún abierto: en SERVER_STOPPED ya se guardó y cerrar la sesión lo cambiaría en un mundo cerrado.
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (UUID playerId : List.copyOf(JOBS.keySet())) {
                finish(playerId, true);
            }
        });
    }

    public static boolean running(UUID playerId) {
        return JOBS.containsKey(playerId);
    }

    /** El nombre del pintado de bioma del jugador mientras se pinta; {@code null} si no tiene. */
    public static String placing(UUID playerId) {
        Job job = JOBS.get(playerId);
        return job == null ? null : job.description;
    }

    /** @return celdas en cola */
    public static int submit(ServerPlayerEntity player, long[] cells, BiomeType biome, String description) {
        if (cells.length == 0) {
            throw new IllegalArgumentException("La zona no toca ninguna celda de bioma");
        }
        // Cada celda es una sola escritura: el límite de bloques por operación cuenta celdas.
        OperationPolicy.validate(player, cells.length, 0);
        if (JOBS.containsKey(player.getUuid())) {
            throw new IllegalStateException("Ya estás pintando un bioma; espera a que termine");
        }
        WorldEditService.PlayerContext context = WorldEditService.context(player);
        EditSession history = context.session().createEditSession(context.actor());
        JOBS.put(player.getUuid(), new Job(player.getUuid(), cells, biome, description, history, context));
        return cells.length;
    }

    public static boolean cancel(UUID playerId) {
        return finish(playerId, true);
    }

    /** Pintado en curso del jugador, para la barra de progreso. */
    public static Optional<ProgressLine> progress(UUID playerId) {
        Job job = JOBS.get(playerId);
        if (job == null) {
            return Optional.empty();
        }
        boolean paused = ServerWork.paused(playerId);
        return Optional.of(new ProgressLine(job.description,
                paused ? ProgressLine.Phase.PAUSED : ProgressLine.Phase.PLACING, job.run.index(), job.run.total(),
                System.nanoTime() - job.startedAt, paused ? "en pausa por un admin" : "/komaedit cancel"));
    }

    /** Un turno del pintado de {@code job} hasta {@code deadline}; {@code true} si le queda. */
    private static boolean step(MinecraftServer server, Job job, long deadline) {
        try {
            if (!job.run.step(deadline, System::nanoTime)) {
                finish(job.playerId, false);
                ServerPlayerEntity player = server.getPlayerManager().getPlayer(job.playerId);
                if (player != null) {
                    player.sendMessage(SnapshotJobs.message(job.description + ": " + job.run.total()
                            + " celdas de 4×4×4 · //undo para deshacer", Formatting.GREEN), false);
                }
                return false;
            }
            return true;
        } catch (RuntimeException exception) {
            KomaEditMod.LOGGER.error("Biome edit failed for {}", job.playerId, exception);
            finish(job.playerId, true);
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(job.playerId);
            if (player != null) {
                player.sendMessage(SnapshotJobs.message(job.description + ": " + SnapshotJobs.readable(exception)
                        + " · lo pintado se puede deshacer con //undo", Formatting.RED), false);
            }
            return false;
        }
    }

    /** Guarda lo pintado en el historial, aunque esté a medias (cada turno ya se cerró y se mandó a los jugadores). */
    private static boolean finish(UUID playerId, boolean cancelled) {
        Job job = JOBS.remove(playerId);
        if (job == null) {
            return false;
        }
        if (job.history.size() > 0) {
            EditHistory.label(job.history, "Bioma");
            job.context.session().remember(job.history);
        }
        if (cancelled) {
            KomaEditMod.LOGGER.info("Biome edit for {} stopped after {}/{} cells", playerId, job.run.index(),
                    job.run.total());
        }
        return true;
    }

    private static final class Job implements BiomeRun.Canvas {
        private final UUID playerId;
        private final BiomeType biome;
        private final String description;
        /** Junta los cambios de todos los turnos para //undo; en ella no se escribe. */
        private final EditSession history;
        private final WorldEditService.PlayerContext context;
        private final BiomeRun run;
        private final long startedAt = System.nanoTime();
        /** La sesión del turno; {@code null} entre turnos. */
        private EditSession session;

        private Job(UUID playerId, long[] cells, BiomeType biome, String description, EditSession history,
                    WorldEditService.PlayerContext context) {
            this.playerId = playerId;
            this.biome = biome;
            this.description = description;
            this.history = history;
            this.context = context;
            this.run = new BiomeRun(cells, this);
        }

        @Override
        public void paint(long cell) {
            if (session == null) {
                // En el mundo y con la máscara de cuando se pidió, aunque el jugador ya esté en otro.
                session = WorldEdit.getInstance().newEditSessionBuilder().world(history.getWorld())
                        .actor(context.actor()).maxBlocks(history.getBlockChangeLimit()).build();
                session.setSideEffectApplier(history.getSideEffectApplier());
                session.setMask(history.getMask());
            }
            session.setBiome(BlockVector3.at(PackedBlockPlan.unpackX(cell), PackedBlockPlan.unpackY(cell),
                    PackedBlockPlan.unpackZ(cell)), biome);
        }

        @Override
        public void flush() {
            EditSession turn = session;
            session = null;
            if (turn == null) {
                return;
            }
            try {
                turn.close();
            } finally {
                turn.getChangeSet().forwardIterator().forEachRemaining(history.getChangeSet()::add);
            }
        }
    }
}

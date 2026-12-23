package com.komainu.moxia.recipe;

import com.komainu.moxia.edit.BatchEditService;
import com.komainu.moxia.edit.BuildEstimate;
import com.komainu.moxia.edit.PackedBlockPlan;
import com.komainu.moxia.edit.PendingBuilds;
import com.komainu.moxia.feedback.Feedback;
import com.komainu.moxia.gizmo.GhostModel;
import com.komainu.moxia.gizmo.GhostService;
import com.komainu.moxia.gizmo.GhostTransform;
import com.komainu.moxia.permission.KomaPermissions;
import com.komainu.moxia.preview.EditRequest;
import com.komainu.moxia.preview.EditRequests;
import com.komainu.moxia.preview.PlanPreviews;
import com.komainu.moxia.gradient.GradientService;
import com.komainu.moxia.path.PathSnapshot;
import com.komainu.moxia.path.PathManager;
import com.komainu.moxia.performance.AsyncEngine;
import com.komainu.moxia.progress.ProgressLine;
import com.komainu.moxia.shape.smooth.SmoothPieces;
import com.komainu.moxia.worldedit.WorldEditService;
import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.extension.input.InputParseException;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.world.block.BaseBlock;
import com.sk89q.worldedit.world.block.BlockState;
import com.sk89q.worldedit.world.block.BlockTypes;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class RecipeBuildService {
    private static final int MAX_INSTANCE_BLOCKS = 1_500_000;
    /** La instancia sin dimensión de la que ya se avisó a cada jugador (y dónde): pedirla otra vez es confirmarlo. */
    private static final Map<UUID, String> WARNED = new ConcurrentHashMap<>();

    private RecipeBuildService() {
    }

    /**
     * Construir desde el Studio.
     *
     * @param quiet   al rehacer la vista previa en vivo no se anuncia en el chat: el Studio ya lo enseña y saldría una
     *                línea por cada ajuste tocado
     * @param request si se enseña antes de colocarla ({@link EditRequest#PREVIEW}): como fantasma, si el jugador lo
     *                usa, o como vista previa de bloques
     */
    public static void submit(ServerPlayerEntity player, ProceduralRecipe recipe, boolean quiet, EditRequest request)
            throws IncompleteRegionException, InputParseException {
        submit(player, recipe, "", false, quiet, request);
    }

    public static void update(ServerPlayerEntity player, ProceduralRecipe recipe, String instanceId)
            throws InputParseException {
        try {
            submit(player, recipe, instanceId, true, false, EditRequest.DEFAULT);
        } catch (IncompleteRegionException exception) {
            throw new IllegalStateException("La trayectoria guardada de la instancia está incompleta", exception);
        }
    }

    private static void submit(
            ServerPlayerEntity player,
            ProceduralRecipe recipe,
            String requestedInstanceId,
            boolean update,
            boolean quiet,
            EditRequest request
    ) throws IncompleteRegionException, InputParseException {
        validateMaterials(player, recipe);
        UUID playerId = player.getUuid();
        ProceduralInstance previous = update
                ? ProceduralInstanceStore.load(playerId, requestedInstanceId)
                : null;
        if (update) {
            requireHere(player, previous, "actualizarla");
        }
        String dimension = dimension(player);
        String instanceId = update ? previous.id() : UUID.randomUUID().toString();
        PathSnapshot activePath = PathManager.saved(playerId);
        PathSnapshot storedPath = update
                ? activePath.points().size() >= 2 ? activePath : previous.path()
                : WorldEditService.resolvePath(player);
        PathSnapshot buildPath = SurfaceConformService.project(player, storedPath, recipe.extensions());
        KitbashSocketService.Template socketTemplate = KitbashSocketService.capture(player, recipe.extensions());
        var server = player.getServer();
        if (!quiet) {
            player.sendMessage(message(
                    (update ? "Actualizando instancia " : "Creando instancia ") + recipe.name()
                            + " fuera del hilo del servidor…"
            ), false);
        }

        AsyncEngine.submit(
                playerId,
                () -> preparePlan(recipe, buildPath, previous, socketTemplate),
                bundle -> server.execute(() -> finish(
                        playerId,
                        server.getPlayerManager().getPlayer(playerId),
                        dimension,
                        instanceId,
                        recipe,
                        storedPath,
                        buildPath,
                        bundle,
                        update,
                        request
                )),
                throwable -> server.execute(() -> {
                    ServerPlayerEntity current = server.getPlayerManager().getPlayer(playerId);
                    if (current != null) {
                        current.sendMessage(message("No se pudo generar la receta: " + readable(throwable)), false);
                    }
                })
        );
    }

    public static void deleteInstance(ServerPlayerEntity player, String instanceId) {
        ProceduralInstance instance = ProceduralInstanceStore.load(player.getUuid(), instanceId);
        requireHere(player, instance, "retirarla");
        PackedBlockPlan.Builder builder = PackedBlockPlan.builder(instance.positions().length);
        long[] positions = instance.positions();
        int[] stateIds = instance.stateIds();
        for (int index = 0; index < positions.length; index++) {
            long packed = positions[index];
            if (stateIds[index] < 0) {
                builder.addOverride(
                        PackedBlockPlan.unpackX(packed),
                        PackedBlockPlan.unpackY(packed),
                        PackedBlockPlan.unpackZ(packed),
                        BlockTypes.AIR.getDefaultState()
                );
            } else {
                builder.addConditionalOverride(
                        PackedBlockPlan.unpackX(packed),
                        PackedBlockPlan.unpackY(packed),
                        PackedBlockPlan.unpackZ(packed),
                        stateIds[index],
                        BlockTypes.AIR.getDefaultState()
                );
            }
        }
        PackedBlockPlan removal = builder.build();
        if (removal.size() == 0) {
            ProceduralInstanceStore.delete(player.getUuid(), instanceId);
            RecipeActionService.sync(player);
            player.sendMessage(message("Instancia vacía eliminada"), false);
            return;
        }
        BatchEditService.submit(
                player,
                removal,
                "air",
                "Eliminar instancia " + instance.recipe().name(),
                (cancelled, changed) -> {
                    if (!cancelled) {
                        ProceduralInstanceStore.delete(player.getUuid(), instanceId);
                        RecipeActionService.sync(player);
                    }
                }
        );
    }

    /**
     * Las posiciones de una instancia solo valen en su dimensión: desde otra no se toca. De las que no la dicen (de
     * versiones anteriores) se mira si sus bloques están aquí; si no, se avisa y a la segunda se hace igual.
     */
    private static void requireHere(ServerPlayerEntity player, ProceduralInstance instance, String action) {
        ServerWorld world = player.getServerWorld();
        BlockPos.Mutable cursor = new BlockPos.Mutable();
        InstancePlace.Verdict verdict = InstancePlace.verdict(instance, dimension(player), new InstancePlace.Blocks() {
            @Override
            public int stateAt(int x, int y, int z) {
                cursor.set(x, y, z);
                return world.isChunkLoaded(cursor) ? Block.getRawIdFromState(world.getBlockState(cursor))
                        : InstancePlace.NOT_LOADED;
            }

            @Override
            public boolean isAir(int state) {
                return Block.getStateFromRawId(state).isAir();
            }
        });
        String name = "«" + instance.recipe().name() + "»";
        String asked = instance.id() + " " + dimension(player);
        switch (verdict) {
            case HERE -> WARNED.remove(player.getUuid());
            case ELSEWHERE -> throw new IllegalArgumentException(name + " está en " + instance.dimension()
                    + ": ve allí para " + action);
            case UNSURE -> {
                if (!asked.equals(WARNED.remove(player.getUuid()))) {
                    WARNED.put(player.getUuid(), asked);
                    throw new IllegalArgumentException(name + " es de una versión que no apuntaba la dimensión y aquí "
                            + "no se ven sus bloques. Si está en otra dimensión, ve allí; si es esta, repítelo para "
                            + action);
                }
            }
        }
    }

    private static String dimension(ServerPlayerEntity player) {
        return player.getServerWorld().getRegistryKey().getValue().toString();
    }

    /** ¿Dónde se construyó una instancia cargada, si no es aquí? Para decirlo al cargarla. */
    static String elsewhere(ServerPlayerEntity player, ProceduralInstance instance) {
        return instance.dimension() == null || instance.dimension().equals(dimension(player)) ? ""
                : " · está en " + instance.dimension();
    }

    static void forget(UUID player) {
        WARNED.remove(player);
    }

    static void clearAll() {
        WARNED.clear();
    }

    private static PlanBundle preparePlan(
            ProceduralRecipe recipe,
            PathSnapshot buildPath,
            ProceduralInstance previous,
            KitbashSocketService.Template socketTemplate
    ) {
        GeometryDiagnostics.Result result = RecipeGeometryEngine.generate(buildPath, recipe);
        PackedBlockPlan.Builder instanceBuilder = PackedBlockPlan.builder(result.blocks().size());
        SmoothPieces pieces = result.pieces();
        for (var block : result.blocks()) {
            instanceBuilder.addPattern(block);
            if (!pieces.isEmpty()) {
                instanceBuilder.setPiece(instanceBuilder.size() - 1, pieces.at(block.x(), block.y(), block.z()));
            }
        }
        KitbashSocketService.append(instanceBuilder, socketTemplate, buildPath, recipe.extensions());
        if (instanceBuilder.size() > MAX_INSTANCE_BLOCKS) {
            throw new IllegalArgumentException("La geometría y sus sockets superan 1 500 000 bloques");
        }
        PackedBlockPlan instancePlan = instanceBuilder.build();

        if (previous == null) {
            return new PlanBundle(instancePlan, capturedPlacement(instancePlan), result.report(), pieces);
        }
        Long2IntOpenHashMap previousStates = ownership(previous);
        Long2IntOpenHashMap newPositions = new Long2IntOpenHashMap(instancePlan.size());
        newPositions.defaultReturnValue(PackedBlockPlan.NO_CAPTURE);
        for (int index = 0; index < instancePlan.size(); index++) {
            newPositions.putIfAbsent(instancePlan.packedPosition(index), index);
        }
        PackedBlockPlan.Builder updateBuilder = PackedBlockPlan.builder(previous.positions().length + instancePlan.size());
        long[] previousPositions = previous.positions();
        int[] previousStateIds = previous.stateIds();
        for (int index = 0; index < previousPositions.length; index++) {
            long packed = previousPositions[index];
            if (newPositions.containsKey(packed)) {
                continue;
            }
            if (previousStateIds[index] < 0) {
                updateBuilder.addOverride(
                        PackedBlockPlan.unpackX(packed),
                        PackedBlockPlan.unpackY(packed),
                        PackedBlockPlan.unpackZ(packed),
                        BlockTypes.AIR.getDefaultState()
                );
            } else {
                updateBuilder.addConditionalOverride(
                        PackedBlockPlan.unpackX(packed),
                        PackedBlockPlan.unpackY(packed),
                        PackedBlockPlan.unpackZ(packed),
                        previousStateIds[index],
                        BlockTypes.AIR.getDefaultState()
                );
            }
        }
        appendForUpdate(updateBuilder, instancePlan, previousStates);
        return new PlanBundle(instancePlan, updateBuilder.build(), result.report(), pieces);
    }

    private static PackedBlockPlan capturedPlacement(PackedBlockPlan source) {
        PackedBlockPlan.Builder builder = PackedBlockPlan.builder(source.size());
        for (int index = 0; index < source.size(); index++) {
            var position = source.position(index);
            var override = source.override(index);
            if (override == null) {
                builder.addCapturedPattern(position, index);
                builder.setPiece(builder.size() - 1, source.piece(index));
            } else {
                builder.addCapturedOverride(position, override, index);
            }
        }
        return builder.build();
    }

    private static Long2IntOpenHashMap ownership(ProceduralInstance previous) {
        long[] positions = previous.positions();
        int[] stateIds = previous.stateIds();
        Long2IntOpenHashMap ownership = new Long2IntOpenHashMap(positions.length);
        ownership.defaultReturnValue(PackedBlockPlan.NO_EXPECTED_STATE);
        for (int index = 0; index < positions.length; index++) {
            if (stateIds[index] >= 0) {
                ownership.putIfAbsent(positions[index], stateIds[index]);
            }
        }
        return ownership;
    }

    private static void appendForUpdate(
            PackedBlockPlan.Builder builder,
            PackedBlockPlan source,
            Long2IntOpenHashMap previousStates
    ) {
        for (int index = 0; index < source.size(); index++) {
            var position = source.position(index);
            var override = source.override(index);
            int expectedStateId = previousStates.get(source.packedPosition(index));
            if (expectedStateId == PackedBlockPlan.NO_EXPECTED_STATE) {
                if (override == null) {
                    builder.addCapturedPattern(position, index);
                } else {
                    builder.addCapturedOverride(position, override, index);
                }
            } else if (override == null) {
                builder.addConditionalCapturedPattern(position, expectedStateId, index);
            } else {
                builder.addConditionalCapturedOverride(position, expectedStateId, override, index);
            }
            if (override == null) {
                builder.setPiece(builder.size() - 1, source.piece(index));
            }
        }
    }

    private static void finish(
            UUID playerId,
            ServerPlayerEntity player,
            String dimension,
            String instanceId,
            ProceduralRecipe recipe,
            PathSnapshot storedPath,
            PathSnapshot buildPath,
            PlanBundle bundle,
            boolean update,
            EditRequest request
    ) {
        if (player == null || !player.getUuid().equals(playerId)) {
            return;
        }
        if (!dimension(player).equals(dimension)) {
            player.sendMessage(message(recipe.name() + ": has cambiado de dimensión, no se coloca"), false);
            return;
        }
        // Con el fantasma activado, la figura nueva se mueve antes de colocarse (una actualización no se mueve). Sin
        // él, si se pidió con vista previa, se enseña donde va a quedar.
        if (!update && (offerGhost(playerId, player, instanceId, recipe, storedPath, buildPath, bundle, request)
                || offerPreview(playerId, player, instanceId, recipe, storedPath, buildPath, bundle, request))) {
            return;
        }
        // Los Build muy grandes esperan a /komaedit confirm; la geometría ya está calculada.
        PendingBuilds.submitOrHold(
                player,
                (update ? "Actualizar " : "Construir ") + recipe.name(),
                BuildEstimate.of(bundle.placementPlan()),
                () -> enqueue(playerId, player, instanceId, recipe, storedPath, buildPath, bundle, update)
        );
    }

    /**
     * La figura como fantasma con gizmo. Al colocarla, la instancia guarda las posiciones y la trayectoria movidas y
     * giradas con ella; cada copia es una instancia nueva.
     */
    private static boolean offerGhost(
            UUID playerId,
            ServerPlayerEntity player,
            String instanceId,
            ProceduralRecipe recipe,
            PathSnapshot storedPath,
            PathSnapshot buildPath,
            PlanBundle bundle,
            EditRequest request
    ) {
        PlanPreviews.PlanBlocks blocks = blocks(player, recipe, buildPath, bundle);
        String[] nextId = {instanceId};
        String shapeId = recipe.shape().id();
        return GhostService.offer(player, bundle.placementPlan(), blocks, "Construir " + recipe.name(),
                request, (current, placement) -> {
                    String id = nextId[0];
                    nextId[0] = UUID.randomUUID().toString();
                    GhostModel model = placement.model();
                    GhostTransform transform = placement.transform();
                    PackedBlockPlan.Builder moved = PackedBlockPlan.builder(bundle.instancePlan().size());
                    for (int index = 0; index < bundle.instancePlan().size(); index++) {
                        BlockVector3 position = bundle.instancePlan().position(index);
                        int[] carried = model.carry(position.x(), position.y(), position.z(), transform);
                        moved.addPattern(carried[0], carried[1], carried[2]);
                    }
                    List<BlockVector3> points = new ArrayList<>();
                    for (BlockVector3 point : storedPath.points()) {
                        int[] carried = model.carry(point.x(), point.y(), point.z(), transform);
                        points.add(BlockVector3.at(carried[0], carried[1], carried[2]));
                    }
                    PathSnapshot movedPath = new PathSnapshot(points, storedPath.closed(), storedPath.source());
                    PlanBundle movedBundle = new PlanBundle(moved.build(), placement.plan(), bundle.report(),
                            bundle.pieces());
                    return EditRequests.within(EditRequest.CONFIRMED, () -> BatchEditService.submitCapturing(current,
                            placement.plan(), "air", placement.description(),
                            listener(playerId, current, id, recipe, movedPath, movedBundle, false)));
                },
                current -> KomaPermissions.canBuild(current, shapeId));
    }

    /**
     * La figura como vista previa de bloques, donde va a quedar. Al confirmarla se coloca lo que se vio (también con un
     * patrón al azar) y se guarda su instancia, como al construirla.
     */
    private static boolean offerPreview(
            UUID playerId,
            ServerPlayerEntity player,
            String instanceId,
            ProceduralRecipe recipe,
            PathSnapshot storedPath,
            PathSnapshot buildPath,
            PlanBundle bundle,
            EditRequest request
    ) {
        if (!request.preview()) {
            return false;
        }
        PlanPreviews.PlanBlocks blocks = blocks(player, recipe, buildPath, bundle);
        PackedBlockPlan plan = bundle.placementPlan();
        BlockState[] shown = new BlockState[plan.size()];
        boolean[] data = {false};
        PlanPreviews.PlanBlocks remembered = (index, position) -> {
            BaseBlock block = blocks.block(index, position);
            shown[index] = block == null ? null : block.toImmutableState();
            data[0] |= block != null && block.getNbtReference() != null;
            return block;
        };
        String description = "Construir " + recipe.name();
        return EditRequests.within(request, () -> PlanPreviews.intercept(player, plan, remembered, description, () -> {
            if (data[0]) {
                // Un plan no lleva los datos de un bloque (NBT): el patrón se vuelve a evaluar, y la vista previa lo dice.
                enqueue(playerId, player, instanceId, recipe, storedPath, buildPath, bundle, false);
            } else {
                BatchEditService.submitCapturing(player, shownPlacement(plan, shown), "air", description,
                        listener(playerId, player, instanceId, recipe, storedPath, bundle, false));
            }
        }, true));
    }

    /** El plan con el bloque ya elegido en cada sitio; donde no hay ninguno (una pieza que no sale) no se toca. */
    static PackedBlockPlan shownPlacement(PackedBlockPlan plan, BlockState[] shown) {
        PackedBlockPlan.Builder builder = PackedBlockPlan.builder(plan.size());
        for (int index = 0; index < shown.length; index++) {
            if (shown[index] != null) {
                builder.addCapturedOverride(plan.position(index), shown[index], plan.captureIndex(index));
            }
        }
        return builder.build();
    }

    /** Lo que colocaría cada entrada de la figura. */
    private static PlanPreviews.PlanBlocks blocks(
            ServerPlayerEntity player,
            ProceduralRecipe recipe,
            PathSnapshot buildPath,
            PlanBundle bundle
    ) {
        if (!recipe.usesGradient()) {
            return BatchEditService.blocks(bundle.placementPlan(),
                    WorldEditService.parsePatternUnchecked(WorldEditService.context(player), recipe.pattern()), null);
        }
        return BatchEditService.blocks(bundle.placementPlan(), null, GradientService.compile(
                player,
                recipe.gradientAxis(),
                recipe.palette().patterns(),
                recipe.dither(),
                recipe.reverse(),
                bundle.instancePlan().bounds(),
                recipe.extensions().materialMetric(),
                bundle.instancePlan(),
                recipe,
                buildPath
        ));
    }

    private static BatchEditService.CapturedJobListener listener(
            UUID playerId,
            ServerPlayerEntity player,
            String instanceId,
            ProceduralRecipe recipe,
            PathSnapshot storedPath,
            PlanBundle bundle,
            boolean update
    ) {
        // La dimensión donde se coloca, no la del jugador al acabar: la edición sigue aunque cruce un portal.
        String dimension = dimension(player);
        return (cancelled, changedBlocks, capturedStateIds, protectedBlocks) -> {
            if (!cancelled) {
                OwnershipCapture capture = ownershipCapture(bundle.instancePlan(), capturedStateIds);
                ProceduralInstanceStore.save(
                        playerId,
                        instanceId,
                        dimension,
                        recipe,
                        storedPath,
                        capture.plan(),
                        capture.stateIds()
                );
                RecipeActionService.sync(player);
                player.sendMessage(message(
                        "Instancia " + (update ? "actualizada" : "creada") + ": " + recipe.name()
                                + " · " + bundle.report().summary()
                                + (bundle.pieces().isEmpty() ? "" : " · " + bundle.pieces().summary())
                                + (protectedBlocks == 0 ? "" : " · cambios manuales conservados")
                ), false);
            }
        };
    }

    private static void enqueue(
            UUID playerId,
            ServerPlayerEntity player,
            String instanceId,
            ProceduralRecipe recipe,
            PathSnapshot storedPath,
            PathSnapshot buildPath,
            PlanBundle bundle,
            boolean update
    ) {
        try {
            BatchEditService.CapturedJobListener listener = listener(playerId, player, instanceId, recipe, storedPath,
                    bundle, update);
            int queued;
            if (recipe.usesGradient()) {
                queued = BatchEditService.submitStyledCapturing(
                        player,
                        bundle.placementPlan(),
                        GradientService.compile(
                                player,
                                recipe.gradientAxis(),
                                recipe.palette().patterns(),
                                recipe.dither(),
                                recipe.reverse(),
                                bundle.instancePlan().bounds(),
                                recipe.extensions().materialMetric(),
                                bundle.instancePlan(),
                                recipe,
                                buildPath
                        ),
                        (update ? "Actualizar " : "Construir ") + recipe.name(),
                        listener
                );
            } else {
                queued = BatchEditService.submitCapturing(
                        player,
                        bundle.placementPlan(),
                        recipe.pattern(),
                        (update ? "Actualizar " : "Construir ") + recipe.name(),
                        listener
                );
            }
            player.sendMessage(message(
                    recipe.shape().displayName() + " en cola: " + ProgressLine.group(queued) + " bloques · instancia "
                            + instanceId.substring(0, 8)
            ), false);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            player.sendMessage(message(exception.getMessage()), false);
        }
    }

    private static OwnershipCapture ownershipCapture(PackedBlockPlan source, int[] capturedStateIds) {
        int retained = 0;
        for (int stateId : capturedStateIds) {
            if (stateId != PackedBlockPlan.NO_EXPECTED_STATE) {
                retained++;
            }
        }
        PackedBlockPlan.Builder builder = PackedBlockPlan.builder(retained);
        int[] states = new int[retained];
        int target = 0;
        for (int index = 0; index < capturedStateIds.length; index++) {
            int stateId = capturedStateIds[index];
            if (stateId == PackedBlockPlan.NO_EXPECTED_STATE) {
                continue;
            }
            builder.addPattern(source.position(index));
            states[target++] = stateId;
        }
        return new OwnershipCapture(builder.build(), states);
    }

    private static void validateMaterials(ServerPlayerEntity player, ProceduralRecipe recipe)
            throws InputParseException {
        if (!recipe.usesGradient()) {
            WorldEditService.validatePattern(player, recipe.pattern());
            return;
        }
        for (String entry : Arrays.stream(recipe.palette().patterns().split(";"))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .toList()) {
            WorldEditService.validatePattern(player, entry);
        }
    }

    private static Text message(String value) {
        return Feedback.prefix()
                .append(Text.literal(value).formatted(Formatting.GRAY));
    }

    private static String readable(Throwable throwable) {
        return com.komainu.moxia.feedback.FailureReason.of(throwable);
    }

    private record PlanBundle(
            PackedBlockPlan instancePlan,
            PackedBlockPlan placementPlan,
            GeometryDiagnostics.Report report,
            SmoothPieces pieces
    ) {
    }

    private record OwnershipCapture(PackedBlockPlan plan, int[] stateIds) {
    }
}

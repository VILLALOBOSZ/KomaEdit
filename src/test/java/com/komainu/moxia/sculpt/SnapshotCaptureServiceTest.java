package com.komainu.moxia.sculpt;

import com.komainu.moxia.edit.FakeStates;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.world.World;
import com.sk89q.worldedit.world.block.BlockState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * La foto del terreno de un pincel aprovecha todo el presupuesto del tick y no se queda a medias sin motivo. El
 * presupuesto se mide con un reloj falso que avanza lo mismo por cada bloque leído (lo que cuesta leerlo), así que el
 * resultado es el mismo en cualquier máquina, por cargada que esté.
 */
class SnapshotCaptureServiceTest {
    @AfterEach
    void clear() {
        SnapshotCaptureService.clearAll();
    }

    /** Un reloj que avanza {@code nanos} por cada bloque leído (y 1 ns cada vez que se mira, para que siempre avance). */
    private static LongSupplier clock(AtomicInteger reads, long nanos) {
        long[] looks = {0L};
        return () -> reads.get() * nanos + ++looks[0];
    }

    /** Un mundo de mentira de -64 a 319 que cuenta las lecturas (los bloques salen vacíos: aquí no importan). */
    private static World world(AtomicInteger reads) {
        return (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[]{World.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "getMinY" -> -64;
                    case "getMaxY" -> 319;
                    case "getBlock" -> {
                        reads.incrementAndGet();
                        yield null;
                    }
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == arguments[0];
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test
    void aBrushOfRadiusTwelveIsCapturedInOneTick() {
        AtomicInteger reads = new AtomicInteger();
        List<WorldSnapshot> done = new ArrayList<>();
        // Radio 12 + 1 de margen: 27 × 27 × 27 = 19 683 bloques, más que una porción (16 384). A 0,1 µs por bloque
        // son unos 2 ms: caben en el tick (5 ms) aunque no en una porción (1,5 ms).
        WorldSnapshot.Capture capture = WorldSnapshot.begin(world(reads), BlockVector3.at(0, 64, 0), 13, 13);
        assertEquals(19_683, capture.total());
        SnapshotCaptureService.submit(UUID.randomUUID(), capture, done::add, error -> {
            throw new AssertionError(error);
        });
        SnapshotCaptureService.tick(player -> true, clock(reads, 100L));
        assertTrue(capture.complete(), "en un tick: " + capture.captured() + " de " + capture.total());
        assertEquals(1, done.size());
        assertEquals(19_683, reads.get(), "cada bloque se lee una vez");
    }

    @Test
    void aSlowWorldStopsAtTheTickBudgetAndGoesOnTheNextTick() {
        // A 1 µs por bloque, en los 5 ms del tick caben unos 5 000: la misma foto tarda cuatro ticks.
        AtomicInteger reads = new AtomicInteger();
        List<WorldSnapshot> done = new ArrayList<>();
        WorldSnapshot.Capture capture = WorldSnapshot.begin(world(reads), BlockVector3.at(0, 64, 0), 13, 13);
        SnapshotCaptureService.submit(UUID.randomUUID(), capture, done::add, error -> {
            throw new AssertionError(error);
        });
        LongSupplier clock = clock(reads, 1_000L);
        SnapshotCaptureService.tick(player -> true, clock);
        int first = capture.captured();
        long budget = SnapshotCaptureService.MAX_NANOS_PER_TICK / 1_000L;
        assertTrue(first > budget * 9 / 10 && first <= budget + WorldSnapshot.Capture.CHECK_EVERY,
                "en el primer tick: " + first + " de " + budget);
        assertFalse(capture.complete());
        assertTrue(done.isEmpty(), "aún no hay foto");
        int ticks = 1;
        while (!capture.complete() && ticks < 10) {
            SnapshotCaptureService.tick(player -> true, clock);
            ticks++;
        }
        assertEquals(4, ticks, "19 683 bloques a unos 5 000 por tick");
        assertEquals(1, done.size());
        assertEquals(19_683, reads.get(), "cada bloque se lee una vez, aunque la foto se reparta entre ticks");
    }

    @Test
    void twoPlayersShareTheTickAndAnOfflineOneIsDropped() {
        AtomicInteger reads = new AtomicInteger();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID gone = UUID.randomUUID();
        List<UUID> done = new ArrayList<>();
        // Tres fotos de 21 × 21 × 21 = 9 261 bloques; a 0,1 µs por bloque, las dos de quien sigue conectado caben en
        // el mismo tick.
        SnapshotCaptureService.submit(first, WorldSnapshot.begin(world(reads), BlockVector3.at(0, 64, 0), 10, 10),
                snapshot -> done.add(first), error -> { });
        SnapshotCaptureService.submit(second, WorldSnapshot.begin(world(reads), BlockVector3.at(0, 64, 0), 10, 10),
                snapshot -> done.add(second), error -> { });
        SnapshotCaptureService.submit(gone, WorldSnapshot.begin(world(reads), BlockVector3.at(0, 64, 0), 10, 10),
                snapshot -> done.add(gone), error -> { });
        SnapshotCaptureService.tick(player -> !player.equals(gone), clock(reads, 100L));
        assertTrue(done.contains(first) && done.contains(second), "las dos fotos salen en el mismo tick");
        assertFalse(done.contains(gone));
        assertFalse(SnapshotCaptureService.isRunning(gone), "el que se fue no sigue esperando");
        assertEquals(2 * 9_261, reads.get(), "del que se fue no se lee nada");
    }

    /**
     * Mirar el reloj cuesta casi lo que leer un bloque de un chunk cargado (unas decenas de nanosegundos): la foto lo
     * mira cada {@value WorldSnapshot.Capture#CHECK_EVERY} bloques, como la lectura de la selección, y no en cada uno.
     */
    @Test
    void theCaptureDoesNotLookAtTheClockForEveryBlock() {
        AtomicInteger reads = new AtomicInteger();
        WorldSnapshot.Capture capture = WorldSnapshot.begin(world(reads), BlockVector3.at(0, 64, 0), 13, 13);
        int[] looks = {0};
        capture.step(Integer.MAX_VALUE, Long.MAX_VALUE, () -> {
            looks[0]++;
            return 0L;
        });
        assertTrue(capture.complete());
        assertTrue(looks[0] <= capture.total() / 32, looks[0] + " miradas al reloj para " + capture.total()
                + " bloques");
    }

    /** Un mundo cuyos chunks se sueltan en cuanto se lee otro; cuenta las cargas y da un estado por posición. */
    private static World unloading(int[] loads, Map<BlockVector3, BlockState> given) {
        long[] current = {Long.MIN_VALUE};
        return (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[]{World.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "getMinY" -> -64;
                    case "getMaxY" -> 319;
                    case "getBlock" -> {
                        BlockVector3 position = (BlockVector3) arguments[0];
                        long chunk = (long) (position.x() >> 4) << 32 | (position.z() >> 4) & 0xFFFFFFFFL;
                        if (chunk != current[0]) {
                            current[0] = chunk;
                            loads[0]++;
                        }
                        BlockState state = FakeStates.fake();
                        given.put(position, state);
                        yield state;
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    /**
     * La foto iba por capas de la caja entera: cada capa cruzaba todos sus chunks, y los que no estaban cargados (un
     * pincel grande a lo lejos) se cargaban en el hilo del servidor una vez por capa.
     */
    @Test
    void eachChunkIsReadInOneGoAndEveryBlockLandsInItsPlace() {
        int[] loads = {0};
        Map<BlockVector3, BlockState> given = new HashMap<>();
        // De -26 a 34 en X y Z: cinco chunks por lado.
        WorldSnapshot.Capture capture = WorldSnapshot.begin(unloading(loads, given), BlockVector3.at(4, 64, 4), 30, 8);
        while (!capture.complete()) {
            capture.step(1_000, Long.MAX_VALUE, () -> 0L);
        }
        assertEquals(25, loads[0], "cada chunk, una vez");
        assertEquals(61 * 17 * 61, given.size(), "cada bloque, una vez");
        WorldSnapshot snapshot = capture.finish();
        given.forEach((position, state) -> assertSame(state, snapshot.get(position.x(), position.y(), position.z()),
                position.toString()));
    }

    /** Pasar a otro chunk puede cargarlo: se mira el reloj antes, no a los 64 bloques. */
    @Test
    void aTickLoadsOneSlowChunkAtMost() {
        int[] loads = {0};
        WorldSnapshot.Capture capture = WorldSnapshot.begin(unloading(loads, new HashMap<>()),
                BlockVector3.at(4, 64, 4), 60, 0);
        // Cargar un chunk cuesta 10 ms y el tick da 5.
        int before = 0;
        while (!capture.complete()) {
            long start = loads[0] * 10_000_000L;
            capture.step(Integer.MAX_VALUE, start + 5_000_000L, () -> loads[0] * 10_000_000L);
            assertTrue(loads[0] - before <= 1, (loads[0] - before) + " chunks cargados en un tick");
            before = loads[0];
        }
    }

    /**
     * Lo que cuesta la foto de un pincel por bloque con el reloj de verdad, sobre un mundo de mentira cuyo
     * {@code getBlock} cuesta del orden de uno de verdad. Solo con {@code KOMAEDIT_BRUSH_BENCHMARK=<archivo>}.
     */
    @Test
    @EnabledIfEnvironmentVariable(named = "KOMAEDIT_BRUSH_BENCHMARK", matches = ".+")
    void captureCostPerBlock() throws IOException {
        AtomicInteger reads = new AtomicInteger();
        World world = world(reads);
        double best = Double.MAX_VALUE;
        for (int run = 0; run < 60; run++) {
            WorldSnapshot.Capture capture = WorldSnapshot.begin(world, BlockVector3.at(0, 64, 0), 12, 12);
            long start = System.nanoTime();
            while (!capture.complete()) {
                capture.step(SnapshotCaptureService.MAX_BLOCKS_PER_SLICE, Long.MAX_VALUE);
            }
            best = Math.min(best, (System.nanoTime() - start) / (double) capture.total());
        }
        String line = String.format(Locale.ROOT, "| Foto de 25 × 25 × 25 (15 625 bloques) | %.1f ns/bloque |",
                best);
        System.out.println(line);
        Files.writeString(Path.of(System.getenv("KOMAEDIT_BRUSH_BENCHMARK")), line + System.lineSeparator(),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }
}

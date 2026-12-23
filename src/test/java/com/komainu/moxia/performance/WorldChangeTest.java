package com.komainu.moxia.performance;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Un cálculo que acaba en el mismo tick en que su jugador cruza un portal ya ha dejado su resultado en la cola del
 * servidor cuando se cancela: corría después y se colocaba en la dimensión nueva.
 */
class WorldChangeTest {
    private static final UUID ANA = new UUID(0, 1);
    private static final UUID BEA = new UUID(0, 2);

    /** La cola del hilo del servidor: por orden de llegada. */
    private final Queue<Runnable> queue = new ArrayDeque<>();
    private final List<String> placed = new ArrayList<>();

    @AfterEach
    void clear() {
        WorldChange.clearAll();
    }

    private Runnable delivery(UUID player, String figure) {
        return () -> {
            try {
                WorldChange.requireSettled(player);
                placed.add(figure);
            } catch (IllegalStateException refused) {
                placed.add("no: " + figure);
            }
        };
    }

    private void drain() {
        while (!queue.isEmpty()) {
            queue.poll().run();
        }
    }

    @Test
    void whatWasAlreadyInTheQueueIsNotPlacedInTheNewWorld() {
        queue.add(delivery(ANA, "tubo"));
        queue.add(delivery(BEA, "puente"));
        WorldChange.left(ANA, queue::add, () -> placed.add("listo"));
        // Lo que pida ya en la dimensión nueva se calcula y llega después.
        queue.add(delivery(ANA, "torre"));
        drain();
        assertEquals(List.of("no: tubo", "puente", "listo", "torre"), placed);
    }

    @Test
    void changingTwiceWaitsForTheLastChange() {
        WorldChange.left(ANA, queue::add, () -> { });
        queue.add(delivery(ANA, "del primer mundo"));
        WorldChange.left(ANA, queue::add, () -> { });
        queue.add(delivery(ANA, "ya aquí"));
        drain();
        assertEquals(List.of("no: del primer mundo", "ya aquí"), placed);
    }

    @Test
    void leavingForgetsIt() {
        WorldChange.left(ANA, queue::add, () -> { });
        WorldChange.forget(ANA);
        assertDoesNotThrow(() -> WorldChange.requireSettled(ANA));
        drain();
        assertDoesNotThrow(() -> WorldChange.requireSettled(ANA));
    }
}

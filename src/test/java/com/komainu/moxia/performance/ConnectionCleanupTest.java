package com.komainu.moxia.performance;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Lo que el cliente sabe de un servidor no pasa al siguiente, y no se borra nada de lo que mande el nuevo. */
class ConnectionCleanupTest {
    private final ConnectionCleanup cleanup = new ConnectionCleanup();
    private final Object first = new Object();
    private final Object second = new Object();
    /** Lo último que contó el servidor. */
    private String told;
    private int cleaned;

    private void track() {
        cleanup.add("lo que contó el servidor", () -> {
            told = null;
            cleaned++;
        });
    }

    @Test
    void aCleanupThatFailsDoesNotStopTheOthers() {
        cleanup.add("holograma", () -> {
            throw new IllegalStateException("RenderSystem called from wrong thread");
        });
        track();
        cleanup.opened(first);
        told = "paletas del primero";
        cleanup.closed(first);
        cleanup.tick();
        assertNull(told);
    }

    @Test
    void whatTheNetworkThreadTellsIsCleanedInTheTick() throws InterruptedException {
        List<Thread> threads = new ArrayList<>();
        cleanup.opened(first);
        cleanup.add("holograma", () -> threads.add(Thread.currentThread()));
        Thread network = new Thread(() -> cleanup.closed(first), "Netty");
        network.start();
        network.join();
        assertEquals(List.of(), threads, "en el hilo de red no se toca nada");
        cleanup.tick();
        assertEquals(1, threads.size());
        assertSame(Thread.currentThread(), threads.getFirst());
        cleanup.tick();
        assertEquals(1, threads.size(), "una vez por desconexión");
    }

    @Test
    void theNextServerStartsCleanEvenIfNobodySaidGoodbye() {
        track();
        cleanup.opened(first);
        told = "permisos del primero";
        // Un proxy pasa al segundo sin desconectar.
        cleanup.opened(second);
        assertNull(told);
    }

    @Test
    void whatTheNewServerSentIsKept() {
        track();
        cleanup.opened(first);
        told = "permisos del primero";
        cleanup.closed(first);
        cleanup.opened(second);
        told = "permisos del segundo";
        // La desconexión del primero se atiende (o llega) con el segundo ya hablando.
        cleanup.tick();
        cleanup.closed(first);
        cleanup.tick();
        assertEquals("permisos del segundo", told);
        assertEquals(2, cleaned, "una por conexión abierta");
        cleanup.closed(second);
        cleanup.tick();
        assertNull(told);
    }
}

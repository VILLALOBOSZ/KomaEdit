package com.komainu.moxia.performance;

import com.komainu.moxia.KomaEditMod;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Lo que el cliente olvida al dejar un servidor, para que no pase al siguiente. Lógica pura: los eventos de Fabric se
 * los pasa {@code ClientLeave}.
 *
 * <ul>
 *     <li><b>En el hilo de render.</b> El aviso de la desconexión llega casi siempre desde el hilo de red, así que
 *     {@link #closed} solo lo apunta y se limpia en el siguiente {@link #tick}. Encolarlo no vale: Minecraft vacía su
 *     cola de tareas al salir y la limpieza se perdía.</li>
 *     <li><b>Cada una por su lado:</b> si una falla, las demás siguen.</li>
 *     <li><b>Otra vez al entrar.</b> {@link #opened} limpia al abrirse la conexión, antes de que el servidor pueda
 *     mandar nada por ella: no borra nada suyo, y vale para los proxies, que pasan de un servidor a otro sin avisar de
 *     la desconexión. Un aviso de la conexión anterior que llegue después ya no cuenta.</li>
 * </ul>
 */
public final class ConnectionCleanup {
    /** Lo que olvida una parte del mod. Corre en el hilo de render, y puede correr sin que haya nada que olvidar. */
    @FunctionalInterface
    public interface Step {
        void run();
    }

    private record Named(String what, Step step) {
    }

    private final List<Named> steps = new CopyOnWriteArrayList<>();
    private final AtomicReference<Object> ended = new AtomicReference<>();
    private Object current;

    /** @param what de qué es, para el registro si falla */
    public void add(String what, Step step) {
        steps.add(new Named(what, step));
    }

    /** Se abre una conexión (en el hilo de render, antes de recibir nada por ella). */
    public void opened(Object connection) {
        current = connection;
        run();
    }

    /** Se cerró una conexión; vale desde cualquier hilo. */
    public void closed(Object connection) {
        ended.set(connection);
    }

    /** Un tick del cliente: limpia si se cerró la conexión de ahora. */
    public void tick() {
        Object connection = ended.getAndSet(null);
        if (connection != null && connection == current) {
            current = null;
            run();
        }
    }

    private void run() {
        for (Named named : steps) {
            try {
                named.step().run();
            } catch (RuntimeException exception) {
                KomaEditMod.LOGGER.error("KomaEdit could not forget the last server: {}", named.what(), exception);
            }
        }
    }
}

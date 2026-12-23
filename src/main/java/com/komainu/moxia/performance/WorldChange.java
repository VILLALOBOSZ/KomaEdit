package com.komainu.moxia.performance;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * El hueco entre que un jugador cambia de dimensión y que corre lo que ya esperaba en la cola del servidor.
 *
 * <p>Al cambiar se cancela lo que se calcula ({@link AsyncEngine#cancel}), pero un cálculo que acaba en ese mismo tick
 * ya había dejado su resultado en la cola ({@code server.execute}): corría después, con el jugador en la dimensión
 * nueva, y se colocaba allí con las coordenadas de la otra. La cola va por orden, así que al cambiar se pone detrás una
 * señal: lo que llegue antes que ella es de la dimensión de antes y no se coloca ({@link #requireSettled}).</p>
 */
public final class WorldChange {
    private static final Map<UUID, Object> CHANGING = new ConcurrentHashMap<>();

    private WorldChange() {
    }

    /**
     * El jugador acaba de cambiar de dimensión, con lo que calculaba ya cancelado.
     *
     * @param settled lo que se hace cuando ya ha corrido todo lo que esperaba
     */
    public static void left(MinecraftServer server, UUID player, Runnable settled) {
        // send y no execute: desde el hilo del servidor, execute lo haría en el acto en vez de ponerlo en la cola.
        left(player, task -> server.send(new ServerTask(server.getTicks(), task)), settled);
    }

    static void left(UUID player, Consumer<Runnable> queue, Runnable settled) {
        Object change = new Object();
        CHANGING.put(player, change);
        queue.accept(() -> {
            // Si ha vuelto a cambiar entretanto, manda la señal del último cambio.
            if (CHANGING.remove(player, change)) {
                settled.run();
            }
        });
    }

    /** Lanza si lo que se quiere colocar es de un cálculo hecho para la dimensión de antes. */
    public static void requireSettled(UUID player) {
        if (CHANGING.containsKey(player)) {
            throw new IllegalStateException("Has cambiado de dimensión: lo que se calculaba para la otra no se coloca");
        }
    }

    public static void forget(UUID player) {
        CHANGING.remove(player);
    }

    public static void clearAll() {
        CHANGING.clear();
    }
}

package com.komainu.moxia.display;

import net.minecraft.network.packet.CustomPayload;

import java.util.List;
import java.util.function.Consumer;

/**
 * Lo que el editor de displays manda al servidor. Un paso con las flechas se ve al momento y se manda cuando se dejan
 * de pulsar ({@link #WAIT_MILLIS}), para que varios seguidos sean un solo {@code //undo}.
 */
public final class DisplayOutbox {
    public static final long WAIT_MILLIS = 250L;
    private final Consumer<CustomPayload> network;
    private DisplayPayloads.Edit nudge;
    private long nudgedAt;

    public DisplayOutbox(Consumer<CustomPayload> network) {
        this.network = network;
    }

    /** Un paso con las flechas: cómo quedan los displays movidos (sustituye al que aún no se ha mandado). */
    public void nudge(List<DisplayPayloads.Entry> moved, long now) {
        nudge = new DisplayPayloads.Edit(DisplayPayloads.Operation.NUDGE, moved);
        nudgedAt = now;
    }

    /** Si hay un paso que el servidor aún no conoce. */
    public boolean waiting() {
        return nudge != null;
    }

    public void tick(long now) {
        if (nudge != null && now - nudgedAt >= WAIT_MILLIS) {
            flush();
        }
    }

    /** Cualquier otra cosa: antes, el paso pendiente, que era de lo elegido hasta ahora. */
    public void send(CustomPayload payload) {
        flush();
        network.accept(payload);
    }

    /** Al desconectar: lo pendiente era de otro servidor. */
    public void clear() {
        nudge = null;
    }

    private void flush() {
        DisplayPayloads.Edit pending = nudge;
        nudge = null;
        if (pending != null) {
            network.accept(pending);
        }
    }
}

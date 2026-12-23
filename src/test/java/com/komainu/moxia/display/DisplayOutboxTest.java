package com.komainu.moxia.display;

import com.komainu.moxia.shape.Vec3;
import net.minecraft.network.packet.CustomPayload;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DisplayOutboxTest {
    private final List<CustomPayload> sent = new ArrayList<>();
    private final DisplayOutbox outbox = new DisplayOutbox(sent::add);

    private static List<DisplayPayloads.Entry> moved(int id, double x) {
        return List.of(new DisplayPayloads.Entry(id, new DisplayPose(new Vec3(x, 64, 0), 0, 0,
                DisplayPose.ZERO, Quat.IDENTITY, DisplayPose.ONE, Quat.IDENTITY, DisplayPose.Billboard.FIXED)));
    }

    private static CustomPayload nudge(List<DisplayPayloads.Entry> moved) {
        return new DisplayPayloads.Edit(DisplayPayloads.Operation.NUDGE, moved);
    }

    @Test
    void severalStepsInARowAreSentOnce() {
        outbox.nudge(moved(7, 1), 0);
        outbox.nudge(moved(7, 2), 100);
        outbox.tick(300);
        assertTrue(sent.isEmpty(), "aún se está pulsando");
        assertTrue(outbox.waiting());
        outbox.tick(350);
        assertEquals(List.of(nudge(moved(7, 2))), sent);
        assertFalse(outbox.waiting());
        outbox.tick(1_000);
        assertEquals(1, sent.size());
    }

    /** Elegir otro display justo después de una flecha: el paso era del de antes y tiene que llegar antes. */
    @Test
    void anythingElseSendsThePendingStepFirst() {
        CustomPayload pick = new DisplayPayloads.Pick(9, DisplaySelection.Mode.REPLACE, false);
        outbox.nudge(moved(7, 1), 0);
        outbox.send(pick);
        outbox.tick(300);
        assertEquals(List.of(nudge(moved(7, 1)), pick), sent);
    }

    @Test
    void whatWasPendingForAnotherServerIsForgotten() {
        outbox.nudge(moved(7, 1), 0);
        outbox.clear();
        outbox.tick(1_000);
        assertTrue(sent.isEmpty());
    }
}

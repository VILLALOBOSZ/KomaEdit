package com.komainu.moxia.capability;

import org.junit.jupiter.api.Test;

import java.util.OptionalInt;

import static com.komainu.moxia.capability.CapabilityRules.NORMAL_FLY_SPEED;
import static com.komainu.moxia.capability.CapabilityRules.UNKNOWN_FLY_SPEED;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * La velocidad de vuelo solo se ponía al cambiarla y al entrar: tras morir se quedaba en la normal aunque el menú
 * dijera ×3, y al quitar el permiso se seguía volando a ×3 hasta salir.
 */
class FlySpeedChangeTest {
    private static final CapabilityLimits LIMITS = CapabilityLimits.DEFAULT;

    @Test
    void afterDyingItIsPutBack() {
        assertEquals(OptionalInt.of(30), CapabilityRules.flySpeedChange(30, true, LIMITS, NORMAL_FLY_SPEED));
    }

    @Test
    void losingThePermissionGoesBackToNormalAndRegainingItRestoresIt() {
        assertEquals(OptionalInt.of(NORMAL_FLY_SPEED), CapabilityRules.flySpeedChange(30, false, LIMITS, 30));
        assertEquals(OptionalInt.empty(), CapabilityRules.flySpeedChange(30, false, LIMITS, NORMAL_FLY_SPEED));
        assertEquals(OptionalInt.of(30), CapabilityRules.flySpeedChange(30, true, LIMITS, NORMAL_FLY_SPEED));
    }

    @Test
    void whatIsAlreadyPutIsLeftAlone() {
        assertEquals(OptionalInt.empty(), CapabilityRules.flySpeedChange(30, true, LIMITS, 30));
        assertEquals(OptionalInt.empty(),
                CapabilityRules.flySpeedChange(NORMAL_FLY_SPEED, true, LIMITS, NORMAL_FLY_SPEED),
                "quien no la ha cambiado puede llevar la de otro mod");
    }

    @Test
    void onJoiningItIsAlwaysPut() {
        assertEquals(OptionalInt.of(30), CapabilityRules.flySpeedChange(30, true, LIMITS, UNKNOWN_FLY_SPEED));
        assertEquals(OptionalInt.of(NORMAL_FLY_SPEED),
                CapabilityRules.flySpeedChange(30, false, LIMITS, UNKNOWN_FLY_SPEED));
    }

    @Test
    void aLowerServerCapCounts() {
        assertEquals(OptionalInt.of(LIMITS.maxFlySpeed()),
                CapabilityRules.flySpeedChange(LIMITS.maxFlySpeed() + 50, true, LIMITS, NORMAL_FLY_SPEED));
    }
}

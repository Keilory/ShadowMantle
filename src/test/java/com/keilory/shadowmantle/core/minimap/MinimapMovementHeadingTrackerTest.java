package com.keilory.shadowmantle.core.minimap;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MinimapMovementHeadingTrackerTest {
    private static final UUID PLAYER = UUID.fromString(
            "00000000-0000-0000-0000-000000000001");

    @Test
    void followsActualEastwardMovementEvenWhenYawFacesAnotherDirection() {
        MinimapMovementHeadingTracker tracker = new MinimapMovementHeadingTracker();
        tracker.update(PLAYER, 0.0, 0.0, 0.0f, 0L);

        double heading = tracker.update(PLAYER, 1.0, 0.0, 0.0f, 50_000_000L);

        assertEquals(90.0, heading, 1.0E-9);
    }

    @Test
    void followsDiagonalAndNorthSouthMovement() {
        MinimapMovementHeadingTracker tracker = new MinimapMovementHeadingTracker();
        tracker.update(PLAYER, 0.0, 0.0, 0.0f, 0L);
        assertEquals(135.0,
                tracker.update(PLAYER, 1.0, 1.0, 0.0f, 50_000_000L), 1.0E-9);

        tracker.update(PLAYER, 1.0, 1.0, 0.0f, 100_000_000L);
        assertEquals(0.0,
                tracker.update(PLAYER, 1.0, 0.0, 90.0f, 150_000_000L), 1.0E-9);
        tracker.update(PLAYER, 1.0, 0.0, 90.0f, 200_000_000L);
        assertEquals(180.0,
                tracker.update(PLAYER, 1.0, 1.0, 90.0f, 250_000_000L), 1.0E-9);
    }

    @Test
    void keepsLastTravelDirectionBrieflyThenFallsBackToFacingYaw() {
        MinimapMovementHeadingTracker tracker = new MinimapMovementHeadingTracker();
        tracker.update(PLAYER, 0.0, 0.0, 0.0f, 0L);
        assertEquals(90.0,
                tracker.update(PLAYER, 1.0, 0.0, 0.0f, 50_000_000L), 1.0E-9);

        assertEquals(90.0,
                tracker.update(PLAYER, 1.0, 0.0, 180.0f, 200_000_000L), 1.0E-9);
        assertEquals(0.0,
                tracker.update(PLAYER, 1.0, 0.0, -180.0f, 400_000_000L), 1.0E-9);
    }

    @Test
    void resetsHeadingWhenLocalPlayerChanges() {
        MinimapMovementHeadingTracker tracker = new MinimapMovementHeadingTracker();
        tracker.update(PLAYER, 0.0, 0.0, 0.0f, 0L);

        UUID nextPlayer = UUID.fromString("00000000-0000-0000-0000-000000000002");
        assertEquals(270.0,
                tracker.update(nextPlayer, 50.0, 50.0, 90.0f, 10_000_000L), 1.0E-9);
    }
}

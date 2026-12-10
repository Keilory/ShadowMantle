package com.keilory.shadowmantle.core.minimap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinimapPositionSmootherTest {
    private static final String MAP_ID = "magical-map";
    private static final String DIMENSION = "minecraft:the_nether";

    @Test
    void easesAlongTheSegmentInsteadOfJumpingToTheNewPosition() {
        MinimapPositionSmoother smoother = new MinimapPositionSmoother();
        smoother.update(20.0, 30.0, MAP_ID, DIMENSION,
                true, 5, 6, 116, 1_000_000_000L);

        MinimapPositionSmoother.Position first = smoother.update(
                30.0, 50.0, MAP_ID, DIMENSION,
                true, 5, 6, 116, 1_050_000_000L);

        assertTrue(first.x() > 20.0 && first.x() < 30.0);
        assertTrue(first.z() > 30.0 && first.z() < 50.0);
        // Both axes advance by the same fraction, so the first leg is a straight line.
        assertEquals((first.x() - 20.0) / 10.0,
                (first.z() - 30.0) / 20.0, 1.0E-9);
    }

    @Test
    void continuesMovingSmoothlyTowardTheLatestTarget() {
        MinimapPositionSmoother smoother = new MinimapPositionSmoother();
        smoother.update(0.0, 0.0, MAP_ID, DIMENSION,
                true, 5, 6, 116, 1_000_000_000L);

        MinimapPositionSmoother.Position first = smoother.update(
                12.0, 0.0, MAP_ID, DIMENSION,
                true, 5, 6, 116, 1_050_000_000L);
        MinimapPositionSmoother.Position second = smoother.update(
                12.0, 0.0, MAP_ID, DIMENSION,
                true, 5, 6, 116, 1_100_000_000L);

        assertTrue(second.x() > first.x());
        assertTrue(second.x() < 12.0);
        assertEquals(0.0, second.z(), 1.0E-9);
    }

    @Test
    void snapsOnTeleportOrMapCalibrationChange() {
        MinimapPositionSmoother smoother = new MinimapPositionSmoother();
        smoother.update(0.0, 0.0, MAP_ID, DIMENSION,
                true, 5, 6, 116, 1_000_000_000L);

        MinimapPositionSmoother.Position teleport = smoother.update(
                60.0, 0.0, MAP_ID, DIMENSION,
                true, 5, 6, 116, 1_050_000_000L);
        assertEquals(60.0, teleport.x(), 1.0E-9);

        MinimapPositionSmoother.Position newCalibration = smoother.update(
                12.0, 8.0, MAP_ID, DIMENSION,
                true, 25, 6, 116, 1_100_000_000L);
        assertEquals(12.0, newCalibration.x(), 1.0E-9);
        assertEquals(8.0, newCalibration.z(), 1.0E-9);
    }

    @Test
    void snapsAfterLongRenderPauseInsteadOfSlowlyChasingOldPosition() {
        MinimapPositionSmoother smoother = new MinimapPositionSmoother();
        smoother.update(0.0, 0.0, MAP_ID, DIMENSION,
                true, 5, 6, 116, 1_000_000_000L);

        MinimapPositionSmoother.Position afterPause = smoother.update(
                8.0, 4.0, MAP_ID, DIMENSION,
                true, 5, 6, 116, 1_500_000_000L);

        assertEquals(8.0, afterPause.x(), 1.0E-9);
        assertEquals(4.0, afterPause.z(), 1.0E-9);
    }
}

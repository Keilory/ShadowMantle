package com.keilory.shadowmantle.core.minimap;

import java.util.UUID;

/**
 * Derives the local player's travel heading from rendered world-position
 * changes. This is more reliable for the client player than depending on
 * Entity velocity, which can be zeroed between local movement updates.
 */
public final class MinimapMovementHeadingTracker {
    private static final double MIN_MOVEMENT_SQUARED = 1.0E-5;
    private static final long STATIONARY_FALLBACK_NANOS = 300_000_000L;

    private UUID playerId;
    private boolean initialized;
    private double previousX;
    private double previousZ;
    private double lastMovementHeading;
    private long lastMovementNanos;

    public double update(UUID currentPlayerId, double x, double z,
                         float fallbackYaw, long nowNanos) {
        if (!initialized || !java.util.Objects.equals(playerId, currentPlayerId)) {
            playerId = currentPlayerId;
            initialized = true;
            previousX = x;
            previousZ = z;
            lastMovementHeading = MinimapTransform.playerHeading(fallbackYaw);
            lastMovementNanos = nowNanos;
            return lastMovementHeading;
        }

        double deltaX = x - previousX;
        double deltaZ = z - previousZ;
        previousX = x;
        previousZ = z;

        if (deltaX * deltaX + deltaZ * deltaZ >= MIN_MOVEMENT_SQUARED) {
            lastMovementHeading = MinimapTransform.movementHeading(deltaX, deltaZ, fallbackYaw);
            lastMovementNanos = nowNanos;
        } else if (nowNanos - lastMovementNanos > STATIONARY_FALLBACK_NANOS) {
            lastMovementHeading = MinimapTransform.playerHeading(fallbackYaw);
        }

        return lastMovementHeading;
    }

    public void reset() {
        playerId = null;
        initialized = false;
        previousX = 0.0;
        previousZ = 0.0;
        lastMovementHeading = 0.0;
        lastMovementNanos = 0L;
    }
}

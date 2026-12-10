package com.keilory.shadowmantle.core.minimap;

/**
 * Smooths the local marker in map-texture space so discrete map updates do not
 * make the arrow jump. A short exponential ease follows the newest target
 * without overshooting; map changes and large teleports reset immediately.
 */
public final class MinimapPositionSmoother {
    private static final double RESPONSE_TIME_SECONDS = 0.09;
    private static final double MAX_SMOOTHED_DISTANCE = 48.0;
    private static final double MAX_SMOOTHED_DISTANCE_SQUARED =
            MAX_SMOOTHED_DISTANCE * MAX_SMOOTHED_DISTANCE;
    private static final long MAX_SAMPLE_GAP_NANOS = 350_000_000L;
    private static final long MAX_STEP_NANOS = 100_000_000L;
    private static final double SETTLED_DISTANCE_SQUARED = 1.0E-6;

    private boolean initialized;
    private double x;
    private double z;
    private long lastUpdateNanos;

    private String mapId = "";
    private String dimensionId = "";
    private boolean dungeonMap;
    private int mapOriginX;
    private int mapOriginZ;
    private int mapRegionSize;

    public Position update(double targetX, double targetZ,
                           String currentMapId, String currentDimensionId,
                           boolean currentDungeonMap,
                           int currentMapOriginX, int currentMapOriginZ,
                           int currentMapRegionSize, long nowNanos) {
        String safeMapId = currentMapId == null ? "" : currentMapId;
        String safeDimensionId = currentDimensionId == null ? "" : currentDimensionId;
        boolean mapChanged = !safeMapId.equals(mapId)
                || !safeDimensionId.equals(dimensionId)
                || currentDungeonMap != dungeonMap
                || currentMapOriginX != mapOriginX
                || currentMapOriginZ != mapOriginZ
                || currentMapRegionSize != mapRegionSize;

        if (!initialized || mapChanged || nowNanos <= lastUpdateNanos) {
            resetTo(targetX, targetZ, safeMapId, safeDimensionId,
                    currentDungeonMap, currentMapOriginX, currentMapOriginZ,
                    currentMapRegionSize, nowNanos);
            return new Position(x, z);
        }

        double deltaX = targetX - x;
        double deltaZ = targetZ - z;
        double distanceSquared = deltaX * deltaX + deltaZ * deltaZ;
        long elapsedNanos = nowNanos - lastUpdateNanos;

        // A teleport or a long pause is a new starting point, not a path to animate.
        if (distanceSquared > MAX_SMOOTHED_DISTANCE_SQUARED
                || elapsedNanos > MAX_SAMPLE_GAP_NANOS) {
            resetTo(targetX, targetZ, safeMapId, safeDimensionId,
                    currentDungeonMap, currentMapOriginX, currentMapOriginZ,
                    currentMapRegionSize, nowNanos);
            return new Position(x, z);
        }

        double elapsedSeconds = Math.min(elapsedNanos, MAX_STEP_NANOS) / 1_000_000_000.0;
        double progress = 1.0 - Math.exp(-elapsedSeconds / RESPONSE_TIME_SECONDS);
        x += deltaX * progress;
        z += deltaZ * progress;
        lastUpdateNanos = nowNanos;

        double remainingX = targetX - x;
        double remainingZ = targetZ - z;
        if (remainingX * remainingX + remainingZ * remainingZ
                <= SETTLED_DISTANCE_SQUARED) {
            x = targetX;
            z = targetZ;
        }

        return new Position(x, z);
    }

    public void reset() {
        initialized = false;
        x = 0.0;
        z = 0.0;
        lastUpdateNanos = 0L;
        mapId = "";
        dimensionId = "";
        dungeonMap = false;
        mapOriginX = 0;
        mapOriginZ = 0;
        mapRegionSize = 0;
    }

    private void resetTo(double targetX, double targetZ,
                         String currentMapId, String currentDimensionId,
                         boolean currentDungeonMap,
                         int currentMapOriginX, int currentMapOriginZ,
                         int currentMapRegionSize, long nowNanos) {
        initialized = true;
        x = targetX;
        z = targetZ;
        lastUpdateNanos = nowNanos;
        mapId = currentMapId;
        dimensionId = currentDimensionId;
        dungeonMap = currentDungeonMap;
        mapOriginX = currentMapOriginX;
        mapOriginZ = currentMapOriginZ;
        mapRegionSize = currentMapRegionSize;
    }

    public record Position(double x, double z) {
    }
}

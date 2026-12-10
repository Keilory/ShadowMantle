package com.keilory.shadowmantle.core.minimap;

/**
 * Shared coordinate conversions for vanilla map pixels, Hypixel dungeon-grid
 * coordinates, and screen space.
 */
public final class MinimapTransform {
    public static final double DUNGEON_WORLD_MIN = -200.0;
    public static final double DUNGEON_WORLD_MAX = -10.0;
    public static final double DUNGEON_CANVAS_MAX = 125.0;

    private MinimapTransform() { }

    public static double mapPixelX(int decorationX) {
        return 64.0 + decorationX / 2.0;
    }

    public static double mapPixelZ(int decorationZ) {
        return 64.0 + decorationZ / 2.0;
    }

    public static double blocksPerMapPixel(int mapScale) {
        return 1 << Math.max(0, Math.min(4, mapScale));
    }

    public static double worldDeltaToMapPixels(double worldDelta, int mapScale) {
        return worldDelta / blocksPerMapPixel(mapScale);
    }

    /** Minecraft yaw 0 faces south; headings are clockwise from screen-up. */
    public static double playerHeading(float yawDegrees) {
        return normalizeDegrees(180.0 + yawDegrees);
    }

    /** Hypixel party map decorations use the same 16-step icon with a 180° sprite offset. */
    public static double dungeonDecorationHeading(int rotation) {
        return normalizeDegrees(180.0 + Math.floorMod(rotation, 16) * 22.5);
    }

    /** Vanilla map decoration heading, without the Hypixel party-icon sprite offset. */
    public static double decorationHeading(int rotation) {
        return normalizeDegrees(Math.floorMod(rotation, 16) * 22.5);
    }

    public static double playerUpRotation(float playerYawDegrees) {
        return -playerHeading(playerYawDegrees);
    }

    public static double playerUpRotationFromHeading(double headingDegrees) {
        return -normalizeDegrees(headingDegrees);
    }

    /**
     * Converts a live dungeon world coordinate into the fixed 0..125 map
     * coordinate space used by Hypixel dungeon maps.
     */
    public static double dungeonWorldToCanvas(double worldCoordinate) {
        return clamp((worldCoordinate - DUNGEON_WORLD_MIN)
                * DUNGEON_CANVAS_MAX / (DUNGEON_WORLD_MAX - DUNGEON_WORLD_MIN),
                0.0, DUNGEON_CANVAS_MAX);
    }

    /** Converts live dungeon movement into pixels of the currently calibrated texture crop. */
    public static double dungeonWorldDeltaToTexturePixels(double worldDelta,
                                                          double mapPixelsPerBlock,
                                                          int mapRegionSize) {
        return worldDelta * mapPixelsPerBlock * 128.0 / Math.max(1, mapRegionSize);
    }

    /** MapDecoration stores a signed half-pixel offset from the 128x128 map centre. */
    public static double dungeonDecorationToCanvas(int decorationCoordinate,
                                                   int mapOrigin, int mapRegionSize) {
        double mapPixel = (decorationCoordinate + 128) >> 1;
        return clamp((mapPixel - mapOrigin) * DUNGEON_CANVAS_MAX
                / Math.max(1.0, mapRegionSize), 0.0, DUNGEON_CANVAS_MAX);
    }

    /** Converts the calibrated 0..125 dungeon canvas into the normalized 128px texture. */
    public static double dungeonCanvasToTexturePixel(double canvasCoordinate) {
        return clamp(canvasCoordinate, 0.0, DUNGEON_CANVAS_MAX) * 128.0 / DUNGEON_CANVAS_MAX;
    }

    /** Converts a raw map coordinate into the calibrated 128px dungeon texture. */
    public static double dungeonMapPixelToTexturePixel(double mapPixel,
                                                       int mapOrigin, int mapRegionSize) {
        return clamp((mapPixel - mapOrigin) * 128.0
                / Math.max(1.0, mapRegionSize), 0.0, 128.0);
    }

    /** Projects the normalized dungeon canvas back into the source MapState image. */
    public static double dungeonCanvasToMapPixel(double canvasCoordinate,
                                                 int mapOrigin, int mapRegionSize) {
        return mapOrigin + clamp(canvasCoordinate, 0.0, DUNGEON_CANVAS_MAX)
                * mapRegionSize / DUNGEON_CANVAS_MAX;
    }

    public static double interpolateMarkerPixel(double mapPixel, double currentWorldCoordinate,
                                                 double capturedWorldCoordinate, int mapScale) {
        return mapPixel + worldDeltaToMapPixels(
                currentWorldCoordinate - capturedWorldCoordinate, mapScale);
    }

    /** Compatibility helper for older callers. */
    public static double focusPixel(double mapPixel, double currentWorldCoordinate,
                                    double capturedWorldCoordinate, int mapScale) {
        return interpolateMarkerPixel(mapPixel, currentWorldCoordinate,
                capturedWorldCoordinate, mapScale);
    }

    public static double screenX(double screenCenterX, double deltaMapX, double deltaMapZ,
                                 double pixelsPerMapPixel, double mapRotationCos,
                                 double mapRotationSin) {
        double x = deltaMapX * pixelsPerMapPixel;
        double z = deltaMapZ * pixelsPerMapPixel;
        return screenCenterX + x * mapRotationCos - z * mapRotationSin;
    }

    public static double screenY(double screenCenterY, double deltaMapX, double deltaMapZ,
                                 double pixelsPerMapPixel, double mapRotationCos,
                                 double mapRotationSin) {
        double x = deltaMapX * pixelsPerMapPixel;
        double z = deltaMapZ * pixelsPerMapPixel;
        return screenCenterY + x * mapRotationSin + z * mapRotationCos;
    }

    public static double screenHeading(double worldHeading, double mapRotationDegrees) {
        return normalizeDegrees(worldHeading + mapRotationDegrees);
    }

    public static double relativeHeading(double worldHeading, double mapRotationDegrees) {
        return screenHeading(worldHeading, mapRotationDegrees);
    }

    public static double movementHeading(double velocityX, double velocityZ, float fallbackYaw) {
        if (velocityX * velocityX + velocityZ * velocityZ < 1.0E-10) {
            return playerHeading(fallbackYaw);
        }
        return normalizeDegrees(Math.toDegrees(Math.atan2(velocityX, -velocityZ)));
    }

    public static double angularDistance(double firstDegrees, double secondDegrees) {
        double difference = Math.abs(normalizeDegrees(firstDegrees)
                - normalizeDegrees(secondDegrees));
        return Math.min(difference, 360.0 - difference);
    }

    public static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    public static double normalizeDegrees(double degrees) {
        double normalized = degrees % 360.0;
        return normalized < 0.0 ? normalized + 360.0 : normalized;
    }
}

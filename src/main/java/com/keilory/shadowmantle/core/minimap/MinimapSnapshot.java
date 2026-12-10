package com.keilory.shadowmantle.core.minimap;

import java.util.List;

/**
 * Immutable client-thread snapshot. The colour array is owned by the cache and
 * treated as read-only by consumers.
 */
public record MinimapSnapshot(
        String mapId,
        String dimensionId,
        int scale,
        byte[] colors,
        List<MinimapMarker> markers,
        int focusMarkerIndex,
        double playerX,
        double playerZ,
        float playerYaw,
        long colorRevision,
        boolean dungeonMap,
        int mapOriginX,
        int mapOriginZ,
        int mapRegionSize,
        double mapPixelsPerBlock
) {
    /** Compatibility constructor for callers without dungeon calibration metadata. */
    public MinimapSnapshot(String mapId, String dimensionId, int scale, byte[] colors,
                           List<MinimapMarker> markers, int focusMarkerIndex,
                           double playerX, double playerZ, float playerYaw,
                           long colorRevision) {
        this(mapId, dimensionId, scale, colors, markers, focusMarkerIndex,
                playerX, playerZ, playerYaw, colorRevision, false, 0, 0, 128,
                1.0 / MinimapTransform.blocksPerMapPixel(scale));
    }

    /** Compatibility constructor for callers that supply dungeon crop metadata. */
    public MinimapSnapshot(String mapId, String dimensionId, int scale, byte[] colors,
                           List<MinimapMarker> markers, int focusMarkerIndex,
                           double playerX, double playerZ, float playerYaw,
                           long colorRevision, boolean dungeonMap,
                           int mapOriginX, int mapOriginZ, int mapRegionSize) {
        this(mapId, dimensionId, scale, colors, markers, focusMarkerIndex,
                playerX, playerZ, playerYaw, colorRevision, dungeonMap,
                mapOriginX, mapOriginZ, mapRegionSize,
                dungeonMap ? 20.0 / 32.0
                        : 1.0 / MinimapTransform.blocksPerMapPixel(scale));
    }

    public MinimapSnapshot {
        mapId = mapId == null ? "" : mapId;
        dimensionId = dimensionId == null ? "" : dimensionId;
        scale = Math.max(0, Math.min(4, scale));
        markers = markers == null ? List.of() : List.copyOf(markers);
        focusMarkerIndex = focusMarkerIndex >= 0 && focusMarkerIndex < markers.size()
                ? focusMarkerIndex : -1;
        mapOriginX = Math.max(0, Math.min(127, mapOriginX));
        mapOriginZ = Math.max(0, Math.min(127, mapOriginZ));
        mapRegionSize = Math.max(1, Math.min(256, mapRegionSize));
        if (!dungeonMap) {
            mapOriginX = 0;
            mapOriginZ = 0;
            mapRegionSize = 128;
        }
        if (!Double.isFinite(mapPixelsPerBlock) || mapPixelsPerBlock <= 0.0) {
            mapPixelsPerBlock = 1.0 / MinimapTransform.blocksPerMapPixel(scale);
        }
    }

    public MinimapMarker focusMarker() {
        return focusMarkerIndex < 0 ? null : markers.get(focusMarkerIndex);
    }

    public MinimapMarker localPlayerMarker() {
        for (MinimapMarker marker : markers) {
            if (marker.localPlayer()) return marker;
        }
        return null;
    }
}

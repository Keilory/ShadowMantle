package com.keilory.shadowmantle.core.minimap;

import java.util.Arrays;

/** Retains the latest valid snapshot and reuses pixel storage when only markers move. */
public final class MinimapDataCache {
    private MinimapSnapshot current;
    private long nextColorRevision;

    public void publish(MinimapSnapshot incoming) {
        if (incoming == null) return;

        boolean colorsChanged = current == null
                || !current.mapId().equals(incoming.mapId())
                || !Arrays.equals(current.colors(), incoming.colors());

        byte[] retainedColors = colorsChanged ? incoming.colors() : current.colors();
        long revision = colorsChanged ? ++nextColorRevision : current.colorRevision();
        current = new MinimapSnapshot(
                incoming.mapId(),
                incoming.dimensionId(),
                incoming.scale(),
                retainedColors,
                incoming.markers(),
                incoming.focusMarkerIndex(),
                incoming.playerX(),
                incoming.playerZ(),
                incoming.playerYaw(),
                revision,
                incoming.dungeonMap(),
                incoming.mapOriginX(),
                incoming.mapOriginZ(),
                incoming.mapRegionSize(),
                incoming.mapPixelsPerBlock()
        );
    }

    public MinimapSnapshot snapshot() {
        return current;
    }

    public void clear() {
        current = null;
    }
}

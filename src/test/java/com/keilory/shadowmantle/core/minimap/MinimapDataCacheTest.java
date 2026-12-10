package com.keilory.shadowmantle.core.minimap;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MinimapDataCacheTest {
    @Test
    void reusesPixelBufferWhenOnlyPlayerDecorationsChange() {
        MinimapDataCache cache = new MinimapDataCache();
        byte[] firstColors = new byte[] {1, 2, 3};
        cache.publish(snapshot("map-1", firstColors, 1.0, List.of()));
        MinimapSnapshot first = cache.snapshot();

        cache.publish(snapshot("map-1", new byte[] {1, 2, 3}, 2.0, List.of()));
        MinimapSnapshot second = cache.snapshot();

        assertSame(first.colors(), second.colors());
        assertEquals(first.colorRevision(), second.colorRevision());
        assertEquals(2.0, second.playerX());
    }

    @Test
    void incrementsPixelRevisionWhenMapChanges() {
        MinimapDataCache cache = new MinimapDataCache();
        cache.publish(snapshot("map-1", new byte[] {1, 2}, 0.0, List.of()));
        long firstRevision = cache.snapshot().colorRevision();

        cache.publish(snapshot("map-1", new byte[] {1, 3}, 0.0, List.of()));

        assertTrue(cache.snapshot().colorRevision() > firstRevision);
    }

    @Test
    void retainsDungeonMapCalibrationAlongsideCachedPixels() {
        MinimapDataCache cache = new MinimapDataCache();
        byte[] colors = new byte[] {1, 2};
        cache.publish(snapshot("magical-map", colors, -50.0, List.of()));
        byte[] cachedColors = cache.snapshot().colors();

        MinimapSnapshot incoming = new MinimapSnapshot(
                "magical-map", "minecraft:the_nether", 0, new byte[] {1, 2},
                List.of(), -1, -50.0, -60.0, 90.0f, 0L,
                true, 12, 24, 116);
        cache.publish(incoming);

        MinimapSnapshot cached = cache.snapshot();
        assertSame(cachedColors, cached.colors());
        assertTrue(cached.dungeonMap());
        assertEquals(12, cached.mapOriginX());
        assertEquals(24, cached.mapOriginZ());
        assertEquals(116, cached.mapRegionSize());
    }

    @Test
    void retainsDungeonMapPixelsPerBlockAlongsideCalibration() {
        MinimapDataCache cache = new MinimapDataCache();
        MinimapMarker local = new MinimapMarker(
                "frame", "", 0, 0, 0, MinimapMarker.Type.LOCAL_PLAYER);
        MinimapSnapshot incoming = new MinimapSnapshot(
                "magical-map", "minecraft:the_nether", 0, new byte[] {1, 2},
                List.of(local), 0, -50.0, -60.0, 90.0f, 0L,
                true, 12, 24, 116, 22.0 / 32.0);

        cache.publish(incoming);

        assertEquals(22.0 / 32.0, cache.snapshot().mapPixelsPerBlock(), 1.0E-9);
        assertEquals(local, cache.snapshot().localPlayerMarker());
    }

    @Test
    void clearPreventsSnapshotsFromPreviousWorldBeingReused() {
        MinimapDataCache cache = new MinimapDataCache();
        cache.publish(snapshot("map-1", new byte[] {1}, 0.0, List.of()));
        cache.clear();
        assertNull(cache.snapshot());
    }

    private static MinimapSnapshot snapshot(String mapId, byte[] colors,
                                            double playerX, List<MinimapMarker> markers) {
        return new MinimapSnapshot(mapId, "minecraft:overworld", 0,
                colors, markers, -1, playerX, 0.0, 0.0f, 0L);
    }
}

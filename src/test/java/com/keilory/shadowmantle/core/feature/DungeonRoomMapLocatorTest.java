package com.keilory.shadowmantle.core.feature;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class DungeonRoomMapLocatorTest {
    private static final int MAP_SIZE = 128;

    @Test
    void groupsAdjacentSegmentsOfOneLogicalRoom() {
        byte[] colors = baseMap();
        fill(colors, 32, 32, 8, 8, 66);
        fill(colors, 44, 32, 8, 8, 66);
        // The connecting pixels at the shared room boundary identify the
        // segments as one 1x2 room, as on the dungeon map.
        fill(colors, 40, 32, 4, 1, 66);

        DungeonRoomMapLocator.Location first = DungeonRoomMapLocator.locate(colors, 35, 35);
        DungeonRoomMapLocator.Location second = DungeonRoomMapLocator.locate(colors, 47, 35);

        assertNotNull(first);
        assertNotNull(second);
        assertEquals(2, first.segmentCount());
        assertEquals(2, second.segmentCount());
        assertEquals(0, first.offsetX());
        assertEquals(1, second.offsetX());
        assertEquals(first.minRoomX(), second.minRoomX());
        assertEquals(first.minRoomZ(), second.minRoomZ());
        assertEquals(66, first.roomColor());
        assertEquals(66, second.roomColor());
    }

    @Test
    void findsEntranceWhenPlayerPixelDoesNotShareTheFixedTenPixelSearchPhase() {
        byte[] colors = baseMap();
        fill(colors, 32, 32, 8, 8, 66);

        // The 10px search sequence from (38, 38) skips the 20..27 entrance tile.
        DungeonRoomMapLocator.Location location = DungeonRoomMapLocator.locate(colors, 38, 38);

        assertNotNull(location);
        assertEquals(32, location.roomX());
        assertEquals(32, location.roomZ());
        assertEquals(66, location.roomColor());
    }

    @Test
    void keepsSeparateRoomsSeparateEvenWhenTheyShareACategory() {
        byte[] colors = baseMap();
        fill(colors, 32, 32, 8, 8, 66);
        fill(colors, 56, 32, 8, 8, 66);

        DungeonRoomMapLocator.Location location = DungeonRoomMapLocator.locate(colors, 57, 35);

        assertNotNull(location);
        assertEquals(1, location.segmentCount());
        assertEquals(0, location.offsetX());
    }

    @Test
    void rejectsMapsWithoutAnEntranceAnchor() {
        byte[] colors = new byte[MAP_SIZE * MAP_SIZE];
        fill(colors, 32, 32, 8, 8, 66);

        assertNull(DungeonRoomMapLocator.locate(colors, 35, 35));
    }

    private static byte[] baseMap() {
        byte[] colors = new byte[MAP_SIZE * MAP_SIZE];
        fill(colors, 20, 20, 8, 8, 30);
        return colors;
    }

    private static void fill(byte[] colors, int x, int z,
                             int width, int height, int color) {
        for (int row = z; row < z + height; row++) {
            for (int column = x; column < x + width; column++) {
                colors[row * MAP_SIZE + column] = (byte) color;
            }
        }
    }

    @Test
    void countsLogicalRoomsAndMergesMultiSegmentRooms() {
        byte[] colors = baseMap();
        fill(colors, 32, 32, 8, 8, 66);
        fill(colors, 44, 32, 8, 8, 66);
        fill(colors, 40, 32, 4, 1, 66);
        fill(colors, 56, 32, 8, 8, 66);
        fill(colors, 32, 44, 8, 8, 63);

        assertEquals(4, DungeonRoomMapLocator.countRooms(colors));
    }

    @Test
    void returnsZeroWhenMapHasNoDungeonEntrance() {
        byte[] colors = new byte[MAP_SIZE * MAP_SIZE];
        fill(colors, 32, 32, 8, 8, 66);

        assertEquals(0, DungeonRoomMapLocator.countRooms(colors));
    }
}

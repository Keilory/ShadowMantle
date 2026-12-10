package com.keilory.shadowmantle.core.minimap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class DungeonMapCalibrationTest {
    @Test
    void calibratesEntranceGridAndRoomStrideFromMagicalMapPixels() {
        byte[] colors = mapWithEntrance(5, 6, 16);

        DungeonMapCalibration.Calibration calibration =
                DungeonMapCalibration.calibrate(colors, 2);

        assertNotNull(calibration);
        assertEquals(5, calibration.originX());
        assertEquals(6, calibration.originZ());
        assertEquals(16, calibration.roomSize());
        assertEquals(20, calibration.stride());
        assertEquals(116, calibration.regionSize());
    }

    @Test
    void identifiesSixteenPixelRoomMapScale() {
        assertEquals(20.0 / 32.0,
                DungeonMapCalibration.mapPixelsPerBlock(mapWithEntrance(5, 6, 16)), 1.0E-9);
    }

    @Test
    void identifiesEighteenPixelRoomMapScale() {
        assertEquals(22.0 / 32.0,
                DungeonMapCalibration.mapPixelsPerBlock(mapWithEntrance(5, 6, 18)), 1.0E-9);
    }

    @Test
    void ordinaryMapHasNoDungeonWorldScale() {
        assertEquals(0.0,
                DungeonMapCalibration.mapPixelsPerBlock(new byte[128 * 128]), 1.0E-9);
    }

    @Test
    void appliesHypixelEntranceAndFirstFloorGridOffsets() {
        byte[] colors = mapWithEntrance(5, 6, 16);

        DungeonMapCalibration.Calibration entrance =
                DungeonMapCalibration.calibrate(colors, 0);
        DungeonMapCalibration.Calibration floorOne =
                DungeonMapCalibration.calibrate(colors, 1);
        DungeonMapCalibration.Calibration floorTwo =
                DungeonMapCalibration.calibrate(colors, 2);

        assertEquals(25, entrance.originX());
        assertEquals(26, entrance.originZ());
        assertEquals(25, floorOne.originX());
        assertEquals(6, floorOne.originZ());
        assertEquals(5, floorTwo.originX());
        assertEquals(6, floorTwo.originZ());
    }

    @Test
    void refusesToGuessGridOffsetWhenFloorIsUnknown() {
        assertNull(DungeonMapCalibration.calibrate(mapWithEntrance(5, 6, 16), -1));
    }

    @Test
    void doesNotClaimAnOrdinaryMapIsAHypixelDungeonMap() {
        assertNull(DungeonMapCalibration.calibrate(new byte[128 * 128], 2));
    }

    @Test
    void parsesHypixelEntranceAndCatacombsFloorLabels() {
        assertEquals(0, DungeonMapCalibration.parseFloorNumber("The Catacombs (Entrance)"));
        assertEquals(1, DungeonMapCalibration.parseFloorNumber("The Catacombs (F1)"));
        assertEquals(1, DungeonMapCalibration.parseFloorNumber("Master Mode M1"));
        assertEquals(1, DungeonMapCalibration.parseFloorNumber("Master Mode 1"));
        assertEquals(7, DungeonMapCalibration.parseFloorNumber("The Catacombs (F7)"));
        assertEquals(-1, DungeonMapCalibration.parseFloorNumber("SkyBlock Hub"));
    }

    private static byte[] mapWithEntrance(int x, int z, int size) {
        byte[] colors = new byte[128 * 128];
        for (int dz = 0; dz < size; dz++) {
            for (int dx = 0; dx < size; dx++) {
                colors[(z + dz) * 128 + x + dx] = (byte) 30;
            }
        }
        return colors;
    }
}

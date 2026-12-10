package com.keilory.shadowmantle.core.minimap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MinimapTransformTest {
    @Test
    void convertsSignedMapDecorationCoordinatesToImagePixels() {
        assertEquals(64.0, MinimapTransform.mapPixelX(0));
        assertEquals(80.0, MinimapTransform.mapPixelX(32));
        assertEquals(48.0, MinimapTransform.mapPixelZ(-32));
    }

    @Test
    void mapsDecorationCoordinatesIntoTheCalibratedDungeonCrop() {
        assertEquals(64.0,
                MinimapTransform.dungeonMapPixelToTexturePixel(64.0, 0, 128), 1.0E-9);
        assertEquals(64.0,
                MinimapTransform.dungeonMapPixelToTexturePixel(70.0, 12, 116), 1.0E-9);
        assertEquals(0.0,
                MinimapTransform.dungeonMapPixelToTexturePixel(12.0, 12, 116), 1.0E-9);
    }

    @Test
    void mapScaleControlsWorldToImageMotion() {
        assertEquals(1.0, MinimapTransform.blocksPerMapPixel(0));
        assertEquals(4.0, MinimapTransform.blocksPerMapPixel(2));
        assertEquals(16.0, MinimapTransform.blocksPerMapPixel(4));
        assertEquals(4.0, MinimapTransform.worldDeltaToMapPixels(16.0, 2));
    }

    @Test
    void interpolatesTheLocalMarkerWithoutRecentringIt() {
        assertEquals(88.5, MinimapTransform.interpolateMarkerPixel(88.0, 1.0, 0.0, 1));
        assertEquals(64.0, MinimapTransform.interpolateMarkerPixel(64.0, 0.0, 0.0, 1));
    }

    @Test
    void movementHeadingFollowsHorizontalTravelAndFallsBackToFacingWhenStopped() {
        assertEquals(180.0, MinimapTransform.movementHeading(0.0, 1.0, -90.0f));
        assertEquals(90.0, MinimapTransform.movementHeading(1.0, 0.0, 0.0f));
        assertEquals(270.0, MinimapTransform.movementHeading(-1.0, 0.0, 0.0f));
        assertEquals(180.0, MinimapTransform.movementHeading(0.0, 0.0, 0.0f));
    }

    @Test
    void movementHeadingKeepsSmallInterpolatedDeltasAtHighFrameRates() {
        assertEquals(90.0, MinimapTransform.movementHeading(0.001, 0.0, 0.0f));
    }

    @Test
    void playerYawAndMapRotationUseOneClockwiseHeadingConvention() {
        assertEquals(180.0, MinimapTransform.playerHeading(0.0f));
        assertEquals(90.0, MinimapTransform.playerHeading(-90.0f));
        assertEquals(270.0, MinimapTransform.playerHeading(90.0f));
        assertEquals(0.0, MinimapTransform.screenHeading(
                MinimapTransform.playerHeading(0.0f),
                MinimapTransform.playerUpRotation(0.0f)));
    }

    @Test
    void vanillaMapDecorationStepsMatchMinecraftPlayerYawCardinals() {
        assertEquals(MinimapTransform.playerHeading(180.0f),
                MinimapTransform.decorationHeading(0));
        assertEquals(MinimapTransform.playerHeading(-90.0f),
                MinimapTransform.decorationHeading(4));
        assertEquals(MinimapTransform.playerHeading(0.0f),
                MinimapTransform.decorationHeading(8));
        assertEquals(MinimapTransform.playerHeading(90.0f),
                MinimapTransform.decorationHeading(12));
    }

    @Test
    void allCardinalDirectionsBecomeMapUpInPlayerUpMode() {
        for (float yaw : new float[]{0.0f, -90.0f, 90.0f, 180.0f}) {
            double heading = MinimapTransform.playerHeading(yaw);
            assertEquals(0.0, MinimapTransform.screenHeading(
                    heading, MinimapTransform.playerUpRotation(yaw)), 1.0E-9);
        }
    }

    @Test
    void northUpKeepsEastToTheRightAndSouthAtTheBottom() {
        assertEquals(90.0, MinimapTransform.screenHeading(
                MinimapTransform.playerHeading(-90.0f), 0.0));
        assertEquals(180.0, MinimapTransform.screenHeading(
                MinimapTransform.playerHeading(0.0f), 0.0));
    }

    @Test
    void mapDecorationHeadingIsClockwiseFromNorthAcrossSixteenDirections() {
        assertEquals(0.0, MinimapTransform.decorationHeading(0));
        assertEquals(90.0, MinimapTransform.decorationHeading(4));
        assertEquals(180.0, MinimapTransform.decorationHeading(8));
        assertEquals(270.0, MinimapTransform.decorationHeading(12));
        assertEquals(0.0, MinimapTransform.decorationHeading(16));
    }

    @Test
    void mapPositionAndArrowUseTheSameRotation() {
        double radians = Math.toRadians(90.0);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        assertEquals(100.0, MinimapTransform.screenX(100.0, 10.0, 0.0, 2.0, cos, sin), 1.0E-9);
        assertEquals(120.0, MinimapTransform.screenY(100.0, 10.0, 0.0, 2.0, cos, sin), 1.0E-9);
        assertEquals(90.0, MinimapTransform.screenHeading(0.0, 90.0));
    }

    @Test
    void cameraFocusMovesSmoothlyInMapPixelUnits() {
        assertEquals(66.0, MinimapTransform.focusPixel(64.0, 8.0, 0.0, 2));
        assertEquals(63.0, MinimapTransform.focusPixel(64.0, -4.0, 0.0, 2));
    }

    @Test
    void angularDistanceUsesShortestWrapAround() {
        assertEquals(2.0, MinimapTransform.angularDistance(359.0, 1.0));
    }
}

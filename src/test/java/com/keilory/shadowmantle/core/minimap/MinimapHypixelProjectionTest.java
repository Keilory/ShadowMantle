package com.keilory.shadowmantle.core.minimap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MinimapHypixelProjectionTest {
    @Test
    void mapsDungeonWorldBoundsToTheHypixelMinimapCanvas() {
        assertEquals(0.0, MinimapTransform.dungeonWorldToCanvas(-200.0));
        assertEquals(62.5, MinimapTransform.dungeonWorldToCanvas(-105.0));
        assertEquals(125.0, MinimapTransform.dungeonWorldToCanvas(-10.0));
        assertEquals(0.0, MinimapTransform.dungeonWorldToCanvas(-240.0));
        assertEquals(125.0, MinimapTransform.dungeonWorldToCanvas(0.0));
    }

    @Test
    void mapsHypixelDecorationCoordinatesThroughTheCalibratedMapGrid() {
        assertEquals(0.0,
                MinimapTransform.dungeonDecorationToCanvas(-128, 0, 116));
        assertEquals(125.0,
                MinimapTransform.dungeonDecorationToCanvas(126, 0, 116));
        assertEquals(64.65517241379311,
                MinimapTransform.dungeonDecorationToCanvas(0, 4, 116), 1.0E-9);
    }

    @Test
    void projectsWorldAndMapMarkersIntoTheSameNormalizedTexture() {
        double canvas = MinimapTransform.dungeonWorldToCanvas(-105.0);
        assertEquals(64.0, MinimapTransform.dungeonCanvasToTexturePixel(canvas), 1.0E-9);
    }

    @Test
    void projectsLiveDungeonMovementUsingTheCurrentCalibratedCropScale() {
        double sixteenPixelRoomDelta = MinimapTransform.dungeonWorldDeltaToTexturePixels(
                32.0, 20.0 / 32.0, 116);
        double eighteenPixelRoomDelta = MinimapTransform.dungeonWorldDeltaToTexturePixels(
                32.0, 22.0 / 32.0, 128);

        assertEquals(20.0 * 128.0 / 116.0, sixteenPixelRoomDelta, 1.0E-9);
        assertEquals(22.0, eighteenPixelRoomDelta, 1.0E-9);
    }

    @Test
    void playerUpRotationFollowsTheActualHorizontalTravelVector() {
        double heading = MinimapTransform.movementHeading(1.0, 0.0, 0.0f);
        double rotation = MinimapTransform.playerUpRotationFromHeading(heading);

        assertEquals(90.0, heading);
        assertEquals(0.0, MinimapTransform.screenHeading(heading, rotation), 1.0E-9);
    }

    @Test
    void hypixelPartyMarkerHeadingsIncludeTheSpriteOffset() {
        assertEquals(180.0, MinimapTransform.dungeonDecorationHeading(0));
        assertEquals(270.0, MinimapTransform.dungeonDecorationHeading(4));
        assertEquals(0.0, MinimapTransform.dungeonDecorationHeading(8));
        assertEquals(90.0, MinimapTransform.dungeonDecorationHeading(12));
    }
}

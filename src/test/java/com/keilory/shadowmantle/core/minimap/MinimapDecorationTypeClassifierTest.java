package com.keilory.shadowmantle.core.minimap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MinimapDecorationTypeClassifierTest {
    @Test
    void hypixelFrameIsTheLocalPlayer() {
        assertEquals(MinimapMarker.Type.LOCAL_PLAYER,
                MinimapDecorationTypeClassifier.classify(true, true, false, false));
    }

    @Test
    void hypixelBlueMarkerIsATeammate() {
        assertEquals(MinimapMarker.Type.TEAMMATE,
                MinimapDecorationTypeClassifier.classify(true, false, true, false));
    }

    @Test
    void ordinaryPlayerDecorationRemainsATeammateMarker() {
        assertEquals(MinimapMarker.Type.TEAMMATE,
                MinimapDecorationTypeClassifier.classify(false, false, false, true));
    }

    @Test
    void ordinaryFrameIsNotMistakenForTheLocalPlayer() {
        assertEquals(MinimapMarker.Type.DECORATION,
                MinimapDecorationTypeClassifier.classify(false, true, false, false));
    }
}

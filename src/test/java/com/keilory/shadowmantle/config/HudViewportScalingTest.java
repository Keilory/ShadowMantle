package com.keilory.shadowmantle.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HudViewportScalingTest {
    @Test
    void scalesHorizontalAndVerticalOffsetsToTheTargetViewport() {
        assertEquals(500, HudViewportScaling.scaleOffset(1000, 1920, 960));
        assertEquals(-250, HudViewportScaling.scaleOffset(-500, 1080, 540));
    }

    @Test
    void convertsDraggedOffsetsBackToTheReferenceViewport() {
        int referenceOffset = HudViewportScaling.toReferenceOffset(120, 1920, 1280);

        assertEquals(180, referenceOffset);
        assertEquals(120, HudViewportScaling.scaleOffset(referenceOffset, 1920, 1280));
    }

    @Test
    void leavesOffsetsUnchangedWhenViewportDimensionsAreInvalid() {
        assertEquals(75, HudViewportScaling.scaleOffset(75, 0, 1920));
        assertEquals(-42, HudViewportScaling.toReferenceOffset(-42, 1080, 0));
    }

    @Test
    void keepsZeroOffsetAtTheAnchor() {
        assertEquals(0, HudViewportScaling.scaleOffset(0, 2560, 1440));
        assertEquals(0, HudViewportScaling.toReferenceOffset(0, 2560, 1440));
    }
}

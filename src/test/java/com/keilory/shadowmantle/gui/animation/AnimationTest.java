package com.keilory.shadowmantle.gui.animation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AnimationTest {
    @Test
    void interpolatesByElapsedTimeRatherThanFrameCount() {
        Animation animation = new Animation(0.0f);
        animation.animateTo(1.0f, 1_000_000_000L, Easing.LINEAR, 0L);

        assertEquals(0.0f, animation.update(0L), 0.0001f);
        assertEquals(0.5f, animation.update(500_000_000L), 0.0001f);
        assertEquals(1.0f, animation.update(1_000_000_000L), 0.0001f);
        assertFalse(animation.isRunning());
    }

    @Test
    void retargetingDoesNotJumpAndCanReverseDirection() {
        Animation animation = new Animation(0.0f);
        animation.animateTo(1.0f, 1_000_000_000L, Easing.EASE_OUT_CUBIC, 0L);
        float beforeRetarget = animation.update(400_000_000L);

        animation.animateTo(0.0f, 500_000_000L, Easing.EASE_IN_OUT_CUBIC, 400_000_000L);
        assertEquals(beforeRetarget, animation.value(), 0.0001f);
        assertTrue(animation.isRunning());
        assertEquals(0.0f, animation.update(900_000_000L), 0.0001f);
        assertFalse(animation.isRunning());
    }

    @Test
    void restartReusesTrackFromAKnownInitialValue() {
        Animation animation = new Animation(1.0f);
        animation.restart(0.0f, 1.0f, 500_000_000L, Easing.EASE_OUT_CUBIC, 0L);

        assertEquals(0.0f, animation.value(), 0.0001f);
        assertTrue(animation.isRunning());
        assertEquals(1.0f, animation.update(500_000_000L), 0.0001f);
        assertFalse(animation.isRunning());
    }

    @Test
    void zeroDurationAppliesTargetImmediately() {
        Animation animation = new Animation(0.25f);
        animation.animateTo(0.75f, 0L, Easing.LINEAR, 100L);

        assertEquals(0.75f, animation.value(), 0.0001f);
        assertFalse(animation.isRunning());
    }

    @Test
    void easingFunctionsClampEndpoints() {
        assertEquals(0.0f, Easing.EASE_OUT_CUBIC.sample(-1.0f), 0.0001f);
        assertEquals(1.0f, Easing.EASE_IN_OUT_CUBIC.sample(2.0f), 0.0001f);
    }
}

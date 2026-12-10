package com.keilory.shadowmantle.config;

/**
 * Converts HUD offsets between the viewport they were authored on and the
 * viewport currently used by the game. Kept independent of Minecraft so the
 * coordinate conversion can be covered with deterministic unit tests.
 */
final class HudViewportScaling {
    private HudViewportScaling() {
    }

    static int scaleOffset(int referenceOffset, int referenceSize, int targetSize) {
        if (referenceSize <= 0 || targetSize <= 0) return referenceOffset;
        return Math.round(referenceOffset * (targetSize / (float) referenceSize));
    }

    static int toReferenceOffset(int targetOffset, int referenceSize, int targetSize) {
        if (referenceSize <= 0 || targetSize <= 0) return targetOffset;
        return Math.round(targetOffset * (referenceSize / (float) targetSize));
    }
}

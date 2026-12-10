package com.keilory.shadowmantle.core.minimap;

/** Supported low-cost geometric player marker styles. */
public enum PlayerMarkerStyle {
    TRIANGLE,
    ARROW,
    CHEVRON,
    OUTLINED_ARROW;

    public static PlayerMarkerStyle fromConfig(String value) {
        if (value == null) return ARROW;
        try {
            return valueOf(value);
        } catch (IllegalArgumentException ignored) {
            return ARROW;
        }
    }
}

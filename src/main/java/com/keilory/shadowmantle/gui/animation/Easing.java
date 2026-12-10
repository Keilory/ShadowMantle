package com.keilory.shadowmantle.gui.animation;

/** Easing curves used by the settings GUI. Inputs and outputs are clamped to [0, 1]. */
public enum Easing {
    LINEAR {
        @Override public float apply(float t) { return t; }
    },
    EASE_OUT_CUBIC {
        @Override public float apply(float t) {
            float inverse = 1.0f - t;
            return 1.0f - inverse * inverse * inverse;
        }
    },
    EASE_IN_OUT_CUBIC {
        @Override public float apply(float t) {
            return t < 0.5f
                    ? 4.0f * t * t * t
                    : 1.0f - (float) Math.pow(-2.0f * t + 2.0f, 3.0f) / 2.0f;
        }
    };

    public abstract float apply(float progress);

    public float sample(float progress) {
        return apply(Math.max(0.0f, Math.min(1.0f, progress)));
    }
}

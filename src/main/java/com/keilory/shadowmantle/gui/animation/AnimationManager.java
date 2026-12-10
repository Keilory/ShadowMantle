package com.keilory.shadowmantle.gui.animation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Screen-local animation registry. Tracks are allocated only when a component
 * first becomes animated and are removed from the active list on completion.
 */
public final class AnimationManager {
    public enum QualityLevel { MAXIMUM, BALANCED, MINIMAL, OFF }

    private final Map<String, Animation> animations = new HashMap<>();
    private final ArrayList<Animation> active = new ArrayList<>();
    private SettingsUiPreferences.Quality configuredQuality = SettingsUiPreferences.Quality.BALANCED;
    private QualityLevel effectiveQuality = QualityLevel.BALANCED;
    private boolean reduceMotion;
    private long frameNowNanos;
    private long previousFrameNanos;
    private long lastQualityChangeNanos;
    private double averageFrameNanos = 16_666_667.0;
    private int slowFrames;
    private int healthyFrames;

    public void configure(SettingsUiPreferences.Quality quality, boolean reduceMotion) {
        SettingsUiPreferences.Quality next = quality == null
                ? SettingsUiPreferences.Quality.BALANCED : quality;
        if (configuredQuality != next) {
            configuredQuality = next;
            slowFrames = 0;
            healthyFrames = 0;
            effectiveQuality = fixedQuality(next);
            lastQualityChangeNanos = System.nanoTime();
        }
        this.reduceMotion = reduceMotion;
        if (next != SettingsUiPreferences.Quality.AUTO) effectiveQuality = fixedQuality(next);

        if (this.reduceMotion || effectiveQuality == QualityLevel.OFF) {
            for (int i = 0; i < active.size(); i++) active.get(i).finish();
            active.clear();
        }
    }

    public void beginFrame() {
        long now = System.nanoTime();
        frameNowNanos = now;
        if (previousFrameNanos != 0L) {
            long elapsed = Math.max(1_000_000L, Math.min(250_000_000L, now - previousFrameNanos));
            averageFrameNanos += (elapsed - averageFrameNanos) * 0.08;
            adaptQuality(now);
        }
        previousFrameNanos = now;

        for (int i = active.size() - 1; i >= 0; i--) {
            Animation animation = active.get(i);
            animation.update(now);
            if (!animation.isRunning()) {
                int last = active.size() - 1;
                active.set(i, active.get(last));
                active.remove(last);
            }
        }
    }

    public float animate(String key, float target, float initialValue,
                         float durationMillis, Easing easing) {
        long now = frameNowNanos == 0L ? System.nanoTime() : frameNowNanos;
        Animation animation = animations.get(key);
        if (animation == null) {
            animation = new Animation(initialValue);
            animations.put(key, animation);
        }
        if (Float.compare(animation.target(), target) != 0) {
            animation.animateTo(target, durationNanos(durationMillis), easing, now);
            if (animation.isRunning() && !active.contains(animation)) active.add(animation);
            else if (!animation.isRunning()) removeActive(animation);
        }
        return animation.value();
    }

    public void restart(String key, float from, float target, float durationMillis, Easing easing) {
        long now = frameNowNanos == 0L ? System.nanoTime() : frameNowNanos;
        Animation animation = animations.get(key);
        if (animation == null) {
            animation = new Animation(from);
            animations.put(key, animation);
        }
        animation.restart(from, target, durationNanos(durationMillis), easing, now);
        if (animation.isRunning() && !active.contains(animation)) active.add(animation);
        else if (!animation.isRunning()) removeActive(animation);
    }

    public QualityLevel effectiveQuality() {
        return effectiveQuality;
    }

    public int activeAnimationCount() {
        return active.size();
    }

    public void clear() {
        animations.clear();
        active.clear();
        frameNowNanos = 0L;
        previousFrameNanos = 0L;
        slowFrames = 0;
        healthyFrames = 0;
    }

    private void removeActive(Animation animation) {
        int index = active.indexOf(animation);
        if (index >= 0) {
            int last = active.size() - 1;
            active.set(index, active.get(last));
            active.remove(last);
        }
    }

    private long durationNanos(float durationMillis) {
        if (reduceMotion || effectiveQuality == QualityLevel.OFF || durationMillis <= 0.0f) return 0L;
        float multiplier = switch (effectiveQuality) {
            case MAXIMUM -> 1.0f;
            case BALANCED -> 0.88f;
            case MINIMAL -> 0.62f;
            case OFF -> 0.0f;
        };
        return Math.max(0L, (long) (durationMillis * multiplier * 1_000_000.0f));
    }

    private void adaptQuality(long now) {
        if (configuredQuality != SettingsUiPreferences.Quality.AUTO) return;
        if (averageFrameNanos > 32_000_000.0) {
            slowFrames += 2;
            healthyFrames = 0;
        } else if (averageFrameNanos > 23_000_000.0) {
            slowFrames++;
            healthyFrames = 0;
        } else if (averageFrameNanos < 17_500_000.0) {
            healthyFrames++;
            slowFrames = 0;
        } else {
            slowFrames = Math.max(0, slowFrames - 1);
            healthyFrames = 0;
        }

        if (now - lastQualityChangeNanos < 3_000_000_000L) return;
        if (slowFrames >= 120) {
            if (averageFrameNanos > 32_000_000.0) effectiveQuality = QualityLevel.MINIMAL;
            else if (effectiveQuality == QualityLevel.MAXIMUM) effectiveQuality = QualityLevel.BALANCED;
            else effectiveQuality = QualityLevel.MINIMAL;
            lastQualityChangeNanos = now;
            slowFrames = 0;
        } else if (healthyFrames >= 360) {
            if (effectiveQuality == QualityLevel.MINIMAL) effectiveQuality = QualityLevel.BALANCED;
            else if (effectiveQuality == QualityLevel.BALANCED) effectiveQuality = QualityLevel.MAXIMUM;
            lastQualityChangeNanos = now;
            healthyFrames = 0;
        }
    }

    private static QualityLevel fixedQuality(SettingsUiPreferences.Quality quality) {
        return switch (quality) {
            case MAXIMUM -> QualityLevel.MAXIMUM;
            case BALANCED, AUTO -> QualityLevel.BALANCED;
            case MINIMAL -> QualityLevel.MINIMAL;
            case OFF -> QualityLevel.OFF;
        };
    }
}

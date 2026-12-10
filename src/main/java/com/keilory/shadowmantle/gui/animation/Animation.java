package com.keilory.shadowmantle.gui.animation;

/**
 * A single retargetable scalar animation. Time is supplied by the manager,
 * which makes updates deterministic and easy to test without a render loop.
 */
public final class Animation {
    private float value;
    private float from;
    private float target;
    private long startNanos;
    private long durationNanos;
    private Easing easing = Easing.LINEAR;
    private boolean running;

    public Animation(float initialValue) {
        this.value = initialValue;
        this.from = initialValue;
        this.target = initialValue;
    }

    public void animateTo(float target, long durationNanos, Easing easing, long nowNanos) {
        update(nowNanos);
        if (!running && Float.compare(this.target, target) == 0) return;
        if (running && Float.compare(this.target, target) == 0) return;

        this.from = value;
        this.target = target;
        this.startNanos = nowNanos;
        this.durationNanos = Math.max(0L, durationNanos);
        this.easing = easing == null ? Easing.LINEAR : easing;
        this.running = this.durationNanos > 0L && Math.abs(this.from - this.target) > 0.0001f;
        if (!running) value = target;
    }

    public void restart(float from, float target, long durationNanos, Easing easing, long nowNanos) {
        this.value = from;
        this.from = from;
        this.target = from;
        this.running = false;
        animateTo(target, durationNanos, easing, nowNanos);
    }

    public float update(long nowNanos) {
        if (!running) return value;
        long elapsed = Math.max(0L, nowNanos - startNanos);
        float progress = durationNanos <= 0L ? 1.0f
                : Math.min(1.0f, elapsed / (float) durationNanos);
        value = from + (target - from) * easing.apply(progress);
        if (progress >= 1.0f) {
            value = target;
            running = false;
        }
        return value;
    }

    public float value() {
        return value;
    }

    public float target() {
        return target;
    }

    public boolean isRunning() {
        return running;
    }

    public void finish() {
        value = target;
        running = false;
    }
}

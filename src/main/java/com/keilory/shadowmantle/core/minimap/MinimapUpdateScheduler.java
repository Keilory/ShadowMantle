package com.keilory.shadowmantle.core.minimap;

/** Tick scheduler; no rendering callback is allowed to trigger a source read. */
public final class MinimapUpdateScheduler {
    private int ticksUntilUpdate;

    public boolean shouldUpdate(int intervalTicks, boolean force) {
        if (force) {
            ticksUntilUpdate = Math.max(0, intervalTicks - 1);
            return true;
        }
        if (ticksUntilUpdate > 0) {
            ticksUntilUpdate--;
            return false;
        }
        ticksUntilUpdate = Math.max(0, intervalTicks - 1);
        return true;
    }

    public void reset() {
        ticksUntilUpdate = 0;
    }
}

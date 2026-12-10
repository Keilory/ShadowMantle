package com.keilory.shadowmantle.core.minimap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MinimapUpdateSchedulerTest {
    @Test
    void updatesAtConfiguredTickInterval() {
        MinimapUpdateScheduler scheduler = new MinimapUpdateScheduler();
        assertTrue(scheduler.shouldUpdate(3, false));
        assertFalse(scheduler.shouldUpdate(3, false));
        assertFalse(scheduler.shouldUpdate(3, false));
        assertTrue(scheduler.shouldUpdate(3, false));
    }

    @Test
    void forcedRefreshRestartsTheInterval() {
        MinimapUpdateScheduler scheduler = new MinimapUpdateScheduler();
        assertTrue(scheduler.shouldUpdate(5, false));
        assertTrue(scheduler.shouldUpdate(5, true));
        assertFalse(scheduler.shouldUpdate(5, false));
    }

    @Test
    void oneTickIntervalUpdatesEveryTick() {
        MinimapUpdateScheduler scheduler = new MinimapUpdateScheduler();
        assertTrue(scheduler.shouldUpdate(1, false));
        assertTrue(scheduler.shouldUpdate(1, false));
        assertTrue(scheduler.shouldUpdate(1, false));
    }
}

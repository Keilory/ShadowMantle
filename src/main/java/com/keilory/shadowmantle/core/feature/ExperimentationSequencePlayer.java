package com.keilory.shadowmantle.core.feature;

import net.minecraft.client.MinecraftClient;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

import java.util.List;

/** Executes a prepared click plan with a configurable number of client ticks between clicks. */
final class ExperimentationSequencePlayer {
    private List<Integer> clickPlan = List.of();
    private int cursor;
    private long eligibleTick;
    private boolean prepared;
    private boolean active;

    boolean isPrepared() {
        return prepared;
    }

    void prepare(List<Integer> plan, long currentTick) {
        clickPlan = List.copyOf(plan);
        cursor = 0;
        eligibleTick = currentTick;
        prepared = true;
        active = !clickPlan.isEmpty();
    }

    void pause() {
        active = false;
    }

    void reset(long currentTick) {
        clickPlan = List.of();
        cursor = 0;
        eligibleTick = currentTick;
        prepared = false;
        active = false;
    }

    void tick(MinecraftClient client, ScreenHandler handler, long currentTick, int delayTicks) {
        if (!active || currentTick < eligibleTick) return;

        if (client == null || client.player == null || client.interactionManager == null
                || cursor >= clickPlan.size()) {
            active = false;
            return;
        }

        Slot destination = findSlot(handler, clickPlan.get(cursor));
        if (destination == null || !destination.hasStack()) {
            active = false;
            return;
        }

        client.interactionManager.clickSlot(
                handler.syncId, destination.id, 0, SlotActionType.PICKUP, client.player);

        cursor++;
        if (cursor == clickPlan.size()) {
            active = false;
            return;
        }

        int spacing = Math.max(1, Math.min(20, delayTicks));
        eligibleTick = currentTick + spacing;
    }

    private static Slot findSlot(ScreenHandler handler, int slotId) {
        for (Slot slot : handler.slots) {
            if (slot.id == slotId) return slot;
        }
        return null;
    }
}

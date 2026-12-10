package com.keilory.shadowmantle.core.minimap;

import net.minecraft.client.MinecraftClient;

/** Reads the existing filled-map source; it contains no rendering code. */
public interface MinimapDataProvider {
    /** Cheap identity check used each tick to detect a newly selected map item. */
    String sourceIdentity(MinecraftClient client);

    /** Copies one complete map snapshot. Returns null when no valid map is available. */
    MinimapSnapshot capture(MinecraftClient client);

    /** Clears source-specific tracking after a world, connection or map switch. */
    default void reset() {
    }
}

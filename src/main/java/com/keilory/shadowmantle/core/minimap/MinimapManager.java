package com.keilory.shadowmantle.core.minimap;

import com.keilory.shadowmantle.config.ShadowMantleSettings;
import net.minecraft.client.MinecraftClient;

/** Coordinates source polling, world invalidation, scheduling and cached snapshots. */
public final class MinimapManager {
    private final MinimapDataProvider provider;
    private final MinimapDataCache cache = new MinimapDataCache();
    private final MinimapUpdateScheduler scheduler = new MinimapUpdateScheduler();

    private Object lastWorld;
    private Object lastNetworkHandler;
    private String lastDimension = "";
    private String lastSourceIdentity = "";
    private int lastUpdateInterval = -1;

    public MinimapManager(MinimapDataProvider provider) {
        this.provider = provider;
    }

    public void tick(MinecraftClient client) {
        if (!ShadowMantleSettings.minimapEnabled
                || client == null || client.player == null || client.world == null) {
            cache.clear();
            scheduler.reset();
            provider.reset();
            lastSourceIdentity = "";
            lastWorld = client == null ? null : client.world;
            lastNetworkHandler = client == null ? null : client.getNetworkHandler();
            lastDimension = "";
            lastUpdateInterval = -1;
            return;
        }

        String dimension = client.world.getRegistryKey().getValue().toString();
        Object networkHandler = client.getNetworkHandler();
        boolean worldChanged = client.world != lastWorld
                || networkHandler != lastNetworkHandler
                || !dimension.equals(lastDimension);
        if (worldChanged) {
            cache.clear();
            scheduler.reset();
            provider.reset();
            lastSourceIdentity = "";
        }

        // Reading the selected stack and map ID is cheap; the full 128x128
        // buffer and decoration list are copied only on scheduled ticks.
        String sourceIdentity = provider.sourceIdentity(client);
        boolean sourceChanged = !sourceIdentity.equals(lastSourceIdentity);
        if (sourceChanged) {
            cache.clear();
            scheduler.reset();
            provider.reset();
        }

        int interval = Math.max(1, Math.min(40, ShadowMantleSettings.minimapUpdateIntervalTicks));
        boolean intervalChanged = interval != lastUpdateInterval;
        if (intervalChanged) scheduler.reset();
        if (scheduler.shouldUpdate(interval, worldChanged || sourceChanged || intervalChanged)) {
            MinimapSnapshot snapshot = provider.capture(client);
            if (snapshot == null || !dimension.equals(snapshot.dimensionId())) {
                cache.clear();
            } else {
                cache.publish(snapshot);
            }
        }

        lastWorld = client.world;
        lastNetworkHandler = networkHandler;
        lastDimension = dimension;
        lastSourceIdentity = sourceIdentity;
        lastUpdateInterval = interval;
    }

    public MinimapSnapshot snapshot() {
        return cache.snapshot();
    }

    public void clear() {
        cache.clear();
        scheduler.reset();
        provider.reset();
        lastWorld = null;
        lastNetworkHandler = null;
        lastDimension = "";
        lastSourceIdentity = "";
        lastUpdateInterval = -1;
    }
}

package com.keilory.shadowmantle.core.minimap;

import com.keilory.shadowmantle.core.EventBus;
import com.keilory.shadowmantle.core.Feature;
import com.keilory.shadowmantle.core.FeatureIds;
import com.keilory.shadowmantle.core.ShadowMantleCore;
import com.keilory.shadowmantle.core.event.ClientTickEvent;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Independent minimap lifecycle; does not depend on Dungeon navigation or Bazaar. */
public final class MinimapFeature implements Feature {
    private static final Identifier HUD_ELEMENT_ID =
            Identifier.of("shadowmantle", "custom_minimap");

    private final MinimapManager manager =
            new MinimapManager(new FilledMapDataProvider());
    private final MinimapRenderer renderer = new MinimapRenderer();
    private final List<EventBus.Subscription> subscriptions = new ArrayList<>();

    @Override
    public String id() {
        return FeatureIds.MINIMAP;
    }

    @Override
    public void initialize(ShadowMantleCore core) {
        subscriptions.add(core.events().subscribe(
                ClientTickEvent.class, event -> manager.tick(event.client())));
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                HUD_ELEMENT_ID,
                (context, tickCounter) -> renderer.renderHud(
                        core.client(), context, manager.snapshot(),
                        tickCounter.getTickProgress(false)));
    }

    @Override
    public void shutdown() {
        for (EventBus.Subscription subscription : subscriptions) subscription.unsubscribe();
        subscriptions.clear();
        HudElementRegistry.removeElement(HUD_ELEMENT_ID);
        manager.clear();
        renderer.close(MinecraftClient.getInstance());
    }
}

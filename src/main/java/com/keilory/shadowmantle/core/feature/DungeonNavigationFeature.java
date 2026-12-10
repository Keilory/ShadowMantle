package com.keilory.shadowmantle.core.feature;

import com.keilory.shadowmantle.core.EventBus;
import com.keilory.shadowmantle.core.Feature;
import com.keilory.shadowmantle.core.FeatureIds;
import com.keilory.shadowmantle.core.ShadowMantleCore;
import com.keilory.shadowmantle.core.event.ClientTickEvent;
import com.keilory.shadowmantle.core.event.GameMessageEvent;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Shared dungeon navigation, door, and Blood Room assistant entry point. */
public final class DungeonNavigationFeature implements Feature {
    private static final Identifier HUD_ELEMENT_ID =
            Identifier.of("shadowmantle", "dungeon_path_guide");

    private final WitherDoorAssistant doors = new WitherDoorAssistant();
    private final BloodRoomAssistant bloodRoom = new BloodRoomAssistant();
    private final DungeonScoreTracker scoreTracker = new DungeonScoreTracker();
    private final List<EventBus.Subscription> subscriptions = new ArrayList<>();

    @Override
    public String id() {
        return FeatureIds.DUNGEON_NAVIGATION;
    }

    @Override
    public void initialize(ShadowMantleCore core) {
        subscriptions.add(core.events().subscribe(
                GameMessageEvent.class,
                event -> {
                    doors.onGameMessage(event.message());
                    bloodRoom.onGameMessage(event.message());
                    scoreTracker.onGameMessage(event.message(), event.overlay());
                }
        ));
        subscriptions.add(core.events().subscribe(
                ClientTickEvent.class,
                event -> {
                    scoreTracker.tick(event.client());
                    scoreTracker.setRoomLabel(DungeonRoomDetectionFeature.currentContext().label());
                    doors.tick(event.client());
                    bloodRoom.tick(event.client());
                    DungeonPathGuide.tick(event.client());
                }
        ));

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                HUD_ELEMENT_ID,
                (context, tickCounter) -> {
                    int alertY = doors.renderHud(core.client(), context);
                    bloodRoom.renderHud(core.client(), context, alertY);
                    scoreTracker.renderHud(core.client(), context);
                }
        );
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            DungeonPathGuide.renderWorld(context);
            doors.renderDoorHighlights(context);
            bloodRoom.renderMobHighlights(context);
        });
    }

    @Override
    public void shutdown() {
        for (EventBus.Subscription subscription : subscriptions) {
            subscription.unsubscribe();
        }
        subscriptions.clear();
        HudElementRegistry.removeElement(HUD_ELEMENT_ID);
        doors.reset();
        bloodRoom.reset();
        scoreTracker.reset();
        DungeonPathGuide.clearAll();
    }
}

package com.keilory.shadowmantle.core.feature;

import com.keilory.shadowmantle.core.EventBus;
import com.keilory.shadowmantle.core.Feature;
import com.keilory.shadowmantle.core.FeatureIds;
import com.keilory.shadowmantle.core.ShadowMantleCore;
import com.keilory.shadowmantle.core.event.ClientTickEvent;
import com.keilory.shadowmantle.core.event.GameMessageEvent;

/**
 * Owns dungeon room detection and publishes the immutable context for all
 * dungeon features. Registered before navigation and survey features so their
 * tick handlers consume the current snapshot rather than rescanning the tab.
 */
public final class DungeonRoomDetectionFeature implements Feature {
    public static final String STATE_KEY = "dungeon.room.context";

    private static volatile DungeonRoomContext current =
            DungeonRoomContext.outside(0, 0);

    private final DungeonRoomClassifier classifier = new DungeonRoomClassifier();
    private ShadowMantleCore core;
    private EventBus.Subscription tickSubscription;
    private EventBus.Subscription messageSubscription;

    @Override
    public String id() {
        return FeatureIds.DUNGEON_ROOM_DETECTION;
    }

    @Override
    public void initialize(ShadowMantleCore core) {
        this.core = core;
        core.state().put(STATE_KEY, current);
        messageSubscription = core.events().subscribe(
                GameMessageEvent.class,
                event -> classifier.onGameMessage(event.message())
        );
        tickSubscription = core.events().subscribe(
                ClientTickEvent.class,
                event -> {
                    classifier.tick(event.client());
                    publishContext(core, classifier.context());
                }
        );
    }

    public static void publishContext(ShadowMantleCore core, DungeonRoomContext context) {
        current = context;
        core.state().put(STATE_KEY, context);
    }

    public static DungeonRoomContext currentContext() {
        return current;
    }

    /** Solvers run only after the room identity survives two observations. */
    public static boolean isInDungeon() {
        return current.isReady();
    }

    @Override
    public void shutdown() {
        if (tickSubscription != null) {
            tickSubscription.unsubscribe();
            tickSubscription = null;
        }
        if (messageSubscription != null) {
            messageSubscription.unsubscribe();
            messageSubscription = null;
        }
        classifier.reset();
        current = classifier.context();
        if (core != null) {
            core.state().remove(STATE_KEY);
            core = null;
        }
    }
}

package com.keilory.shadowmantle;

import com.keilory.shadowmantle.account.NicknameManager;
import com.keilory.shadowmantle.command.ShadowMantleCommands;
import com.keilory.shadowmantle.bazaar.BazaarPriceDatabase;
import com.keilory.shadowmantle.core.Feature;
import com.keilory.shadowmantle.core.ShadowMantleCore;
import com.keilory.shadowmantle.config.ShadowMantleSettings;
import com.keilory.shadowmantle.core.feature.BazaarFeature;
import com.keilory.shadowmantle.core.minimap.MinimapFeature;
import com.keilory.shadowmantle.core.feature.ChocolateFactoryFeature;
import com.keilory.shadowmantle.core.feature.DungeonFeature;
import com.keilory.shadowmantle.core.feature.ExperimentationTableSolver;
import com.keilory.shadowmantle.core.feature.DungeonMobGlowFeature;
import com.keilory.shadowmantle.core.feature.DungeonRoomDetectionFeature;
import com.keilory.shadowmantle.core.feature.DungeonNavigationFeature;
import com.keilory.shadowmantle.core.feature.ThreeWeirdosFeature;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;

public final class ShadowMantleClient implements ClientModInitializer {
    public static final String MOD_ID = "shadowmantle";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static ShadowMantleCore core;

    public static ShadowMantleCore core() {
        if (core == null) throw new IllegalStateException();
        return core;
    }

    @Override
    public void onInitializeClient() {
        MinecraftClient client = MinecraftClient.getInstance();
        ShadowMantleCommands.register();
        ShadowMantleSettings.load();
        core = ShadowMantleCore.initialize(client);
        registerFeatureSafely(new MinimapFeature());
        NicknameManager.loadAndApply(client);
        registerFeatureSafely(new ChocolateFactoryFeature());
        registerFeatureSafely(new ExperimentationTableSolver());
        registerFeatureSafely(new DungeonRoomDetectionFeature());
        registerFeatureSafely(new ThreeWeirdosFeature());

        BazaarPriceDatabase database = null;
        try {
            database = BazaarPriceDatabase.open(client);
        } catch (SQLException error) {
            LOGGER.error("Failed to initialize Bazaar database-backed features", error);
        }
        if (database != null) {
            registerFeatureSafely(new BazaarFeature(database));
            registerFeatureSafely(new DungeonFeature(database));
        }

        // These dungeon features use room detection and world state, not the Bazaar database.
        registerFeatureSafely(new DungeonMobGlowFeature());
        registerFeatureSafely(new DungeonNavigationFeature());
        LOGGER.info("ShadowMantle initialization completed");
    }

    private static void registerFeatureSafely(Feature feature) {
        try {
            core.registerFeature(feature);
        } catch (RuntimeException error) {
            LOGGER.error("Failed to initialize feature '{}'", feature.id(), error);
        }
    }
}

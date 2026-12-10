package com.keilory.shadowmantle.config;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

public final class ShadowMantleSettings {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("shadowmantle.properties");
    private static final Properties VALUES = new Properties();
    private static boolean loaded;
    private static final Map<String, int[]> HUD_LAYOUTS = new LinkedHashMap<>();
    private static final Map<String, Boolean> HUD_VISIBILITY = new LinkedHashMap<>();
    private static int hudReferenceWidth = 854;
    private static int hudReferenceHeight = 480;
    static {
        for (String id : new String[] {
                "dungeon_map",
                "dungeon_score",
                "chest_overlay",
                "vanilla_main", "vanilla_hotbar", "vanilla_experience", "vanilla_experience_level",
                "vanilla_status", "vanilla_mount",
                "vanilla_boss_bars", "vanilla_effects", "vanilla_subtitles", "vanilla_autosave",
                "vanilla_crosshair", "vanilla_scoreboard",
                "vanilla_player_list", "vanilla_chat", "vanilla_held_item",
                "vanilla_actionbar", "vanilla_titles", "vanilla_demo_timer", "vanilla_debug"
        }) {
            HUD_LAYOUTS.put(id, new int[] {0, 0, 0});
            HUD_VISIBILITY.put(id, true);
        }
    }

    public static boolean bazaarScannerEnabled = true;
    public static boolean bazaarTooltipsEnabled = true;
    public static boolean bazaarSwapOrder = false;
    public static int bazaarSellColor = 0xFFFF5555;
    public static int bazaarBuyColor = 0xFF55FF55;
    public static boolean dungeonChestsEnabled = true;
    public static int chocolateFactoryUpgradeDelayTicks = 4;
    public static boolean autoSprintEnabled = true;
    public static boolean experimentationSolverEnabled = true;
    public static boolean experimentationChronomatronEnabled = true;
    public static boolean experimentationUltrasequencerEnabled = true;
    public static boolean experimentationSuperpairsEnabled = true;
    public static boolean experimentationAutoSolveEnabled = false;
    public static int experimentationAutoSolveDelayTicks = 4;
    public static boolean dungeonChestsOpenWithAttack = true;
    public static int chestBestColor = 0xFF55FF55;
    public static int chestWorstColor = 0xFFFF5555;
    public static boolean dungeonMobsEnabled = true;
    public static int mobGlowColor = 0xFF55FF55;
    public static boolean dungeonAllyHighlightEnabled = true;
    public static int dungeonAllyGlowColor = 0xFF38BDF8;
    public static boolean dungeonWitherDoorGuideEnabled = true;
    public static boolean dungeonWitherDoorHighlightEnabled = true;
    public static boolean dungeonBloodDoorGuideEnabled = true;
    public static boolean dungeonBloodDoorHighlightEnabled = true;
    public static boolean dungeonBloodRoomMobHighlightEnabled = true;
    public static boolean dungeonBloodRoomNotificationEnabled = true;
    public static boolean minimapEnabled = true;
    public static int minimapSize = 136;
    public static float minimapZoom = 1.0f;
    public static int minimapTransparency = 0;
    public static String minimapShape = "SQUARE";
    public static String minimapOrientation = "NORTH_UP";
    public static boolean minimapShowTerrain = true;
    public static boolean minimapShowPlayers = true;
    public static boolean minimapShowSelf = true;
    public static int minimapUpdateIntervalTicks = 1;
    public static String minimapMarkerStyle = "ARROW";
    public static int minimapMarkerSize = 8;
    public static int minimapMarkerColor = 0xFF55DDFB;
    public static int minimapSelfMarkerColor = 0xFFFF55FF;
    public static int minimapMarkerOpacity = 100;
    public static int minimapOutlineColor = 0xFF101216;
    public static int minimapOutlineWidth = 1;
    /** Opt-in local dungeon telemetry for score and room-classifier calibration. */
    public static boolean dungeonStatsHistoryEnabled = false;
    /** 0 = opaque background, 100 = fully transparent background. */
    public static int dungeonScoreHudTransparency = 15;
    /** false = draggable badge; true = centred score line below the dungeon map. */
    public static boolean dungeonScoreHudUnderMap = false;
    public static int dungeonPathLineColor = 0xFFFFC64A;
    public static int dungeonPathJumpColor = 0xFF55DDFB;
    public static int dungeonPathBlockColor = 0xFF65E6A3;
    public static int threeWeirdosChestColor = 0xFF55FF55;
    public static float dungeonPathLineWidth = 0.075f;
    public static int dungeonPathRefreshInterval = 5;

    public static float guiFontScale = 1.0f;
    public static String guiBackgroundPath = "";
    public static boolean hudEditorGridEnabled = true;

    private ShadowMantleSettings() {}

    public static void load() {
        if (loaded) return;
        loaded = true;
        if (Files.exists(FILE)) {
            try (Reader reader = Files.newBufferedReader(FILE)) {
                VALUES.load(reader);
            } catch (IOException error) {
                System.err.println("[ShadowMantle] Failed to load settings: " + error.getMessage());
            }
        }
        // Migrate the old Dungeon-owned map toggle without overwriting a newer preference.
        if (!VALUES.containsKey("minimap.enabled") && VALUES.containsKey("dungeon.map.hud")) {
            VALUES.setProperty("minimap.enabled", VALUES.getProperty("dungeon.map.hud"));
        }
        VALUES.remove("dungeon.map.hud");
        VALUES.remove("dungeon.waterBoard.enabled"); // Remove the retired Water Board setting from old configs.
        for (String key : Set.copyOf(VALUES.stringPropertyNames())) {
            if (key.startsWith("dungeon.puzzles.") || key.startsWith("gui.hud.puzzle_")
                    || key.startsWith("dungeon.rooms.survey.")
                    || key.startsWith("dungeon.rooms.geometry.")
                    || key.startsWith("dungeon.solvers.threeWeirdos.")
                    || "privacy.surveyOptInConfigured".equals(key)
                    || "gui.dungeonMap.position".equals(key)) {
                VALUES.remove(key);
            }
        }
        bazaarScannerEnabled = bool("bazaar.scanner", true);
        bazaarTooltipsEnabled = bool("bazaar.tooltips", true);
        bazaarSwapOrder = bool("bazaar.swapOrder", false);
        bazaarSellColor = color("bazaar.sellColor", 0xFFFF5555);
        bazaarBuyColor = color("bazaar.buyColor", 0xFF55FF55);
        dungeonChestsEnabled = bool("dungeon.chests.enabled", true);
        chocolateFactoryUpgradeDelayTicks = boundedInt(
                "chocolateFactory.upgradeDelayTicks", 4, 1, 40);
        autoSprintEnabled = bool("player.autoSprint", true);
        experimentationSolverEnabled = bool("experimentation.solver.enabled", true);
        experimentationChronomatronEnabled = bool("experimentation.chronomatron.enabled", true);
        experimentationUltrasequencerEnabled = bool("experimentation.ultrasequencer.enabled", true);
        experimentationSuperpairsEnabled = bool("experimentation.superpairs.enabled", true);
        experimentationAutoSolveEnabled = bool("experimentation.autoSolve.enabled", false);
        experimentationAutoSolveDelayTicks = boundedInt(
                "experimentation.autoSolve.delayTicks", 4, 1, 20);
        dungeonChestsOpenWithAttack = bool("dungeon.chests.attackToOpen", true);
        chestBestColor = color("dungeon.chests.bestColor", 0xFF55FF55);
        chestWorstColor = color("dungeon.chests.worstColor", 0xFFFF5555);
        dungeonMobsEnabled = bool("dungeon.mobs.enabled", true);
        mobGlowColor = color("dungeon.mobs.color", 0xFF55FF55);
        dungeonAllyHighlightEnabled = bool("dungeon.allies.highlight", true);
        dungeonAllyGlowColor = color("dungeon.allies.color", 0xFF38BDF8);
        dungeonWitherDoorGuideEnabled = bool("dungeon.navigation.witherDoor.guide", true);
        dungeonWitherDoorHighlightEnabled = bool("dungeon.navigation.witherDoor.highlight", true);
        dungeonBloodDoorGuideEnabled = bool("dungeon.navigation.bloodDoor.guide", true);
        dungeonBloodDoorHighlightEnabled = bool("dungeon.navigation.bloodDoor.highlight", true);
        dungeonBloodRoomMobHighlightEnabled = bool("dungeon.bloodRoom.mobHighlight", true);
        dungeonBloodRoomNotificationEnabled = bool("dungeon.bloodRoom.notification", true);
        minimapEnabled = bool("minimap.enabled", true);
        minimapSize = boundedInt("minimap.size", 136, 96, 220);
        minimapZoom = boundedFloat("minimap.zoom", 1.0f, 0.25f, 4.0f);
        minimapTransparency = boundedInt("minimap.transparency", 0, 0, 100);
        minimapShape = option("minimap.shape", "SQUARE", "SQUARE", "CIRCLE");
        // The map stays north-up; only the local player arrow follows movement.
        // Old PLAYER_UP values are normalized for backwards-compatible configs.
        minimapOrientation = option("minimap.orientation", "NORTH_UP", "NORTH_UP");
        minimapShowTerrain = bool("minimap.showTerrain", true);
        minimapShowPlayers = bool("minimap.showPlayers", true);
        minimapShowSelf = bool("minimap.showSelf", true);
        minimapUpdateIntervalTicks = boundedInt("minimap.updateIntervalTicks", 1, 1, 40);
        minimapMarkerStyle = option("minimap.markerStyle", "ARROW",
                "TRIANGLE", "ARROW", "CHEVRON", "OUTLINED_ARROW");
        minimapMarkerSize = boundedInt("minimap.markerSize", 8, 4, 16);
        minimapMarkerColor = color("minimap.markerColor", 0xFF55DDFB);
        minimapSelfMarkerColor = color("minimap.selfMarkerColor", 0xFFFF55FF);
        minimapMarkerOpacity = boundedInt("minimap.markerOpacity", 100, 0, 100);
        minimapOutlineColor = color("minimap.outlineColor", 0xFF101216);
        minimapOutlineWidth = boundedInt("minimap.outlineWidth", 1, 0, 4);
        dungeonStatsHistoryEnabled = bool("dungeon.stats.history.enabled", false);
        dungeonScoreHudTransparency = boundedInt("dungeon.score.hud.transparency", 15, 0, 100);
        dungeonScoreHudUnderMap = bool("dungeon.score.hud.underMap", false);
        dungeonPathLineColor = color("dungeon.navigation.path.lineColor", 0xFFFFC64A);
        dungeonPathJumpColor = color("dungeon.navigation.path.jumpColor", 0xFF55DDFB);
        dungeonPathBlockColor = color("dungeon.navigation.path.blockColor", 0xFF65E6A3);
        threeWeirdosChestColor = color("dungeon.threeWeirdos.chestColor", 0xFF55FF55);
        dungeonPathLineWidth = boundedFloat("dungeon.navigation.path.lineWidth", 0.075f, 0.04f, 0.20f);
        dungeonPathRefreshInterval = boundedInt("dungeon.navigation.path.refreshInterval",
                boundedInt("dungeon.navigation.path.drawInterval", 5, 5, 12), 5, 12);
        guiFontScale = scale("gui.fontScale", 1.0f);
        guiBackgroundPath = VALUES.getProperty("gui.backgroundPath", "");
        hudEditorGridEnabled = bool("gui.hud.gridEnabled", true);
        hudReferenceWidth = dimension("gui.hud.referenceWidth", currentScaledWidth(), 320);
        hudReferenceHeight = dimension("gui.hud.referenceHeight", currentScaledHeight(), 180);
        for (Map.Entry<String, int[]> entry : HUD_LAYOUTS.entrySet()) {
            String prefix = "gui.hud." + entry.getKey() + ".";
            int[] transform = entry.getValue();
            transform[0] = boundedInt(prefix + "x", 0, -1000, 1000);
            transform[1] = boundedInt(prefix + "y", 0, -1000, 1000);
            transform[2] = normalizeRotation(boundedInt(prefix + "rotation", 0, 0, 270));
            HUD_VISIBILITY.put(entry.getKey(), bool(prefix + "visible", true));
        }
    }

    public static void save() {
        VALUES.setProperty("bazaar.scanner", Boolean.toString(bazaarScannerEnabled));
        VALUES.setProperty("bazaar.tooltips", Boolean.toString(bazaarTooltipsEnabled));
        VALUES.setProperty("bazaar.swapOrder", Boolean.toString(bazaarSwapOrder));
        VALUES.setProperty("bazaar.sellColor", Integer.toHexString(bazaarSellColor));
        VALUES.setProperty("bazaar.buyColor", Integer.toHexString(bazaarBuyColor));
        VALUES.setProperty("dungeon.chests.enabled", Boolean.toString(dungeonChestsEnabled));
        VALUES.setProperty("chocolateFactory.upgradeDelayTicks",
                Integer.toString(chocolateFactoryUpgradeDelayTicks));
        VALUES.setProperty("player.autoSprint", Boolean.toString(autoSprintEnabled));
        VALUES.setProperty("experimentation.solver.enabled", Boolean.toString(experimentationSolverEnabled));
        VALUES.setProperty("experimentation.chronomatron.enabled", Boolean.toString(experimentationChronomatronEnabled));
        VALUES.setProperty("experimentation.ultrasequencer.enabled", Boolean.toString(experimentationUltrasequencerEnabled));
        VALUES.setProperty("experimentation.superpairs.enabled", Boolean.toString(experimentationSuperpairsEnabled));
        VALUES.setProperty("experimentation.autoSolve.enabled", Boolean.toString(experimentationAutoSolveEnabled));
        VALUES.setProperty("experimentation.autoSolve.delayTicks",
                Integer.toString(experimentationAutoSolveDelayTicks));
        VALUES.setProperty("dungeon.chests.attackToOpen", Boolean.toString(dungeonChestsOpenWithAttack));
        VALUES.setProperty("dungeon.chests.bestColor", Integer.toHexString(chestBestColor));
        VALUES.setProperty("dungeon.chests.worstColor", Integer.toHexString(chestWorstColor));
        VALUES.setProperty("dungeon.mobs.enabled", Boolean.toString(dungeonMobsEnabled));
        VALUES.setProperty("dungeon.mobs.color", Integer.toHexString(mobGlowColor));
        VALUES.setProperty("dungeon.allies.highlight", Boolean.toString(dungeonAllyHighlightEnabled));
        VALUES.setProperty("dungeon.allies.color", Integer.toHexString(dungeonAllyGlowColor));
        VALUES.setProperty("dungeon.navigation.witherDoor.guide", Boolean.toString(dungeonWitherDoorGuideEnabled));
        VALUES.setProperty("dungeon.navigation.witherDoor.highlight", Boolean.toString(dungeonWitherDoorHighlightEnabled));
        VALUES.setProperty("dungeon.navigation.bloodDoor.guide", Boolean.toString(dungeonBloodDoorGuideEnabled));
        VALUES.setProperty("dungeon.navigation.bloodDoor.highlight", Boolean.toString(dungeonBloodDoorHighlightEnabled));
        VALUES.setProperty("dungeon.bloodRoom.mobHighlight", Boolean.toString(dungeonBloodRoomMobHighlightEnabled));
        VALUES.setProperty("dungeon.bloodRoom.notification", Boolean.toString(dungeonBloodRoomNotificationEnabled));
        VALUES.setProperty("minimap.enabled", Boolean.toString(minimapEnabled));
        VALUES.setProperty("minimap.size", Integer.toString(minimapSize));
        VALUES.setProperty("minimap.zoom", Float.toString(minimapZoom));
        VALUES.setProperty("minimap.transparency", Integer.toString(minimapTransparency));
        VALUES.setProperty("minimap.shape", minimapShape);
        VALUES.setProperty("minimap.orientation", minimapOrientation);
        VALUES.setProperty("minimap.showTerrain", Boolean.toString(minimapShowTerrain));
        VALUES.setProperty("minimap.showPlayers", Boolean.toString(minimapShowPlayers));
        VALUES.setProperty("minimap.showSelf", Boolean.toString(minimapShowSelf));
        VALUES.setProperty("minimap.updateIntervalTicks", Integer.toString(minimapUpdateIntervalTicks));
        VALUES.setProperty("minimap.markerStyle", minimapMarkerStyle);
        VALUES.setProperty("minimap.markerSize", Integer.toString(minimapMarkerSize));
        VALUES.setProperty("minimap.markerColor", Integer.toHexString(minimapMarkerColor));
        VALUES.setProperty("minimap.selfMarkerColor", Integer.toHexString(minimapSelfMarkerColor));
        VALUES.setProperty("minimap.markerOpacity", Integer.toString(minimapMarkerOpacity));
        VALUES.setProperty("minimap.outlineColor", Integer.toHexString(minimapOutlineColor));
        VALUES.setProperty("minimap.outlineWidth", Integer.toString(minimapOutlineWidth));
        VALUES.remove("dungeon.map.hud");
        VALUES.setProperty("dungeon.stats.history.enabled", Boolean.toString(dungeonStatsHistoryEnabled));
        VALUES.setProperty("dungeon.score.hud.transparency", Integer.toString(dungeonScoreHudTransparency));
        VALUES.setProperty("dungeon.score.hud.underMap", Boolean.toString(dungeonScoreHudUnderMap));
        VALUES.setProperty("dungeon.navigation.path.lineColor", Integer.toHexString(dungeonPathLineColor));
        VALUES.setProperty("dungeon.navigation.path.jumpColor", Integer.toHexString(dungeonPathJumpColor));
        VALUES.setProperty("dungeon.navigation.path.blockColor", Integer.toHexString(dungeonPathBlockColor));
        VALUES.setProperty("dungeon.threeWeirdos.chestColor", Integer.toHexString(threeWeirdosChestColor));
        VALUES.setProperty("dungeon.navigation.path.lineWidth", Float.toString(dungeonPathLineWidth));
        VALUES.setProperty("dungeon.navigation.path.refreshInterval", Integer.toString(dungeonPathRefreshInterval));
        VALUES.remove("dungeon.navigation.path.drawInterval");
        VALUES.setProperty("gui.fontScale", Float.toString(guiFontScale));
        VALUES.setProperty("gui.backgroundPath", guiBackgroundPath == null ? "" : guiBackgroundPath);
        VALUES.setProperty("gui.hud.gridEnabled", Boolean.toString(hudEditorGridEnabled));
        VALUES.setProperty("gui.hud.referenceWidth", Integer.toString(hudReferenceWidth));
        VALUES.setProperty("gui.hud.referenceHeight", Integer.toString(hudReferenceHeight));
        for (Map.Entry<String, int[]> entry : HUD_LAYOUTS.entrySet()) {
            String prefix = "gui.hud." + entry.getKey() + ".";
            int[] transform = entry.getValue();
            VALUES.setProperty(prefix + "x", Integer.toString(transform[0]));
            VALUES.setProperty(prefix + "y", Integer.toString(transform[1]));
            VALUES.setProperty(prefix + "rotation", Integer.toString(transform[2]));
            VALUES.setProperty(prefix + "visible",
                    Boolean.toString(HUD_VISIBILITY.getOrDefault(entry.getKey(), true)));
        }
        Path temporary = FILE.resolveSibling(FILE.getFileName() + ".tmp");
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                VALUES.store(writer, "ShadowMantle settings");
            }
            try {
                Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException error) {
            System.err.println("[ShadowMantle] Failed to save settings: " + error.getMessage());
        } finally {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException cleanupError) {
                System.err.println("[ShadowMantle] Failed to remove temporary settings file: "
                        + cleanupError.getMessage());
            }
        }
    }

    /**
     * Creates a portable configuration code. The SHA-256 checksum detects
     * accidental payload corruption; it is not a signature and does not prove
     * who created the code or whether its contents are trustworthy.
     * Machine-local background image paths are intentionally excluded.
     */
    public static String createShareCode() {
        save();
        return SettingsShareCode.encode(VALUES, HUD_LAYOUTS.keySet());
    }

    /**
     * Imports compact SM2 profiles and legacy SMCFG1 properties profiles.
     * Machine-local background image paths are preserved.
     */
    public static void importShareCode(String shareCode) throws IOException {
        Properties imported = SettingsShareCode.decode(shareCode, HUD_LAYOUTS.keySet());
        String localBackgroundPath = VALUES.getProperty("gui.backgroundPath",
                guiBackgroundPath == null ? "" : guiBackgroundPath);
        imported.setProperty("gui.backgroundPath", localBackgroundPath);
        if (!imported.containsKey("minimap.enabled") && imported.containsKey("dungeon.map.hud")) {
            imported.setProperty("minimap.enabled", imported.getProperty("dungeon.map.hud"));
        }
        imported.remove("dungeon.map.hud");

        Path temporary = FILE.resolveSibling(FILE.getFileName() + ".import");
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                imported.store(writer, "ShadowMantle settings imported from share code");
            }
            try {
                Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }

        VALUES.clear();
        loaded = false;
        load();
        save();
    }

    private static boolean bool(String key, boolean fallback) {
        return Boolean.parseBoolean(VALUES.getProperty(key, Boolean.toString(fallback)));
    }

    private static int color(String key, int fallback) {
        try {
            return (int) Long.parseLong(VALUES.getProperty(key, Integer.toHexString(fallback)), 16);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static float boundedFloat(String key, float fallback, float minimum, float maximum) {
        try {
            float value = Float.parseFloat(VALUES.getProperty(key, Float.toString(fallback)));
            return Math.max(minimum, Math.min(maximum, value));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static String option(String key, String fallback, String... allowed) {
        String value = VALUES.getProperty(key, fallback);
        for (String candidate : allowed) {
            if (candidate.equals(value)) return value;
        }
        return fallback;
    }

    private static int boundedInt(String key, int fallback, int minimum, int maximum) {
        try {
            int value = Integer.parseInt(VALUES.getProperty(key, Integer.toString(fallback)));
            return Math.max(minimum, Math.min(maximum, value));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    public static int hudOffsetX(String id) {
        return HudViewportScaling.scaleOffset(
                hudTransform(id)[0], hudReferenceWidth, currentScaledWidth());
    }

    public static int hudOffsetY(String id) {
        return HudViewportScaling.scaleOffset(
                hudTransform(id)[1], hudReferenceHeight, currentScaledHeight());
    }

    public static int hudRotation(String id) {
        return hudTransform(id)[2];
    }

    public static boolean hudElementVisible(String id) {
        return HUD_VISIBILITY.getOrDefault(id, true);
    }

    /** Changes visibility; the caller decides when to persist the settings. */
    public static void setHudElementVisible(String id, boolean visible) {
        HUD_VISIBILITY.put(id, visible);
    }

    public static void moveHudElement(String id, int deltaX, int deltaY) {
        int[] transform = hudTransform(id);
        int referenceDeltaX = HudViewportScaling.toReferenceOffset(
                deltaX, hudReferenceWidth, currentScaledWidth());
        int referenceDeltaY = HudViewportScaling.toReferenceOffset(
                deltaY, hudReferenceHeight, currentScaledHeight());
        transform[0] = Math.max(-1000, Math.min(1000, transform[0] + referenceDeltaX));
        transform[1] = Math.max(-1000, Math.min(1000, transform[1] + referenceDeltaY));
        save();
    }

    /** Updates offsets during drag; callers persist once the drag ends. */
    public static void setHudOffset(String id, int x, int y) {
        int[] transform = hudTransform(id);
        int referenceX = HudViewportScaling.toReferenceOffset(
                x, hudReferenceWidth, currentScaledWidth());
        int referenceY = HudViewportScaling.toReferenceOffset(
                y, hudReferenceHeight, currentScaledHeight());
        transform[0] = Math.max(-1000, Math.min(1000, referenceX));
        transform[1] = Math.max(-1000, Math.min(1000, referenceY));
    }

    public static void rotateHudElement(String id) {
        int[] transform = hudTransform(id);
        transform[2] = (transform[2] + 90) % 360;
        save();
    }

    public static void resetHudElement(String id) {
        int[] transform = hudTransform(id);
        transform[0] = 0;
        transform[1] = 0;
        transform[2] = 0;
        save();
    }

    private static int currentScaledWidth() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client == null || client.getWindow() == null
                ? 854 : Math.max(1, client.getWindow().getScaledWidth());
    }

    private static int currentScaledHeight() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client == null || client.getWindow() == null
                ? 480 : Math.max(1, client.getWindow().getScaledHeight());
    }

    private static int dimension(String key, int fallback, int minimum) {
        try {
            int value = Integer.parseInt(VALUES.getProperty(key, Integer.toString(fallback)));
            return value >= minimum && value <= 32768 ? value : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static int[] hudTransform(String id) {
        return HUD_LAYOUTS.computeIfAbsent(id, ignored -> new int[] {0, 0, 0});
    }

    private static int normalizeRotation(int rotation) {
        return Math.floorMod(Math.round(rotation / 90.0f) * 90, 360);
    }

    private static float scale(String key, float fallback) {
        try {
            float value = Float.parseFloat(VALUES.getProperty(key, Float.toString(fallback)));
            return Math.max(0.75f, Math.min(1.40f, value));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}

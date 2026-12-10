package com.keilory.shadowmantle.gui.settings;

import java.util.ArrayList;
import java.util.List;

/**
 * Immutable metadata describing the settings exposed by the GUI.
 *
 * <p>This class deliberately contains no rendering or input handling. The
 * screen is responsible for presenting rows and translating interactions into
 * settings changes; this catalog owns the category/function/row definitions.</p>
 */
public final class SettingsCatalog {
    private static final List<String> CATEGORIES = List.of(
            "Bazaar", "Dungeon", "Minimap", "Experiments", "Movement", "Chocolate Factory", "GUI");

    private static final String[] BAZAAR_FUNCTIONS = {"Scanner", "Tooltips"};
    private static final String[] DUNGEON_FUNCTIONS = {
            "Chests", "Mobs", "Rooms", "Path", "Score HUD", "Stats History", "Three Weirdos"
    };
    private static final String[] MINIMAP_FUNCTIONS = {
            "General", "Map Rendering", "Player Markers", "Performance"
    };
    private static final String[] MOVEMENT_FUNCTIONS = {"Sprint"};
    private static final String[] FACTORY_FUNCTIONS = {"Rabbit optimizer"};
    private static final String[] GUI_FUNCTIONS = {"Interface", "HUD Settings", "Performance"};
    private static final String[] EXPERIMENT_FUNCTIONS = {"Memory games"};

    private SettingsCatalog() {
    }

    public static List<String> categories() {
        return CATEGORIES;
    }

    /**
     * Returns a defensive copy so callers cannot mutate the shared catalog.
     */
    public static String[] functionNames(String category) {
        String[] functions = switch (category) {
            case "Dungeon" -> DUNGEON_FUNCTIONS;
            case "Minimap" -> MINIMAP_FUNCTIONS;
            case "Experiments" -> EXPERIMENT_FUNCTIONS;
            case "Movement" -> MOVEMENT_FUNCTIONS;
            case "Chocolate Factory" -> FACTORY_FUNCTIONS;
            case "GUI" -> GUI_FUNCTIONS;
            default -> BAZAAR_FUNCTIONS;
        };
        return functions.clone();
    }

    /**
     * Builds the setting rows for one visible category/function pair.
     * Returned rows are immutable and can be safely cached by the screen.
     */
    public static List<SettingRow> rowsFor(String category, int selectedFunction) {
        List<SettingRow> result = new ArrayList<>();
        if ("Bazaar".equals(category)) {
            if (selectedFunction == 0) {
                result.add(new SettingRow("Bazaar scanner",
                        "Collects item prices while browsing Bazaar menus",
                        "bazaar.scanner", RowType.TOGGLE));
            } else {
                result.add(new SettingRow("Price tooltips", "Adds Bazaar prices to item tooltips",
                        "bazaar.tooltips", RowType.TOGGLE));
                result.add(new SettingRow("Sell colour", "Colour used for the Sell price",
                        "bazaar.sellColor", RowType.COLOR));
                result.add(new SettingRow("Buy colour", "Colour used for the Buy price",
                        "bazaar.buyColor", RowType.COLOR));
                result.add(new SettingRow("Swap Buy / Sell order",
                        "Display Sell / Buy instead of Buy / Sell",
                        "bazaar.swapOrder", RowType.TOGGLE));
            }
        } else if ("Dungeon".equals(category) && selectedFunction == 0) {
            result.add(new SettingRow("Chest calculator",
                    "Show chest profit calculations and highlights",
                    "dungeon.chests.enabled", RowType.TOGGLE));
            result.add(new SettingRow("Open chests with attack",
                    "Use the attack button (left mouse by default) to open any chest",
                    "dungeon.chests.attackToOpen", RowType.TOGGLE));
            result.add(new SettingRow("Best result colour",
                    "Highlight the most profitable chest",
                    "dungeon.chests.bestColor", RowType.COLOR));
            result.add(new SettingRow("Worst result colour",
                    "Highlight the least profitable chest",
                    "dungeon.chests.worstColor", RowType.COLOR));
        } else if ("Dungeon".equals(category) && selectedFunction == 1) {
            result.add(new SettingRow("Mob glow", "Highlight detected dungeon mobs",
                    "dungeon.mobs.enabled", RowType.TOGGLE));
            result.add(new SettingRow("Glow colour", "Colour used for dungeon mob outlines",
                    "dungeon.mobs.color", RowType.COLOR));
            result.add(new SettingRow("Ally highlight", "Outline real party members in dungeons",
                    "dungeon.allies.highlight", RowType.TOGGLE));
            result.add(new SettingRow("Ally colour", "Colour used for party member outlines",
                    "dungeon.allies.color", RowType.COLOR));
        } else if ("Dungeon".equals(category) && selectedFunction == 2) {
            result.add(new SettingRow("Wither Door Guide",
                    "Route to the nearest closed Wither Door after a key pickup",
                    "dungeon.navigation.witherDoor.guide", RowType.TOGGLE));
            result.add(new SettingRow("Wither Door Highlight",
                    "Outline detected Wither Doors through the room",
                    "dungeon.navigation.witherDoor.highlight", RowType.TOGGLE));
            result.add(new SettingRow("Blood Door Guide",
                    "Route to the Blood Door after picking up a Blood Key",
                    "dungeon.navigation.bloodDoor.guide", RowType.TOGGLE));
            result.add(new SettingRow("Blood Door Highlight",
                    "Outline detected Blood Doors through the room",
                    "dungeon.navigation.bloodDoor.highlight", RowType.TOGGLE));
            result.add(new SettingRow("Blood Room Player Highlight",
                    "Outline fake player entities during the Watcher encounter",
                    "dungeon.bloodRoom.mobHighlight", RowType.TOGGLE));
            result.add(new SettingRow("Blood Room Ready Alert",
                    "Notify when the Watcher has finished spawning mobs",
                    "dungeon.bloodRoom.notification", RowType.TOGGLE));
        } else if ("Dungeon".equals(category) && selectedFunction == 5) {
            result.add(new SettingRow("Dungeon Stats History",
                    "Record dungeon inputs, room classifications, score estimates and end results locally. Files are saved under config/shadowmantle/dungeon-stats-history-v1",
                    "dungeon.stats.history.enabled", RowType.TOGGLE));
        } else if ("Dungeon".equals(category) && selectedFunction == 6) {
            result.add(new SettingRow("Correct chest colour",
                    "Outline colour for the reward chest selected by Three Weirdos",
                    "dungeon.threeWeirdos.chestColor", RowType.COLOR));
        } else if ("Dungeon".equals(category) && selectedFunction == 4) {
            result.add(new SettingRow("Score panel",
                    "Show or hide the live dungeon score panel",
                    "dungeon.score.hud", RowType.TOGGLE));
            result.add(new SettingRow("Display position",
                    "Choose a draggable rank badge or centred score text below the minimap",
                    "dungeon.score.hud.underMap", RowType.SCORE_MODE));
            result.add(new SettingRow("Background transparency",
                    "0% is opaque; 100% is fully transparent (floating badge only)",
                    "dungeon.score.hud.transparency", RowType.SCORE_TRANSPARENCY));
            result.add(new SettingRow("HUD positioning",
                    "Open the live HUD editor to drag the floating score badge",
                    "dungeon.score.hud.editor", RowType.HUD_SETTINGS));
        } else if ("Dungeon".equals(category) && selectedFunction == 3) {
            result.add(new SettingRow("Walk line colour",
                    "Colour used for normal path segments",
                    "dungeon.navigation.path.lineColor", RowType.COLOR));
            result.add(new SettingRow("Jump arc colour",
                    "Colour used to distinguish sprint jumps over gaps",
                    "dungeon.navigation.path.jumpColor", RowType.COLOR));
            result.add(new SettingRow("Block highlight colour",
                    "Outline colour for every block along the route",
                    "dungeon.navigation.path.blockColor", RowType.COLOR));
            result.add(new SettingRow("Line thickness",
                    "World-space thickness of the route and jump arc",
                    "dungeon.navigation.path.lineWidth", RowType.LINE_WIDTH));
            result.add(new SettingRow("Route refresh interval",
                    "Minimum ticks between route recalculations when you leave the line",
                    "dungeon.navigation.path.refreshInterval", RowType.PATH_REFRESH));
        } else if ("Minimap".equals(category) && selectedFunction == 0) {
            result.add(new SettingRow("Enable Minimap",
                    "Show the independent ShadowMantle map HUD",
                    "minimap.enabled", RowType.TOGGLE));
            result.add(new SettingRow("Map size",
                    "Rendered diameter or width in GUI pixels",
                    "minimap.size", RowType.MINIMAP_VALUE));
            result.add(new SettingRow("Map zoom",
                    "Zoom the fixed north-up map; the player arrow moves across it",
                    "minimap.zoom", RowType.MINIMAP_VALUE));
            result.add(new SettingRow("Map transparency",
                    "Transparency of the map terrain layer",
                    "minimap.transparency", RowType.MINIMAP_VALUE));
            result.add(new SettingRow("HUD position",
                    "Move the minimap in the live HUD editor",
                    "minimap.position", RowType.HUD_SETTINGS));
        } else if ("Minimap".equals(category) && selectedFunction == 1) {
            result.add(new SettingRow("Show terrain",
                    "Render the filled-map colour layer",
                    "minimap.showTerrain", RowType.TOGGLE));
            result.add(new SettingRow("Map shape",
                    "Choose a square or circular viewport",
                    "minimap.shape", RowType.MINIMAP_OPTION));
        } else if ("Minimap".equals(category) && selectedFunction == 2) {
            result.add(new SettingRow("Show other players",
                    "Render player map decorations as directional markers",
                    "minimap.showPlayers", RowType.TOGGLE));
            result.add(new SettingRow("Show own marker",
                    "Show an arrow at your map position pointing along your actual movement",
                    "minimap.showSelf", RowType.TOGGLE));
            result.add(new SettingRow("Arrow style",
                    "Triangle, Arrow, Chevron or Outlined Arrow",
                    "minimap.markerStyle", RowType.MINIMAP_OPTION));
            result.add(new SettingRow("Arrow size",
                    "Player marker size in GUI pixels",
                    "minimap.markerSize", RowType.MINIMAP_VALUE));
            result.add(new SettingRow("Own arrow color",
                    "Colour used only for your live position marker",
                    "minimap.selfMarkerColor", RowType.COLOR));
            result.add(new SettingRow("Other players' arrow color",
                    "Colour used for party-member direction markers",
                    "minimap.markerColor", RowType.COLOR));
            result.add(new SettingRow("Arrow opacity",
                    "Opacity of player markers",
                    "minimap.markerOpacity", RowType.MINIMAP_VALUE));
            result.add(new SettingRow("Outline color",
                    "Colour used around player markers",
                    "minimap.outlineColor", RowType.COLOR));
            result.add(new SettingRow("Outline thickness",
                    "Geometric marker outline width in pixels",
                    "minimap.outlineWidth", RowType.MINIMAP_VALUE));
        } else if ("Minimap".equals(category) && selectedFunction == 3) {
            result.add(new SettingRow("Data update interval",
                    "Ticks between map-buffer and decoration snapshots (1-40)",
                    "minimap.updateIntervalTicks", RowType.MINIMAP_VALUE));
        } else if ("Movement".equals(category)) {
            result.add(new SettingRow("Auto Sprint",
                    "Automatically sprint while moving forward; holding sneak pauses it",
                    "player.autoSprint", RowType.TOGGLE));
        } else if ("Experiments".equals(category)) {
            result.add(new SettingRow("Memory game helpers",
                    "Master switch for all experimentation minigame helpers",
                    "experimentation.solver.enabled", RowType.TOGGLE));
            result.add(new SettingRow("Chronomatron",
                    "Remember the pattern and show the click order",
                    "experimentation.chronomatron.enabled", RowType.TOGGLE));
            result.add(new SettingRow("Ultrasequencer",
                    "Mark numbered slots in the correct order",
                    "experimentation.ultrasequencer.enabled", RowType.TOGGLE));
            result.add(new SettingRow("Superpairs",
                    "Remember revealed cards and mark matching pairs",
                    "experimentation.superpairs.enabled", RowType.TOGGLE));
            result.add(new SettingRow("Auto solve",
                    "Automatically click the captured Chronomatron / Ultrasequencer sequence",
                    "experimentation.autoSolve.enabled", RowType.TOGGLE));
            result.add(new SettingRow("Auto-click delay",
                    "Ticks between clicks; 20 ticks = 1 second (right-click to increase)",
                    "experimentation.autoSolve.delayTicks", RowType.EXPERIMENTATION_DELAY));
        } else if ("Chocolate Factory".equals(category)) {
            result.add(new SettingRow("Upgrade delay",
                    "Pause before the next promotion attempt; 20 ticks = 1 second",
                    "chocolateFactory.upgradeDelayTicks", RowType.FACTORY_DELAY));
        } else if ("GUI".equals(category) && selectedFunction == 0) {
            result.add(new SettingRow("Font size",
                    "Adjust the text scale used across this settings screen",
                    "gui.fontScale", RowType.FONT_SIZE));
            result.add(new SettingRow("Background image",
                    "Choose an image from your computer",
                    "gui.backgroundPath", RowType.BACKGROUND));
            result.add(new SettingRow("Config sharing",
                    "Export a portable share code or import another player's settings",
                    "gui.config.share", RowType.CONFIG_SHARING));
        } else if ("GUI".equals(category) && selectedFunction == 2) {
            result.add(new SettingRow("Animation quality",
                    "Maximum, balanced, minimal, off, or automatic quality adaptation",
                    "gui.animation.quality", RowType.ANIMATION_QUALITY));
            result.add(new SettingRow("Reduce motion",
                    "Disable movement and secondary effects for accessibility",
                    "gui.reduceMotion", RowType.REDUCE_MOTION));
        } else if ("GUI".equals(category)) {
            result.add(new SettingRow("HUD Settings",
                    "Open the visual editor to select, preview, move and rotate any HUD element",
                    "gui.hud.editor", RowType.HUD_SETTINGS));
        }
        return List.copyOf(result);
    }

    public enum RowType {
        TOGGLE, COLOR, FONT_SIZE, BACKGROUND, LINE_WIDTH, PATH_REFRESH,
        FACTORY_DELAY, EXPERIMENTATION_DELAY, HUD_SETTINGS, CONFIG_SHARING,
        SCORE_TRANSPARENCY, SCORE_MODE, ANIMATION_QUALITY, REDUCE_MOTION,
        MINIMAP_OPTION, MINIMAP_VALUE
    }

    public record SettingRow(String label, String description, String key, RowType type,
                             String hoverAnimationKey, String toggleAnimationKey,
                             String valueAnimationKey) {
        public SettingRow(String label, String description, String key, RowType type) {
            this(label, description, key, type, key + ".hover", key + ".toggle", key + ".value");
        }
    }
}

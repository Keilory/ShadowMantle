package com.keilory.shadowmantle.core.minimap;

import com.keilory.shadowmantle.mixin.PlayerListHudAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Calibrates Hypixel's Magical Map into the same six-by-six dungeon coordinate
 * space used by dungeon map mods such as Krypt and IllegalMap.
 *
 * The entrance's map colour (30) identifies the room-grid phase. Room tiles are
 * separated by a four-pixel gap, and F1/Entrance maps use the known extra grid
 * offset used by the server's dungeon map layout.
 */
public final class DungeonMapCalibration {
    private static final int MAP_SIZE = 128;
    private static final int ENTRANCE_COLOR = 30;
    private static final int MIN_ENTRANCE_SPAN = 15;
    private static final int ROOM_GAP = 4;
    private static final int ROOM_COUNT = 6;
    private static final int MAP_MARGIN = 20;
    private static final Pattern FLOOR_PATTERN = Pattern.compile(
            "(?i)\\bEntrance\\b|\\b[FM]([1-7])\\b|\\bFloor\\s*([1-7])\\b|\\bMaster\\s+Mode\\s*([1-7])\\b");

    private DungeonMapCalibration() {
    }

    /**
     * Returns Hypixel dungeon-map pixels per world block without depending on
     * tab-list floor text. The 16px and 18px room variants map to 20px and 22px
     * grid strides for each 32-block room.
     */
    public static double mapPixelsPerBlock(byte[] colors) {
        if (colors == null || colors.length < MAP_SIZE * MAP_SIZE) return 0.0;
        Point entrance = findEntrance(colors);
        if (entrance == null) return 0.0;
        int roomSize = measureEntrance(colors, entrance);
        if (roomSize != 16 && roomSize != 18) return 0.0;
        return (roomSize + ROOM_GAP) / 32.0;
    }

    /**
     * @param colors raw 128x128 MapState colour buffer
     * @param floorNumber 0 for Entrance, 1 for F1/M1, 2..7 for the remaining floors
     * @return the calibrated room-grid crop, or null until the Magical Map is ready
     */
    public static Calibration calibrate(byte[] colors, int floorNumber) {
        if (colors == null || colors.length < MAP_SIZE * MAP_SIZE
                || floorNumber < 0 || floorNumber > 7) return null;

        Point entrance = findEntrance(colors);
        if (entrance == null) return null;

        int roomSize = measureEntrance(colors, entrance);
        if (roomSize < MIN_ENTRANCE_SPAN || roomSize > 32) return null;

        int stride = roomSize + ROOM_GAP;
        int originX = Math.floorMod(entrance.x(), stride);
        int originZ = Math.floorMod(entrance.z(), stride);

        if (floorNumber == 0 || floorNumber == 1) originX += stride;
        if (floorNumber == 0) originZ += stride;

        int regionSize = roomSize * ROOM_COUNT + MAP_MARGIN;
        return new Calibration(originX, originZ, roomSize, stride, regionSize, floorNumber);
    }

    /** Reads the floor label from Hypixel's tab header/footer and sidebar. */
    public static int floorNumber(MinecraftClient client) {
        if (client == null || client.inGameHud == null) return 2;

        StringBuilder text = new StringBuilder();
        PlayerListHud hud = client.inGameHud.getPlayerListHud();
        if (hud instanceof PlayerListHudAccessor accessor) {
            append(text, accessor.fakePixel$getHeader());
            append(text, accessor.fakePixel$getFooter());
            List<PlayerListEntry> entries = accessor.fakePixel$collectPlayerEntries();
            for (PlayerListEntry entry : entries) {
                append(text, hud.getPlayerName(entry));
                append(text, entry.getDisplayName());
            }
        }

        if (client.world != null) {
            Scoreboard scoreboard = client.world.getScoreboard();
            ScoreboardObjective sidebar = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
            if (sidebar != null) {
                append(text, sidebar.getDisplayName());
                for (ScoreboardEntry entry : scoreboard.getScoreboardEntries(sidebar)) {
                    if (!entry.hidden()) {
                        append(text, entry.name());
                        append(text, entry.display());
                    }
                }
            }
        }

        return parseFloorNumber(text.toString());
    }

    static int parseFloorNumber(String text) {
        Matcher matcher = FLOOR_PATTERN.matcher(stripFormatting(text));
        while (matcher.find()) {
            String match = matcher.group();
            if (match.toLowerCase(java.util.Locale.ROOT).contains("entrance")) return 0;
            String number = matcher.group(1) != null ? matcher.group(1)
                    : matcher.group(2) != null ? matcher.group(2) : matcher.group(3);
            if (number != null) return Integer.parseInt(number);
        }
        return -1;
    }

    private static Point findEntrance(byte[] colors) {
        for (int z = 0; z <= MAP_SIZE - MIN_ENTRANCE_SPAN - 1; z++) {
            for (int x = 0; x <= MAP_SIZE - MIN_ENTRANCE_SPAN - 1; x++) {
                if (colorAt(colors, x, z) != ENTRANCE_COLOR) continue;
                if (colorAt(colors, x + MIN_ENTRANCE_SPAN, z) != ENTRANCE_COLOR) continue;
                if (colorAt(colors, x, z + MIN_ENTRANCE_SPAN) != ENTRANCE_COLOR) continue;
                return new Point(x, z);
            }
        }
        return null;
    }

    private static int measureEntrance(byte[] colors, Point entrance) {
        int width = 0;
        while (entrance.x() + width < MAP_SIZE
                && colorAt(colors, entrance.x() + width, entrance.z()) == ENTRANCE_COLOR) {
            width++;
        }
        return width;
    }

    private static int colorAt(byte[] colors, int x, int z) {
        return Byte.toUnsignedInt(colors[z * MAP_SIZE + x]);
    }

    private static void append(StringBuilder target, Text value) {
        if (value != null) target.append(' ').append(value.getString());
    }

    private static void append(StringBuilder target, String value) {
        if (value != null) target.append(' ').append(value);
    }

    private static String stripFormatting(String value) {
        return value == null ? "" : value.replaceAll("§.", "");
    }

    private record Point(int x, int z) {
    }

    public record Calibration(int originX, int originZ, int roomSize,
                              int stride, int regionSize, int floorNumber) {
        public Calibration {
            if (roomSize <= 0 || stride <= 0 || regionSize <= 0) {
                throw new IllegalArgumentException("Invalid dungeon map calibration");
            }
        }
    }
}

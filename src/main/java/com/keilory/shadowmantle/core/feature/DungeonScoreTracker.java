package com.keilory.shadowmantle.core.feature;

import com.keilory.shadowmantle.config.ShadowMantleSettings;
import com.keilory.shadowmantle.core.render.HudLayoutTransform;
import com.keilory.shadowmantle.core.render.HudLayoutEditorState;
import com.keilory.shadowmantle.mixin.PlayerListHudAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.item.FilledMapItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.map.MapState;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Collects score inputs from the live dungeon tab list and server chat. */
public final class DungeonScoreTracker {
    private static volatile Integer displayedScore;
    private static volatile String displayedRank;
    private static final Pattern FLOOR_PATTERN = Pattern.compile(
            "(?i)\\b(?:(?:Master Mode\\s*)?M([1-7])|F([0-7])|Floor\\s*([0-7])|Entrance)\\b");
    private static final Pattern PARTY_DEATHS_PATTERN = Pattern.compile(
            "(?i)\\bDeaths?\\s*:?\\s*\\d+\\s*\\(\\s*(\\d+)\\s*\\)");
    private static final Pattern CLEARED_PATTERN = Pattern.compile(
            "(?i)\\b(?:Dungeon Cleared|Cleared)\\s*:?\\s*(\\d+(?:\\.\\d+)?)\\s*%");
    private static final Pattern SECRETS_PATTERN = Pattern.compile(
            "(?i)\\bSecrets? Found\\s*:?\\s*(?:(\\d+)\\s*/\\s*(\\d+)|(\\d+(?:\\.\\d+)?)\\s*%)");
    private static final Pattern SECRETS_COUNT_PATTERN = Pattern.compile(
            "(?i)\\bSecrets? Found\\s*:?\\s*(\\d+)\\s*$", Pattern.MULTILINE);
    private static final Pattern CRYPTS_PATTERN = Pattern.compile(
            "(?i)\\bCrypts?\\s*:?\\s*(\\d+)(?:\\s*/\\s*(\\d+))?");
    private static final Pattern COMPLETED_ROOMS_PATTERN = Pattern.compile(
            "(?i)\\bCompleted Rooms\\s*:?\\s*(\\d+)");
    private static final Pattern OPENED_ROOMS_PATTERN = Pattern.compile(
            "(?i)\\bOpened Rooms\\s*:?\\s*(\\d+)");
    private static final Pattern SERVER_PATTERN = Pattern.compile(
            "(?i)\\bServer\\s*:\\s*([a-z0-9._-]+)");
    private static final Pattern ACTUAL_COMPONENT_PATTERN = Pattern.compile(
            "(?i)\\b(Skill|Explor(?:ation)?|Speed|Bonus)\\s*[:=]?\\s*(\\d+)");
    private static final Pattern ACTUAL_SCORE_PATTERN = Pattern.compile(
            "(?i)\\b(?:(?:Team|Total|Dungeon)\\s+)?Score\\s*[:=]?\\s*(\\d{2,3})\\b");
    private static final Pattern TEAM_SCORE_RESULT_PATTERN = Pattern.compile(
            "(?i)\\bTeam\\s+Score\\s*[:=]?\\s*(\\d{2,3})\\s*\\(\\s*(S\\+|S|A|B|C|D)\\s*\\)");
    private static final Pattern ENTRANCE_FLOOR_MESSAGE_PATTERN = Pattern.compile(
            "(?i)\\bthrough\\s+the\\s+Entrance\\b");
    private static final Pattern ACTUAL_RANK_SCORE_PATTERN = Pattern.compile(
            "(?i)\\b(\\d{2,3})\\s+(S\\+|S|A|B|C|D)\\s+Rank\\b");
    private static final Pattern ACTUAL_RANK_PATTERN = Pattern.compile(
            "(?i)\\bRank\\s*:?\\s*(S\\+|S|A|B|C|D)\\b");
    private static final Pattern HISTORY_CHAT_PATTERN = Pattern.compile(
            "(?i)\\b(secret|crypt|death|skill|exploration|speed|bonus|score|rank|puzzle|mimic|paul|room|completed|opened|cleared|watcher|boss|blood key|wither key)\\b");
    private static final Pattern DURATION_PATTERN = Pattern.compile(
            "(?i)(?:(\\d+)\\s*h(?:ours?)?\\s*)?(?:(\\d+)\\s*m(?:in(?:utes?)?)?\\s*)?(?:(\\d+)\\s*s(?:ec(?:onds?)?)?)?");
    private static final Pattern CLOCK_PATTERN = Pattern.compile(
            "(?i)(?:(?:Time\\s+)?Elapsed|Time)\\s*:?\\s*(?:(\\d+):)?(\\d{1,2}):(\\d{2})");
    private static final Pattern ELAPSED_PATTERN = Pattern.compile(
            "(?i)(?:(?:Time\\s+)?Elapsed|Time)\\s*:?\\s*((?:\\d+\\s*h(?:ours?)?\\s*)?(?:\\d+\\s*m(?:in(?:utes?)?)?\\s*)?(?:\\d+\\s*s(?:ec(?:onds?)?)?)?)");

    private static final Pattern MIMIC_KILLED_PATTERN =
            Pattern.compile("(?i)\\bMimic\\s*:?\\s*(?:Killed|Dead|Yes|✔)");
    private static final Pattern MIMIC_ALIVE_PATTERN =
            Pattern.compile("(?i)\\bMimic\\s*:?\\s*(?:Alive|No|✖)");
    private static final Pattern PAUL_BONUS_PATTERN =
            Pattern.compile("(?i)\\b(?:Paul Bonus|EZPZ Bonus|Paul's EZPZ)\\b");
    private static final Pattern MAYOR_PATTERN = Pattern.compile(
            "(?im)^\\s*(?:Current Mayor|Winner)\\s*:\\s*([^\\r\\n]+?)\\s*$");
    private static final Pattern SPIRIT_PET_PENALTY_PATTERN = Pattern.compile(
            "(?i)(?:your spirit pet reduced your death score penalty to 1|spirit pet.*(?:doesn't count|does not count))");
    private static final Pattern BLOOD_DOOR_OPEN_PATTERN = Pattern.compile(
            "(?i)the blood door has been opened");

    private boolean active;
    private String floor;
    // The dungeon sidebar's counter is party-wide and feeds group Skill score.
    private Integer partyDeaths;
    private Integer failedPuzzles;
    private Integer secretsFound;
    private Double clearedPercent;
    private Double secretsPercent;
    private Integer crypts;
    private Boolean mimicKilled;
    private Boolean paulBonus;
    private Boolean spiritBonus;
    private Boolean bloodDoorOpen;
    private Integer elapsedSeconds;
    private Integer completedRooms;
    private Integer openedRooms;
    private Integer totalRooms;
    private String serverId;
    private final DungeonRunHistoryRecorder history = new DungeonRunHistoryRecorder();
    private Integer actualScore;
    private Integer actualSkill;
    private Integer actualExploration;
    private Integer actualSpeed;
    private Integer actualBonus;
    private String actualRank;
    private long lastTabRefresh;
    private BlockPos currentRoom;
    private String roomLabel = "Unknown";

    public void onGameMessage(Text message) {
        onGameMessage(message, false);
    }

    public void onGameMessage(Text message, boolean overlay) {
        if (!active || message == null) return;
        String rawLine = strip(message.getString());
        String line = rawLine.toLowerCase(Locale.ROOT);
        if (floorFromMessage(rawLine) != null) floor = "E";
        history.recordChat(rawLine, overlay);
        readActualResult(rawLine);
        if (isSpiritPetPenaltyMessage(rawLine)) spiritBonus = true;
        if (isBloodDoorOpenedMessage(rawLine)) bloodDoorOpen = true;
        if (isPuzzleFailureMessage(rawLine)) {
            failedPuzzles = (failedPuzzles == null ? 0 : failedPuzzles) + 1;
        }
        if (line.contains("mimic") && (line.contains("killed")
                || line.contains("slain") || line.contains("defeated"))) {
            mimicKilled = true;
        }
        if (line.contains("ezpz") && line.contains("paul")) {
            paulBonus = true;
        }
    }

    public void tick(MinecraftClient client) {
        boolean inDungeon = client != null && client.player != null && client.world != null
                && DungeonMobGlow.isDungeonArea(client);
        if (!inDungeon) {
            if (active) {
                readTabList(client);
                finishHistoryRun("dungeon_exit");
                reset();
            }
            return;
        }

        if (!active) start();
        if (ShadowMantleSettings.dungeonStatsHistoryEnabled) {
            if (!history.isRecording()) beginHistoryRun();
        } else if (history.isRecording()) {
            finishHistoryRun("disabled");
        }
        history.updateRoom(DungeonRoomDetectionFeature.currentContext());
        BlockPos room = DungeonRoomTransform.physicalCorner(client.player.getBlockPos());
        currentRoom = room;

        long now = System.currentTimeMillis();
        if (now - lastTabRefresh < 500L) return;
        lastTabRefresh = now;
        readTabList(client);
        updateScoreDisplay();
        if (history.isSnapshotDue()) {
            history.recordSnapshot(DungeonRoomDetectionFeature.currentContext(), currentEstimate(),
                    historyMetrics(), roomLabel);
        }
    }

    private void start() {
        displayedScore = null;
        displayedRank = null;
        active = true;
        floor = null;
        partyDeaths = null;
        spiritBonus = null;
        bloodDoorOpen = null;
        failedPuzzles = 0;
        secretsFound = null;
        clearedPercent = null;
        secretsPercent = null;
        crypts = null;
        mimicKilled = null;
        paulBonus = null;
        elapsedSeconds = null;
        completedRooms = null;
        openedRooms = null;
        totalRooms = null;
        serverId = null;
        lastTabRefresh = 0L;
        currentRoom = null;
        roomLabel = "Unknown";
        history.reset();
        actualScore = null;
        actualSkill = null;
        actualExploration = null;
        actualSpeed = null;
        actualBonus = null;
        actualRank = null;
        if (ShadowMantleSettings.dungeonStatsHistoryEnabled) beginHistoryRun();
    }

    public static String underMapScoreText() {
        Integer score = displayedScore;
        String rank = displayedRank;
        return score == null || rank == null ? null : compactScoreText(score, rank);
    }

    public static int underMapRankColor() {
        return rankColor(displayedRank);
    }

    static String compactScoreText(int score, String rank) {
        return score + "  ·  " + rank;
    }

    static String displayRankForScore(int score) {
        return DungeonScoreCalculator.rankFor(score);
    }

    private void updateScoreDisplay() {
        if (!active) {
            displayedScore = null;
            displayedRank = null;
            return;
        }
        DungeonScoreCalculator.Estimate estimate = currentEstimate();
        displayedScore = actualScore == null ? estimate.minimum() : actualScore;
        // The HUD rank must always correspond to the score currently shown.
        // The server's result rank is retained separately for run-history data.
        displayedRank = displayRankForScore(displayedScore);
    }

    private static int rankColor(String rank) {
        if (rank == null) return 0xFFB8BEC6;
        return switch (rank) {
            case "S+" -> 0xFFFFD45E;
            case "S" -> 0xFFFFA64D;
            case "A" -> 0xFF55DDFB;
            case "B" -> 0xFF75D7A2;
            case "C" -> 0xFFB8BEC6;
            default -> 0xFFFF7777;
        };
    }

    private static int darken(int color) {
        int red = (color >> 16 & 0xFF) / 3;
        int green = (color >> 8 & 0xFF) / 3;
        int blue = (color & 0xFF) / 3;
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    public void setRoomLabel(String label) {
        roomLabel = label == null || label.isBlank() ? "Unknown" : label;
    }

    private void readTabList(MinecraftClient client) {
        if (client == null || client.inGameHud == null) return;
        PlayerListHud hud = client.inGameHud.getPlayerListHud();
        if (!(hud instanceof PlayerListHudAccessor accessor)) return;

        List<String> lines = new ArrayList<>();
        addText(lines, accessor.fakePixel$getHeader());
        addText(lines, accessor.fakePixel$getFooter());
        for (PlayerListEntry entry : accessor.fakePixel$collectPlayerEntries()) {
            addText(lines, hud.getPlayerName(entry));
            addText(lines, entry.getDisplayName());
        }
        addSidebarText(client, lines);
        String joined = String.join("\n", lines);
        readActualResult(joined);

        Matcher floorMatch = FLOOR_PATTERN.matcher(joined);
        if (floorMatch.find()) {
            if (floorMatch.group(1) != null) floor = "M" + floorMatch.group(1);
            else if (floorMatch.group(2) != null) floor = "F" + floorMatch.group(2);
            else if (floorMatch.group(3) != null) floor = "F" + floorMatch.group(3);
            else floor = "E";
        }

        Integer parsedDeaths = partyDeathsFromTab(joined);
        if (parsedDeaths != null) partyDeaths = parsedDeaths;


        Matcher match = CLEARED_PATTERN.matcher(joined);
        while (match.find()) clearedPercent = parseDouble(match.group(1), clearedPercent);

        match = SECRETS_PATTERN.matcher(joined);
        if (match.find()) {
            if (match.group(1) != null && match.group(2) != null) {
                int found = parseInt(match.group(1), 0);
                int total = parseInt(match.group(2), 0);
                if (total > 0) secretsPercent = Math.min(100.0, found * 100.0 / total);
            } else if (match.group(3) != null) {
                secretsPercent = parseDouble(match.group(3), secretsPercent);
            }
        }

        Matcher secretCount = SECRETS_COUNT_PATTERN.matcher(joined);
        if (secretCount.find()) secretsFound = parseInt(secretCount.group(1), secretsFound);

        Integer parsedCrypts = cryptCountFromTab(joined);
        if (parsedCrypts != null) crypts = parsedCrypts;

        match = COMPLETED_ROOMS_PATTERN.matcher(joined);
        while (match.find()) {
            int parsedRooms = parseInt(match.group(1), 0);
            completedRooms = Math.max(completedRooms == null ? 0 : completedRooms, parsedRooms);
        }
        match = OPENED_ROOMS_PATTERN.matcher(joined);
        while (match.find()) {
            int parsedRooms = parseInt(match.group(1), 0);
            openedRooms = Math.max(openedRooms == null ? 0 : openedRooms, parsedRooms);
        }
        if (DungeonMobGlow.isDungeonArea(client)) {
            String detectedServer = serverFromTab(joined);
            if (detectedServer != null) serverId = detectedServer;
        }
        history.setRawMetrics(DungeonRunHistoryRecorder.collectHistoryEvidence(joined));

        totalRooms = findTotalRooms(client);
        // The server's explicit Dungeon Cleared percentage is authoritative.
        // Infer it from the map only when the sidebar does not expose that value.
        if (clearedPercent == null) {
            if (completedRooms != null && totalRooms != null && totalRooms > 0) {
                clearedPercent = Math.min(100.0, completedRooms * 100.0 / totalRooms);
            } else if (completedRooms != null && completedRooms == 0) {
                clearedPercent = 0.0;
            }
        }

        Integer parsedElapsed = parseElapsed(joined);
        if (parsedElapsed != null) elapsedSeconds = parsedElapsed;

        if (MIMIC_KILLED_PATTERN.matcher(joined).find()) {
            mimicKilled = true;
        } else if (MIMIC_ALIVE_PATTERN.matcher(joined).find()) {
            mimicKilled = false;
        }
        Boolean detectedPaulMayor = paulBonusFromTab(joined);
        if (detectedPaulMayor != null) paulBonus = detectedPaulMayor;
        if (PAUL_BONUS_PATTERN.matcher(joined).find()) {
            paulBonus = true;
        }
    }


    private static void addSidebarText(MinecraftClient client, List<String> lines) {
        if (client == null || client.world == null) return;
        Scoreboard scoreboard = client.world.getScoreboard();
        ScoreboardObjective objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (objective == null) return;

        addText(lines, objective.getDisplayName());
        for (ScoreboardEntry entry : scoreboard.getScoreboardEntries(objective)) {
            if (entry.hidden()) continue;
            addText(lines, entry.name());
            addText(lines, entry.display());
        }
    }

    private void beginHistoryRun() {
        if (history.isRecording() || !ShadowMantleSettings.dungeonStatsHistoryEnabled) return;
        history.begin();
        actualScore = null;
        actualSkill = null;
        actualExploration = null;
        actualSpeed = null;
        actualBonus = null;
        actualRank = null;
    }

    static String floorFromMessage(String message) {
        return message != null && ENTRANCE_FLOOR_MESSAGE_PATTERN.matcher(message).find() ? "E" : null;
    }

    static String serverFromTab(String joined) {
        Matcher matcher = SERVER_PATTERN.matcher(joined == null ? "" : joined);
        return matcher.find() ? matcher.group(1) : null;
    }

    static String rankFromTeamScoreResult(String message) {
        Matcher matcher = TEAM_SCORE_RESULT_PATTERN.matcher(message == null ? "" : message);
        return matcher.find() ? matcher.group(2).toUpperCase(Locale.ROOT) : null;
    }

    static Integer partyDeathsFromTab(String joined) {
        String text = joined == null ? "" : joined;
        Matcher partyDeaths = PARTY_DEATHS_PATTERN.matcher(text);
        if (partyDeaths.find()) return parseInt(partyDeaths.group(1), null);
        return null;
    }

    static Boolean paulBonusFromTab(String joined) {
        Matcher matcher = MAYOR_PATTERN.matcher(joined == null ? "" : joined);
        if (!matcher.find()) return null;
        return matcher.group(1).trim().equalsIgnoreCase("Paul");
    }

    static Integer cryptCountFromTab(String joined) {
        Matcher matcher = CRYPTS_PATTERN.matcher(joined == null ? "" : joined);
        if (!matcher.find()) return null;
        // A/B is a progress counter, not a completed crypt count for score.
        return matcher.group(2) == null ? parseInt(matcher.group(1), 0) : 0;
    }

    static boolean isPuzzleFailureMessage(String message) {
        return message != null && strip(message).contains("PUZZLE FAIL!");
    }

    static boolean isSpiritPetPenaltyMessage(String message) {
        return SPIRIT_PET_PENALTY_PATTERN.matcher(strip(message)).find();
    }

    static boolean isBloodDoorOpenedMessage(String message) {
        return BLOOD_DOOR_OPEN_PATTERN.matcher(strip(message)).find();
    }

    static String completedNormallyValue(Integer actualScore, String actualRank) {
        return DungeonRunHistoryRecorder.completedNormallyValue(actualScore, actualRank);
    }

    private void readActualResult(String message) {
        Matcher scoreMatch = ACTUAL_SCORE_PATTERN.matcher(message);
        if (scoreMatch.find()) actualScore = parseInt(scoreMatch.group(1), actualScore);
        String resultRank = rankFromTeamScoreResult(message);
        if (resultRank != null) actualRank = resultRank;
        Matcher rankScoreMatch = ACTUAL_RANK_SCORE_PATTERN.matcher(message);
        if (rankScoreMatch.find()) {
            actualScore = parseInt(rankScoreMatch.group(1), actualScore);
            if (actualRank == null) actualRank = rankScoreMatch.group(2).toUpperCase(Locale.ROOT);
        }
        Matcher rankMatch = ACTUAL_RANK_PATTERN.matcher(message);
        if (rankMatch.find() && actualRank == null) actualRank = rankMatch.group(1).toUpperCase(Locale.ROOT);
        Matcher componentMatch = ACTUAL_COMPONENT_PATTERN.matcher(message);
        while (componentMatch.find()) {
            int amount = parseInt(componentMatch.group(2), 0);
            switch (componentMatch.group(1).toLowerCase(Locale.ROOT)) {
                case "skill" -> actualSkill = amount;
                case "exploration", "explor" -> actualExploration = amount;
                case "speed" -> actualSpeed = amount;
                case "bonus" -> actualBonus = amount;
            }
        }
    }

    private void finishHistoryRun(String endReason) {
        if (!history.isRecording()) return;
        history.finish(endReason, currentEstimate(), historyMetrics());
    }

    private DungeonRunHistoryRecorder.RunMetrics historyMetrics() {
        return new DungeonRunHistoryRecorder.RunMetrics(
                serverId, floor, elapsedSeconds, partyDeaths, failedPuzzles, completedRooms,
                openedRooms, totalRooms, clearedPercent, secretsFound, secretsPercent, crypts,
                mimicKilled, paulBonus, actualScore, actualRank, actualSkill,
                actualExploration, actualSpeed, actualBonus);
    }

    private DungeonScoreCalculator.Estimate currentEstimate() {
        return DungeonScoreCalculator.estimate(new DungeonScoreCalculator.Inputs(
                floor, partyDeaths, failedPuzzles, spiritBonus, clearedPercent, secretsPercent,
                crypts, paulBonus, elapsedSeconds, bloodDoorOpen));
    }

    private static Integer findTotalRooms(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return null;
        for (int slot = 0; slot < client.player.getInventory().size(); slot++) {
            ItemStack stack = client.player.getInventory().getStack(slot);
            if (!(stack.getItem() instanceof FilledMapItem)) continue;

            MapState map;
            try {
                map = FilledMapItem.getMapState(stack, client.world);
            } catch (RuntimeException ignored) {
                continue;
            }
            if (map == null || map.colors == null) continue;
            int rooms = DungeonRoomMapLocator.countRooms(map.colors);
            if (rooms > 0) return rooms;
        }
        return null;
    }

    private static Integer parseElapsed(String input) {
        Matcher clock = CLOCK_PATTERN.matcher(input);
        if (clock.find()) {
            int first = parseInt(clock.group(1), 0);
            int second = parseInt(clock.group(2), 0);
            int third = parseInt(clock.group(3), 0);
            return clock.group(1) == null ? second * 60 + third
                    : first * 3600 + second * 60 + third;
        }
        Matcher duration = ELAPSED_PATTERN.matcher(input);
        if (!duration.find()) return null;
        String value = duration.group(1);
        if (value == null || value.isBlank()) return null;
        Matcher parts = DURATION_PATTERN.matcher(value);
        if (!parts.matches()) return null;
        int hours = parseInt(parts.group(1), 0);
        int minutes = parseInt(parts.group(2), 0);
        int seconds = parseInt(parts.group(3), 0);
        return hours * 3600 + minutes * 60 + seconds;
    }

    private static void addText(List<String> lines, Text text) {
        if (text != null) {
            String value = strip(text.getString());
            if (!value.isBlank()) lines.add(value);
        }
    }

    private static String strip(String text) {
        return text == null ? "" : text.replaceAll("§.", "").replace('\u00a0', ' ').trim();
    }

    private static int parseInt(String value, Integer fallback) {
        try {
            return Integer.parseInt(value.replace(",", ""));
        } catch (RuntimeException ignored) {
            return fallback == null ? 0 : fallback;
        }
    }

    private static double parseDouble(String value, Double fallback) {
        try {
            return Double.parseDouble(value.replace(",", ""));
        } catch (RuntimeException ignored) {
            return fallback == null ? 0.0 : fallback;
        }
    }

    public void renderHud(MinecraftClient client, DrawContext context) {
        if (!active || client == null || client.textRenderer == null) return;
        if (ShadowMantleSettings.dungeonScoreHudUnderMap) {
            HudLayoutEditorState.forgetElement("dungeon_score");
            return;
        }

        DungeonScoreCalculator.Estimate estimate = currentEstimate();
        int score = actualScore == null ? estimate.minimum() : actualScore;
        String rank = displayRankForScore(score);
        int accent = rankColor(rank);

        int width = 98;
        int height = 50;
        int left = 168;
        int top = 12;
        HudLayoutTransform.push(context, "dungeon_score",
                left + width / 2.0f, top + height / 2.0f, width, height);
        try {
            int transparency = Math.max(0,
                    Math.min(100, ShadowMantleSettings.dungeonScoreHudTransparency));
            int backgroundAlpha = Math.round((100 - transparency) * 255.0f / 100.0f);
            context.fill(left, top, left + width, top + height,
                    (backgroundAlpha << 24) | 0x00101218);
            context.fill(left, top, left + width, top + 2, accent);

            // Center the large rank watermark and the foreground score on
            // the exact same point so the score sits directly over the rank.
            float centerX = left + width / 2.0f;
            float centerY = top + height / 2.0f;
            float fontHeight = client.textRenderer.fontHeight;
            var matrices = context.getMatrices();

            float rankScale = 3.0f;
            int rankWidth = client.textRenderer.getWidth(rank);
            matrices.pushMatrix();
            matrices.translate(
                    centerX - rankWidth * rankScale / 2.0f,
                    centerY - fontHeight * rankScale / 2.0f);
            matrices.scale(rankScale, rankScale);
            context.drawTextWithShadow(client.textRenderer, Text.literal(rank),
                    0, 0, darken(accent));
            matrices.popMatrix();

            String scoreText = Integer.toString(score);
            float scoreScale = 1.8f;
            int scoreWidth = client.textRenderer.getWidth(scoreText);
            matrices.pushMatrix();
            matrices.translate(
                    centerX - scoreWidth * scoreScale / 2.0f,
                    centerY - fontHeight * scoreScale / 2.0f);
            matrices.scale(scoreScale, scoreScale);
            context.drawTextWithShadow(client.textRenderer, Text.literal(scoreText),
                    0, 0, accent);
            matrices.popMatrix();

        } finally {
            HudLayoutTransform.pop(context);
        }
    }

    public void reset() {
        finishHistoryRun("client_shutdown");
        history.reset();
        displayedScore = null;
        displayedRank = null;
        active = false;
        floor = null;
        partyDeaths = null;
        spiritBonus = null;
        bloodDoorOpen = null;
        failedPuzzles = 0;
        secretsFound = null;
        clearedPercent = null;
        secretsPercent = null;
        crypts = null;
        mimicKilled = null;
        paulBonus = null;
        elapsedSeconds = null;
        completedRooms = null;
        openedRooms = null;
        totalRooms = null;
        serverId = null;
        currentRoom = null;
        lastTabRefresh = 0L;
        roomLabel = "Unknown";
    }
}

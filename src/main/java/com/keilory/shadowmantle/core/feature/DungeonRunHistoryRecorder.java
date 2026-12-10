package com.keilory.shadowmantle.core.feature;

import net.minecraft.util.math.BlockPos;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/** Owns the lifecycle and CSV capture of one dungeon run. */
final class DungeonRunHistoryRecorder {
    private static final Pattern HISTORY_CHAT_PATTERN = Pattern.compile(
            "(?i)\\b(secret|crypt|death|skill|exploration|speed|bonus|score|rank|puzzle|mimic|paul|room|completed|opened|cleared|watcher|boss|blood key|wither key)\\b");

    private String runId;
    private String startedAt;
    private long startedMillis;
    private long lastSnapshotMillis;
    private String rawMetrics = "";
    private int roomIndex;
    private String currentRoomKey;
    private String currentDimension;
    private String currentFloor;
    private Integer currentRoomX;
    private Integer currentRoomZ;
    private String initialRoomType;
    private String finalRoomType;
    private String initialRoomLabel;
    private String finalRoomLabel;
    private double finalRoomConfidence;
    private long roomStartedMillis;
    private String roomEnteredAt;
    private int roomObservations;

    boolean isRecording() {
        return runId != null;
    }

    void begin() {
        reset();
        runId = UUID.randomUUID().toString();
        startedAt = Instant.now().toString();
        startedMillis = System.currentTimeMillis();
    }

    void reset() {
        runId = null;
        startedAt = null;
        startedMillis = 0L;
        lastSnapshotMillis = 0L;
        rawMetrics = "";
        roomIndex = 0;
        currentRoomKey = null;
        currentDimension = null;
        currentFloor = null;
        currentRoomX = null;
        currentRoomZ = null;
        initialRoomType = null;
        finalRoomType = null;
        initialRoomLabel = null;
        finalRoomLabel = null;
        finalRoomConfidence = 0.0;
        roomStartedMillis = 0L;
        roomEnteredAt = null;
        roomObservations = 0;
    }

    void setRawMetrics(String value) {
        rawMetrics = value == null ? "" : value;
    }

    void updateRoom(DungeonRoomContext context) {
        if (!isRecording() || context == null || !context.isInRoom()) return;
        String key = context.roomKey();
        if (key.isBlank()) return;
        long now = System.currentTimeMillis();
        if (!key.equals(currentRoomKey)) {
            closeRoom(now);
            currentRoomKey = key;
            currentDimension = context.dimension();
            currentFloor = context.floor();
            BlockPos corner = context.physicalCorner();
            currentRoomX = corner == null ? null : corner.getX();
            currentRoomZ = corner == null ? null : corner.getZ();
            initialRoomType = context.type().name();
            finalRoomType = context.type().name();
            initialRoomLabel = context.label();
            finalRoomLabel = context.label();
            finalRoomConfidence = context.confidence();
            roomStartedMillis = now;
            roomEnteredAt = Instant.now().toString();
            roomObservations = 1;
        } else {
            // Floor metadata may be detected after room entry without changing room identity.
            if (!"UNKNOWN".equals(context.floor())) currentFloor = context.floor();
            finalRoomType = context.type().name();
            finalRoomLabel = context.label();
            finalRoomConfidence = context.confidence();
            roomObservations++;
        }
    }

    private void closeRoom(long now) {
        if (!isRecording() || currentRoomKey == null) return;
        DungeonStatsHistory.appendRoom(
                runId, Integer.toString(++roomIndex), currentRoomKey,
                currentDimension, currentFloor, value(currentRoomX),
                value(currentRoomZ), roomEnteredAt, Instant.now().toString(),
                Long.toString(Math.max(0L, now - roomStartedMillis) / 1000L),
                initialRoomType, finalRoomType, initialRoomLabel, finalRoomLabel,
                Double.toString(finalRoomConfidence), Integer.toString(roomObservations));
        currentRoomKey = null;
    }

    boolean isSnapshotDue() {
        return isRecording() && System.currentTimeMillis() - lastSnapshotMillis >= 2_000L;
    }

    void recordSnapshot(DungeonRoomContext context, DungeonScoreCalculator.Estimate estimate,
                        RunMetrics metrics, String fallbackRoomLabel) {
        if (!isRecording()) return;
        long now = System.currentTimeMillis();
        if (now - lastSnapshotMillis < 2_000L) return;
        lastSnapshotMillis = now;
        BlockPos roomPos = context == null ? null : context.physicalCorner();
        DungeonStatsHistory.appendSnapshot(
                runId, Instant.now().toString(), value(metrics.elapsedSeconds()), value(metrics.floor()),
                value(metrics.partyDeaths()), value(metrics.failedPuzzles()), value(metrics.completedRooms()),
                value(metrics.openedRooms()), value(metrics.totalRooms()), value(metrics.clearedPercent()),
                value(metrics.secretsFound()), value(metrics.secretsPercent()), value(metrics.crypts()),
                value(metrics.mimicKilled()), value(metrics.paulBonus()),
                context == null ? "" : context.roomKey(),
                context == null ? "" : context.dimension(),
                roomPos == null ? "" : Integer.toString(roomPos.getX()),
                roomPos == null ? "" : Integer.toString(roomPos.getZ()),
                context == null ? "" : context.type().name(),
                context == null ? fallbackRoomLabel : context.label(),
                context == null ? "" : Double.toString(context.confidence()),
                Integer.toString(estimate.minimum()), Integer.toString(estimate.maximum()),
                estimate.minimumRank(), estimate.maximumRank(),
                Integer.toString(estimate.skillMinimum()), Integer.toString(estimate.skillMaximum()),
                Integer.toString(estimate.roomsMinimum()), Integer.toString(estimate.roomsMaximum()),
                Integer.toString(estimate.secretsMinimum()), Integer.toString(estimate.secretsMaximum()),
                Integer.toString(estimate.speedMinimum()), Integer.toString(estimate.speedMaximum()),
                Integer.toString(estimate.bonusMinimum()), Integer.toString(estimate.bonusMaximum()),
                rawMetrics);
    }

    void recordChat(String message, boolean overlay) {
        if (!isRecording() || !isRelevantChat(message)) return;
        String category = "other";
        String lower = message.toLowerCase(Locale.ROOT);
        if (lower.contains("score") || lower.contains("rank") || lower.contains("exploration")
                || lower.contains("skill") || lower.contains("bonus")) category = "result";
        else if (lower.contains("secret") || lower.contains("crypt")) category = "secret";
        else if (lower.contains("puzzle")) category = "puzzle";
        else if (lower.contains("room") || lower.contains("boss") || lower.contains("watcher")) category = "room";
        else if (lower.contains("death")) category = "death";
        DungeonStatsHistory.appendChat(runId, Instant.now().toString(),
                Boolean.toString(overlay), category, message);
    }

    static boolean isRelevantChat(String message) {
        return message != null && HISTORY_CHAT_PATTERN.matcher(message).find();
    }

    static String collectHistoryEvidence(String joined) {
        if (joined == null || joined.isBlank()) return "";
        StringBuilder evidence = new StringBuilder();
        for (String line : joined.split("\\n")) {
            String normalized = line.replaceAll("§.", "").replace((char) 0x00A0, ' ').trim();
            if (normalized.matches("(?i)^(Area|Server|Dungeon|Deaths|Failed Puzzles|Puzzles Failed|Secrets Found|Crypts|Completed Rooms|Opened Rooms|Time|Time Elapsed|Dungeon Cleared|Mimic|Paul Bonus|Skill|Explor(?:ation)?|Speed|Bonus|Rank|Score|Milestone|Discoveries|Damage Dealt|Revive Stones).*")) {
                if (evidence.length() > 0) evidence.append(" | ");
                evidence.append(normalized);
            }
        }
        return evidence.toString();
    }

    static String completedNormallyValue(Integer actualScore, String actualRank) {
        // A 100% room-clear percentage is not proof that the boss was defeated.
        // Leave completion unknown unless the server result screen was observed.
        return actualScore != null || (actualRank != null && !actualRank.isBlank())
                ? "true" : "";
    }

    void finish(String endReason, DungeonScoreCalculator.Estimate estimate, RunMetrics metrics) {
        if (!isRecording()) return;
        long now = System.currentTimeMillis();
        closeRoom(now);
        String completedNormally = completedNormallyValue(
                metrics.actualScore(), metrics.actualRank());
        DungeonStatsHistory.appendRun(
                runId, startedAt, Instant.now().toString(), value(metrics.serverId()),
                value(metrics.floor()), completedNormally, endReason,
                Long.toString(Math.max(0L, now - startedMillis) / 1000L),
                value(metrics.partyDeaths()), value(metrics.failedPuzzles()),
                value(metrics.completedRooms()), value(metrics.openedRooms()), value(metrics.totalRooms()),
                value(metrics.clearedPercent()), value(metrics.secretsFound()), value(metrics.secretsPercent()),
                value(metrics.crypts()), value(metrics.mimicKilled()), value(metrics.paulBonus()),
                Integer.toString(estimate.minimum()), Integer.toString(estimate.maximum()),
                estimate.minimumRank(), estimate.maximumRank(),
                Integer.toString(estimate.skillMinimum()), Integer.toString(estimate.skillMaximum()),
                Integer.toString(estimate.roomsMinimum()), Integer.toString(estimate.roomsMaximum()),
                Integer.toString(estimate.secretsMinimum()), Integer.toString(estimate.secretsMaximum()),
                Integer.toString(estimate.speedMinimum()), Integer.toString(estimate.speedMaximum()),
                Integer.toString(estimate.bonusMinimum()), Integer.toString(estimate.bonusMaximum()),
                value(metrics.actualScore()), value(metrics.actualRank()), value(metrics.actualSkill()),
                value(metrics.actualExploration()), value(metrics.actualSpeed()), value(metrics.actualBonus()),
                rawMetrics);
        reset();
    }

    private static String value(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    record RunMetrics(
            String serverId, String floor, Integer elapsedSeconds, Integer partyDeaths,
            Integer failedPuzzles, Integer completedRooms, Integer openedRooms, Integer totalRooms,
            Double clearedPercent, Integer secretsFound, Double secretsPercent, Integer crypts,
            Boolean mimicKilled, Boolean paulBonus, Integer actualScore, String actualRank,
            Integer actualSkill, Integer actualExploration, Integer actualSpeed, Integer actualBonus) {
    }
}

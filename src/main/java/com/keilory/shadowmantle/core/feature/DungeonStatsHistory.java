package com.keilory.shadowmantle.core.feature;

import net.fabricmc.loader.api.FabricLoader;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/** Local, opt-in telemetry export used to calibrate dungeon score and room detection. */
final class DungeonStatsHistory {
    private static Path directory() {
        return FabricLoader.getInstance().getConfigDir()
                .resolve("shadowmantle").resolve("dungeon-stats-history-v1");
    }
    private static final String RUNS_HEADER = String.join(",",
            "run_id", "started_at_utc", "ended_at_utc", "server", "floor",
            "completed_normally", "end_reason", "duration_seconds", "party_deaths",
            "failed_puzzles", "completed_rooms", "opened_rooms", "total_rooms_estimate",
            "dungeon_cleared_percent", "secrets_found", "secrets_percent", "crypts",
            "mimic_killed", "paul_bonus", "score_estimate_min", "score_estimate_max",
            "rank_estimate_min", "rank_estimate_max", "skill_min", "skill_max",
            "rooms_min", "rooms_max", "secret_points_min", "secret_points_max",
            "speed_min", "speed_max", "bonus_min", "bonus_max", "actual_score",
            "actual_rank", "actual_skill", "actual_exploration", "actual_speed",
            "actual_bonus", "raw_tab_metrics");
    private static final String SNAPSHOTS_HEADER = String.join(",",
            "run_id", "timestamp_utc", "elapsed_seconds", "floor", "party_deaths",
            "failed_puzzles", "completed_rooms", "opened_rooms", "total_rooms_estimate",
            "dungeon_cleared_percent", "secrets_found", "secrets_percent", "crypts",
            "mimic_killed", "paul_bonus", "room_key", "dimension", "room_x", "room_z",
            "room_type", "room_label", "room_confidence", "score_estimate_min",
            "score_estimate_max", "rank_estimate_min", "rank_estimate_max", "skill_min",
            "skill_max", "rooms_min", "rooms_max", "secret_points_min",
            "secret_points_max", "speed_min", "speed_max", "bonus_min", "bonus_max",
            "raw_tab_metrics");
    private static final String LEGACY_RUNS_HEADER = RUNS_HEADER
            .replace("party_deaths", "deaths");
    private static final String LEGACY_SNAPSHOT_HEADER = SNAPSHOTS_HEADER
            .replace("party_deaths", "deaths");
    private static final String LEGACY_EXPLORATION_SNAPSHOT_HEADER = LEGACY_SNAPSHOT_HEADER
            .replace("rooms_min", "exploration_min")
            .replace("rooms_max", "exploration_max");
    private static boolean runsHeaderChecked;
    private static boolean snapshotHeaderChecked;
    private static final String ROOMS_HEADER = String.join(",",
            "run_id", "room_index", "room_key", "dimension", "floor", "physical_x",
            "physical_z", "entered_at_utc", "left_at_utc", "duration_seconds",
            "initial_type", "final_type", "initial_label", "final_label",
            "final_confidence", "observations");
    private static final String CHAT_HEADER = String.join(",",
            "run_id", "timestamp_utc", "overlay", "category", "message");

    private DungeonStatsHistory() {
    }

    static synchronized void appendRun(String... fields) {
        append("runs.csv", RUNS_HEADER, fields);
    }

    static String runsHeader() {
        return RUNS_HEADER;
    }

    static boolean isLegacyRunsHeader(String line) {
        return LEGACY_RUNS_HEADER.equals(withoutBom(line));
    }

    static synchronized void appendSnapshot(String... fields) {
        append("snapshots.csv", SNAPSHOTS_HEADER, fields);
    }

    static String snapshotHeader() {
        return SNAPSHOTS_HEADER;
    }

    static boolean isLegacySnapshotHeader(String line) {
        String normalized = withoutBom(line);
        return LEGACY_SNAPSHOT_HEADER.equals(normalized)
                || LEGACY_EXPLORATION_SNAPSHOT_HEADER.equals(normalized);
    }

    private static String withoutBom(String line) {
        String normalized = line == null ? "" : line;
        return normalized.startsWith("\uFEFF") ? normalized.substring(1) : normalized;
    }

    static synchronized void appendRoom(String... fields) {
        append("rooms.csv", ROOMS_HEADER, fields);
    }

    static synchronized void appendChat(String... fields) {
        append("chat-events.csv", CHAT_HEADER, fields);
    }

    static String outputLocation() {
        return directory().toString();
    }

    private static void append(String fileName, String header, String[] fields) {
        try {
            Path directory = directory();
            Files.createDirectories(directory);
            Path file = directory.resolve(fileName);
            if ("runs.csv".equals(fileName)) migrateLegacyRunsHeader(file, directory);
            if ("snapshots.csv".equals(fileName)) migrateLegacySnapshotHeader(file, directory);
            boolean needsHeader = !Files.exists(file) || Files.size(file) == 0L;
            StringBuilder output = new StringBuilder();
            if (needsHeader) output.append('\uFEFF').append(header).append("\r\n");
            for (int i = 0; i < fields.length; i++) {
                if (i > 0) output.append(',');
                output.append(csv(fields[i]));
            }
            output.append("\r\n");
            Files.writeString(file, output, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
        } catch (IOException error) {
            System.err.println("[ShadowMantle] Failed to write dungeon stats history: "
                    + error.getMessage());
        }
    }

    private static void migrateLegacyRunsHeader(Path file, Path directory) throws IOException {
        if (runsHeaderChecked) return;
        migrateLegacyHeader(file, directory, RUNS_HEADER, DungeonStatsHistory::isLegacyRunsHeader);
        runsHeaderChecked = true;
    }

    private static void migrateLegacySnapshotHeader(Path file, Path directory) throws IOException {
        if (snapshotHeaderChecked) return;
        migrateLegacyHeader(file, directory, SNAPSHOTS_HEADER,
                DungeonStatsHistory::isLegacySnapshotHeader);
        snapshotHeaderChecked = true;
    }

    private static void migrateLegacyHeader(Path file, Path directory, String currentHeader,
                                             java.util.function.Predicate<String> isLegacy)
            throws IOException {
        if (!Files.exists(file) || Files.size(file) == 0L) return;

        Path temporary;
        try (BufferedReader input = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String firstLine = input.readLine();
            if (!isLegacy.test(firstLine)) return;

            temporary = Files.createTempFile(directory, "history-header-", ".tmp");
            try (BufferedWriter output = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8,
                    StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
                output.write("\uFEFF");
                output.write(currentHeader);
                output.write("\r\n");
                char[] buffer = new char[8192];
                int length;
                while ((length = input.read(buffer)) >= 0) {
                    if (length > 0) output.write(buffer, 0, length);
                }
            }
        }

        try {
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static String csv(String value) {
        if (value == null) return "";
        String normalized = value.replace(String.valueOf((char) 0), "");
        if (normalized.indexOf(',') < 0 && normalized.indexOf('"') < 0
                && normalized.indexOf('\n') < 0 && normalized.indexOf('\r') < 0) {
            return normalized;
        }
        return '"' + normalized.replace("\"", "\"\"") + '"';
    }
}

package com.keilory.shadowmantle.core.feature;

/**
 * Independent implementation of the Fakepixel dungeon score rules used by NEF.
 * Unknown live counters follow NEF's defaults: zero, with 100 Speed when time is absent.
 */
public final class DungeonScoreCalculator {
    private DungeonScoreCalculator() {
    }

    public record Inputs(
            String floor,
            Integer partyDeaths,
            Integer failedPuzzles,
            Boolean spiritPetReducedPenalty,
            Double clearedPercent,
            Double secretsPercent,
            Integer crypts,
            Boolean paulBonus,
            Integer elapsedSeconds,
            Boolean bloodDoorOpen
    ) {
    }

    public record Estimate(
            int minimum,
            int maximum,
            int skillMinimum,
            int skillMaximum,
            int roomsMinimum,
            int roomsMaximum,
            int secretsMinimum,
            int secretsMaximum,
            int speedMinimum,
            int speedMaximum,
            int bonusMinimum,
            int bonusMaximum,
            String minimumRank,
            String maximumRank
    ) {
        public int explorationMinimum() {
            return roomsMinimum + secretsMinimum;
        }

        public int explorationMaximum() {
            return roomsMaximum + secretsMaximum;
        }

        public boolean isExact() {
            return minimum == maximum;
        }

        public String rankRange() {
            return minimumRank.equals(maximumRank)
                    ? minimumRank : minimumRank + "–" + maximumRank;
        }
    }

    public static Estimate estimate(Inputs input) {
        Inputs values = input == null
                ? new Inputs(null, null, null, null, null, null, null, null, null, null)
                : input;

        int deaths = nonNegative(values.partyDeaths());
        int failedPuzzles = nonNegative(values.failedPuzzles());
        int spiritReduction = Boolean.TRUE.equals(values.spiritPetReducedPenalty()) ? 1 : 0;
        int skill = clamp(100 - (deaths - spiritReduction) * 2 - failedPuzzles * 14, 0, 100);

        // NEF starts its clear counter at -1 until the scoreboard provides a value.
        float cleared = values.clearedPercent() == null
                ? -1.0f : values.clearedPercent().floatValue();
        if (Boolean.TRUE.equals(values.bloodDoorOpen())) {
            cleared = Math.min(cleared + 9.0f, 100.0f);
        }
        int rooms = clamp((int) Math.floor(60.0f * cleared / 100.0f), 0, 60);

        int secretRequirement = secretRequirement(values.floor());
        float secretsPercent = values.secretsPercent() == null
                ? 0.0f : values.secretsPercent().floatValue();
        int secrets = clamp(
                (int) Math.floor(40.0f * secretsPercent / secretRequirement), 0, 40);

        int speed = values.elapsedSeconds() == null
                ? 100 : speedScore(values.floor(), values.elapsedSeconds());

        int crypts = Math.min(5, nonNegative(values.crypts()));
        int bonus = (Boolean.TRUE.equals(values.paulBonus()) ? 10 : 0) + crypts;

        int total = skill + rooms + secrets + speed + bonus;
        return new Estimate(
                total, total,
                skill, skill,
                rooms, rooms,
                secrets, secrets,
                speed, speed,
                bonus, bonus,
                rankFor(total), rankFor(total));
    }

    /** Uses NEF's per-floor time adjustment and its stepped Speed formula. */
    public static int speedScore(String floor, int elapsedSeconds) {
        if (elapsedSeconds < 0) return 100;
        int adjustedSeconds = elapsedSeconds + timeAdjustment(floor);

        if (adjustedSeconds < 480) return 100;
        if (adjustedSeconds < 600) {
            return 140 - (int) Math.ceil(adjustedSeconds * (1.0f / 12.0f));
        }
        if (adjustedSeconds < 840) {
            return 115 - (int) Math.ceil(adjustedSeconds * (1.0f / 24.0f));
        }
        if (adjustedSeconds < 1140) {
            return 108 - (int) Math.ceil(adjustedSeconds * (1.0f / 30.0f));
        }
        if (adjustedSeconds < 3940) {
            int elapsedStep = (int) Math.ceil(adjustedSeconds * (1.0f / 40.0f));
            return (int) Math.ceil(98.5f - elapsedStep);
        }
        return 0;
    }

    /**
     * Percentage of secrets required to reach S+, assuming the full 60 room-clear points.
     * This follows NEF's target calculation rather than estimating a range.
     */
    public static SecretTarget requiredSecretsForSPlus(Inputs input) {
        Estimate estimate = estimate(input);
        int requiredSecretPoints = 300 - 60
                - estimate.skillMinimum()
                - estimate.speedMinimum()
                - estimate.bonusMinimum();

        if (requiredSecretPoints > 40) {
            return new SecretTarget(0, 0, false);
        }

        int target = (int) Math.ceil(
                requiredSecretPoints * (float) secretRequirement(input == null ? null : input.floor()) / 40.0f);
        return new SecretTarget(target, target, true);
    }

    public record SecretTarget(int minimumPercent, int maximumPercent, boolean reachable) {
        public boolean guaranteed() {
            return reachable;
        }

        public String display() {
            return reachable ? minimumPercent + "%" : "unreachable";
        }
    }

    public static String rankFor(int score) {
        if (score >= 300) return "S+";
        if (score >= 270) return "S";
        if (score >= 230) return "A";
        if (score >= 160) return "B";
        if (score >= 100) return "C";
        return "D";
    }

    private static int secretRequirement(String floor) {
        return switch (normalizeFloor(floor)) {
            case "E", "E0", "F0" -> 20;
            case "F1", "M1" -> 30;
            case "F2", "M2" -> 40;
            case "F3", "M3" -> 50;
            case "F4", "M4" -> 60;
            case "F5", "M5" -> 70;
            case "F6", "M6" -> 85;
            case "F7", "M7" -> 100;
            default -> -1;
        };
    }

    private static int timeAdjustment(String floor) {
        return switch (normalizeFloor(floor)) {
            case "E", "E0", "F0", "F1", "F2", "F3", "F5" -> -120;
            case "F4", "F6" -> -240;
            case "F7" -> -360;
            case "M1", "M2", "M3", "M4", "M5" -> 0;
            case "M6" -> -120;
            case "M7" -> -360;
            default -> -1;
        };
    }

    private static String normalizeFloor(String floor) {
        if (floor == null) return "";
        String value = floor.trim().toUpperCase(java.util.Locale.ROOT);
        return value.equals("ENTRANCE") ? "E" : value;
    }

    private static int nonNegative(Integer value) {
        return Math.max(0, value == null ? 0 : value);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}

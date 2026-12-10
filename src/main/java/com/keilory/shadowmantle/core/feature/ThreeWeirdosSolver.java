package com.keilory.shadowmantle.core.feature;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Logic solver for the six currently used Hypixel Three Weirdos dialogue sets.
 *
 * A speaker is either a truth-teller or a liar. For statements containing
 * multiple claims, every individual claim must agree with that speaker's
 * truth/lie status. Exactly one of the three chests contains the reward.
 */
public final class ThreeWeirdosSolver {
    private ThreeWeirdosSolver() {
    }

    /**
     * @param dialogue NPC display name -> that NPC's complete statement.
     *                 Iteration order is used only to keep the result stable.
     * @return the name of the NPC whose chest contains the reward, if unique.
     */
    public static Optional<String> solve(Map<String, String> dialogue) {
        if (dialogue == null || dialogue.size() != 3) {
            return Optional.empty();
        }

        List<String> names = new ArrayList<>(dialogue.keySet());
        List<List<Claim>> statements = new ArrayList<>(3);
        for (int i = 0; i < 3; i++) {
            List<Claim> claims = parseClaims(dialogue.get(names.get(i)), names);
            if (claims == null || claims.isEmpty()) {
                return Optional.empty();
            }
            statements.add(claims);
        }

        Set<Integer> possibleChests = new LinkedHashSet<>();
        for (int rewardChest = 0; rewardChest < 3; rewardChest++) {
            for (int truthMask = 0; truthMask < 8; truthMask++) {
                boolean[] truth = new boolean[3];
                for (int i = 0; i < 3; i++) {
                    truth[i] = (truthMask & (1 << i)) != 0;
                }

                if (isConsistent(statements, truth, rewardChest)) {
                    possibleChests.add(rewardChest);
                }
            }
        }

        if (possibleChests.size() != 1) {
            return Optional.empty();
        }
        return Optional.of(names.get(possibleChests.iterator().next()));
    }

    /** Used by the chat listener to reject unrelated chat messages. */
    public static boolean looksLikePuzzleStatement(String statement) {
        if (statement == null) return false;
        String line = normalize(statement);
        return line.contains("reward")
                || line.contains("telling the truth")
                || line.contains("telling truth")
                || line.contains("lying");
    }

    private static boolean isConsistent(List<List<Claim>> statements,
                                        boolean[] truth, int rewardChest) {
        for (int speaker = 0; speaker < 3; speaker++) {
            for (Claim claim : statements.get(speaker)) {
                if (evaluate(claim, speaker, truth, rewardChest) != truth[speaker]) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean evaluate(Claim claim, int speaker,
                                    boolean[] truth, int rewardChest) {
        int otherTruth = 0;
        int otherLies = 0;
        for (int i = 0; i < 3; i++) {
            if (i == speaker) continue;
            if (truth[i]) otherTruth++;
            else otherLies++;
        }

        return switch (claim.type()) {
            case REWARD_NOT_IN_SPEAKER -> rewardChest != speaker;
            case REWARD_IN_SPEAKER -> rewardChest == speaker;
            case REWARD_NOT_IN_ANY_CHEST -> false;
            case ALL_TELL_TRUTH -> truth[0] && truth[1] && truth[2];
            case EXACTLY_ONE_TELL_TRUTH ->
                    (truth[0] ? 1 : 0) + (truth[1] ? 1 : 0) + (truth[2] ? 1 : 0) == 1;
            case AT_LEAST_ONE_OTHER_LYING -> otherLies >= 1;
            case AT_LEAST_ONE_OTHER_TELLING_TRUTH -> otherTruth >= 1;
            case EXACTLY_ONE_OTHER_LYING -> otherLies == 1;
            case BOTH_OTHERS_TELL_TRUTH -> otherTruth == 2;
            case BOTH_OTHERS_LYING -> otherLies == 2;
            case NAMED_PERSON_TELLING_TRUTH ->
                    claim.targetIndex() >= 0 && truth[claim.targetIndex()];
            case REWARD_NOT_IN_NAMED_CHEST ->
                    claim.targetIndex() >= 0 && rewardChest != claim.targetIndex();
            case REWARD_IN_NAMED_CHEST ->
                    claim.targetIndex() >= 0 && rewardChest == claim.targetIndex();
            case SPEAKER_TELLING_TRUTH -> truth[speaker];
        };
    }

    private static List<Claim> parseClaims(String raw, List<String> names) {
        if (raw == null || raw.isBlank()) return null;

        String line = normalize(raw);
        List<Claim> claims = new ArrayList<>();

        if (containsAny(line,
                "one of us is telling the truth",
                "one of us are telling the truth")) {
            claims.add(Claim.of(ClaimType.EXACTLY_ONE_TELL_TRUTH));
        }
        if (line.contains("we are all telling the truth")) {
            claims.add(Claim.of(ClaimType.ALL_TELL_TRUTH));
        }
        if (line.contains("at least one of them is lying")) {
            claims.add(Claim.of(ClaimType.AT_LEAST_ONE_OTHER_LYING));
        }
        if (line.contains("at least one of the others is telling the truth")) {
            claims.add(Claim.of(ClaimType.AT_LEAST_ONE_OTHER_TELLING_TRUTH));
        }
        if (line.contains("one of the others is lying")) {
            claims.add(Claim.of(ClaimType.EXACTLY_ONE_OTHER_LYING));
        }
        if (containsAny(line,
                "they are both telling the truth",
                "both of them are telling the truth",
                "they both are telling the truth",
                "they both telling the truth")) {
            claims.add(Claim.of(ClaimType.BOTH_OTHERS_TELL_TRUTH));
        }
        if (containsAny(line,
                "they are both lying",
                "both of them are lying",
                "they both are lying",
                "they both lying")) {
            claims.add(Claim.of(ClaimType.BOTH_OTHERS_LYING));
        }

        if (containsAny(line,
                "the reward isn't in any of our chests",
                "the reward is not in any of our chests")) {
            claims.add(Claim.of(ClaimType.REWARD_NOT_IN_ANY_CHEST));
        } else {
            if (containsAny(line,
                    "the reward is not in my chest",
                    "the reward isn't in my chest",
                    "my chest doesn't have the reward",
                    "my chest does not have the reward")) {
                claims.add(Claim.of(ClaimType.REWARD_NOT_IN_SPEAKER));
            }
            if (containsAny(line,
                    "the reward is in my chest",
                    "my chest has the reward",
                    "my chest has reward")) {
                claims.add(Claim.of(ClaimType.REWARD_IN_SPEAKER));
            }
        }

        if (containsAny(line,
                "i'm telling the truth",
                "i am telling the truth",
                "im telling the truth")) {
            claims.add(Claim.of(ClaimType.SPEAKER_TELLING_TRUTH));
        }

        for (int i = 0; i < names.size(); i++) {
            String name = normalize(names.get(i));
            if (name.isBlank()) continue;

            if (containsAny(line,
                    name + " is telling the truth",
                    name + " is telling truth")) {
                claims.add(Claim.target(ClaimType.NAMED_PERSON_TELLING_TRUTH, i));
            }

            if (containsAny(line,
                    "the reward is not in " + name + "'s chest",
                    "the reward isn't in " + name + "'s chest",
                    "the reward is not in " + name + " chest",
                    "the reward isn't in " + name + " chest")) {
                claims.add(Claim.target(ClaimType.REWARD_NOT_IN_NAMED_CHEST, i));
            }

            if (containsAny(line,
                    "the reward is in " + name + "'s chest",
                    "the reward is in " + name + " chest",
                    name + " has the reward in their chest",
                    name + " has the reward in his chest",
                    name + " has reward in their chest")) {
                claims.add(Claim.target(ClaimType.REWARD_IN_NAMED_CHEST, i));
            }
        }

        // In this line, "his chest" refers to the person explicitly named
        // immediately before "is telling the truth".
        if (containsAny(line,
                "the reward is in his chest",
                "the reward is in their chest")) {
            int namedTruthTarget = findNamedTruthTarget(line, names);
            if (namedTruthTarget >= 0) {
                claims.add(Claim.target(ClaimType.REWARD_IN_NAMED_CHEST,
                        namedTruthTarget));
            }
        }

        return claims.isEmpty() ? null : claims;
    }

    private static int findNamedTruthTarget(String line, List<String> names) {
        for (int i = 0; i < names.size(); i++) {
            String name = normalize(names.get(i));
            if (line.contains(name + " is telling the truth")
                    || line.contains(name + " is telling truth")) {
                return i;
            }
        }
        return -1;
    }

    private static boolean containsAny(String value, String... fragments) {
        for (String fragment : fragments) {
            if (value.contains(fragment)) return true;
        }
        return false;
    }

    private static String normalize(String value) {
        return value == null ? "" : value
                .replaceAll("(?i)§[0-9A-FK-OR]", "")
                .replace('’', '\'')
                .toLowerCase(Locale.ROOT)
                .replaceAll("[!.,]", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private enum ClaimType {
        REWARD_NOT_IN_SPEAKER,
        REWARD_IN_SPEAKER,
        REWARD_NOT_IN_ANY_CHEST,
        ALL_TELL_TRUTH,
        EXACTLY_ONE_TELL_TRUTH,
        AT_LEAST_ONE_OTHER_LYING,
        AT_LEAST_ONE_OTHER_TELLING_TRUTH,
        EXACTLY_ONE_OTHER_LYING,
        BOTH_OTHERS_TELL_TRUTH,
        BOTH_OTHERS_LYING,
        NAMED_PERSON_TELLING_TRUTH,
        REWARD_NOT_IN_NAMED_CHEST,
        REWARD_IN_NAMED_CHEST,
        SPEAKER_TELLING_TRUTH
    }

    private record Claim(ClaimType type, int targetIndex) {
        private static Claim of(ClaimType type) {
            return new Claim(type, -1);
        }

        private static Claim target(ClaimType type, int targetIndex) {
            return new Claim(type, targetIndex);
        }
    }
}

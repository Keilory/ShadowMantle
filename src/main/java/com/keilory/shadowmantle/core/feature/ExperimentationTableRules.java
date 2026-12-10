package com.keilory.shadowmantle.core.feature;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure rules for interpreting Experimentation Table inventories.
 *
 * This class deliberately works with immutable slot snapshots rather than
 * Minecraft screens, keeping game recognition independent from UI handling.
 */
final class ExperimentationTableRules {
    private static final int CHRONO_FIRST = 10;
    private static final int CHRONO_LAST = 43;
    private static final int BOARD_FIRST = 9;
    private static final int BOARD_LAST = 44;
    private static final int MAX_NUMBER = 35;

    private static final Pattern NUMBER_LABEL = Pattern.compile("^(?:#\\s*)?(\\d{1,2})$");
    private static final List<String> COLORS = List.of(
            "light blue", "light gray", "dark gray", "dark green", "dark aqua",
            "white", "orange", "magenta", "yellow", "lime", "pink", "gray",
            "cyan", "purple", "blue", "brown", "green", "red", "black"
    );

    private ExperimentationTableRules() {
    }

    enum Game {
        NONE, CHRONOMATRON, ULTRASEQUENCER, SUPERPAIRS
    }

    enum Phase {
        UNKNOWN, REVEAL, ANSWER
    }

    record SlotView(int id, String itemPath, String displayName,
                    int count, boolean glinting) {
    }

    static Game gameFromTitle(String rawTitle) {
        String title = stripFormatting(rawTitle).toLowerCase(Locale.ROOT).trim();
        if (title.contains("stats")) return Game.NONE;
        if (title.startsWith("chronomatron")) return Game.CHRONOMATRON;
        if (title.startsWith("ultrasequencer")) return Game.ULTRASEQUENCER;
        if (title.startsWith("superpairs")) return Game.SUPERPAIRS;
        return Game.NONE;
    }

    static Phase phaseFromControl(Game game, String itemPath) {
        if (game != Game.CHRONOMATRON && game != Game.ULTRASEQUENCER) {
            return Phase.UNKNOWN;
        }
        if ("glowstone".equals(itemPath)) return Phase.REVEAL;
        if ("clock".equals(itemPath)) return Phase.ANSWER;
        return Phase.UNKNOWN;
    }

    static boolean isRevealMarker(String itemPath) {
        if (itemPath == null) return false;
        String path = unqualified(itemPath).toLowerCase(Locale.ROOT);
        return path.equals("stained_hardened_clay") || path.endsWith("_terracotta");
    }

    static String chronomatronColor(String itemPath, String displayName) {
        String path = normalize(itemPath);
        String name = normalize(displayName);
        for (String color : COLORS) {
            if (hasColorToken(path, color) || hasColorToken(name, color)) {
                return color.replace(' ', '_');
            }
        }
        return null;
    }

    static Set<String> activeChronomatronColors(List<SlotView> board) {
        Set<String> litColors = new LinkedHashSet<>();
        Set<String> markedColors = new LinkedHashSet<>();

        for (SlotView slot : board) {
            if (slot.id() < CHRONO_FIRST || slot.id() > CHRONO_LAST) continue;
            String color = chronomatronColor(slot.itemPath(), slot.displayName());
            if (color == null) continue;

            if (slot.glinting()) litColors.add(color);
            if (isRevealMarker(slot.itemPath())) markedColors.add(color);
        }

        return litColors.isEmpty() ? markedColors : litColors;
    }

    static Map<Integer, String> chronomatronSlotColors(List<SlotView> board) {
        Map<Integer, String> colorsBySlot = new LinkedHashMap<>();
        for (SlotView slot : board) {
            if (slot.id() < CHRONO_FIRST || slot.id() > CHRONO_LAST) continue;
            String color = chronomatronColor(slot.itemPath(), slot.displayName());
            if (color != null) colorsBySlot.put(slot.id(), color);
        }
        return Map.copyOf(colorsBySlot);
    }

    static Map<Integer, String> chronomatronLabels(
            List<String> rememberedColors, Map<Integer, String> currentColors) {
        if (rememberedColors == null || rememberedColors.isEmpty()
                || currentColors == null || currentColors.isEmpty()) {
            return Map.of();
        }

        Map<Integer, String> result = new LinkedHashMap<>();
        for (Map.Entry<Integer, String> tile : currentColors.entrySet()) {
            if (tile.getValue() == null) continue;

            List<String> positions = new ArrayList<>();
            for (int i = 0; i < rememberedColors.size(); i++) {
                if (tile.getValue().equals(rememberedColors.get(i))) {
                    positions.add(Integer.toString(i + 1));
                }
            }
            if (!positions.isEmpty()) {
                result.put(tile.getKey(), String.join(",", positions));
            }
        }
        return Map.copyOf(result);
    }

    static List<Integer> chronomatronClickOrder(
            List<String> rememberedColors, Map<Integer, String> currentColors) {
        if (rememberedColors == null || rememberedColors.isEmpty()
                || currentColors == null || currentColors.isEmpty()) {
            return List.of();
        }

        Map<String, Integer> representativeTile = new HashMap<>();
        currentColors.entrySet().stream()
                .filter(entry -> entry.getValue() != null)
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> representativeTile.putIfAbsent(entry.getValue(), entry.getKey()));

        List<Integer> order = new ArrayList<>(rememberedColors.size());
        for (String color : rememberedColors) {
            Integer tile = representativeTile.get(color);
            if (tile == null) return List.of();
            order.add(tile);
        }
        return List.copyOf(order);
    }

    static Map<Integer, Integer> readUltrasequencer(List<SlotView> board) {
        Map<Integer, Integer> labels = new HashMap<>();
        Map<Integer, Integer> quantities = new HashMap<>();
        boolean repeatedLabel = false;
        boolean repeatedQuantity = false;

        for (SlotView slot : board) {
            if (slot.id() < BOARD_FIRST || slot.id() > BOARD_LAST) continue;

            Integer label = numberFromName(slot.displayName());
            if (label != null && labels.putIfAbsent(label, slot.id()) != null) {
                repeatedLabel = true;
            }

            Integer quantity = numberFromCount(slot.itemPath(), slot.count());
            if (quantity != null && quantities.putIfAbsent(quantity, slot.id()) != null) {
                repeatedQuantity = true;
            }
        }

        if (!repeatedLabel && isCompleteUltrasequence(labels)) {
            return Map.copyOf(labels);
        }
        if (!repeatedQuantity && isCompleteUltrasequence(quantities)) {
            return Map.copyOf(quantities);
        }
        return Map.of();
    }

    static Integer sequenceNumber(String itemPath, String displayName, int stackCount) {
        Integer label = numberFromName(displayName);
        if (label != null) return label;
        return numberFromCount(itemPath, stackCount);
    }

    private static Integer numberFromName(String displayName) {
        if (displayName == null) return null;
        Matcher matcher = NUMBER_LABEL.matcher(stripFormatting(displayName).trim());
        return matcher.matches() ? boundedNumber(matcher.group(1)) : null;
    }

    private static Integer numberFromCount(String itemPath, int count) {
        String path = unqualified(itemPath).toLowerCase(Locale.ROOT);
        boolean numberedItem = path.endsWith("_dye")
                || path.equals("lapis_lazuli")
                || path.equals("bone_meal");
        return numberedItem ? boundedNumber(Integer.toString(count)) : null;
    }

    private static Integer boundedNumber(String raw) {
        try {
            int value = Integer.parseInt(raw);
            return value >= 1 && value <= MAX_NUMBER ? value : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    static boolean isCompleteUltrasequence(Map<Integer, Integer> numberToSlot) {
        if (numberToSlot == null || numberToSlot.isEmpty()
                || numberToSlot.size() > MAX_NUMBER) {
            return false;
        }

        Set<Integer> usedSlots = new HashSet<>();
        int expectedSize = numberToSlot.size();
        for (int number = 1; number <= expectedSize; number++) {
            Integer slot = numberToSlot.get(number);
            if (slot == null || slot < BOARD_FIRST || slot > BOARD_LAST
                    || !usedSlots.add(slot)) {
                return false;
            }
        }
        return true;
    }

    static Map<Integer, String> ultrasequencerLabels(Map<Integer, Integer> numberToSlot) {
        if (!isCompleteUltrasequence(numberToSlot)) return Map.of();

        Map<Integer, String> labels = new LinkedHashMap<>();
        for (int value = 1; value <= numberToSlot.size(); value++) {
            labels.put(numberToSlot.get(value), Integer.toString(value));
        }
        return Map.copyOf(labels);
    }

    static List<Integer> ultrasequencerClickOrder(Map<Integer, Integer> numberToSlot) {
        if (!isCompleteUltrasequence(numberToSlot)) return List.of();

        List<Integer> order = new ArrayList<>(numberToSlot.size());
        for (int value = 1; value <= numberToSlot.size(); value++) {
            order.add(numberToSlot.get(value));
        }
        return List.copyOf(order);
    }

    static String superpairsFingerprint(String itemPath, String displayName) {
        if (itemPath == null || displayName == null) return null;

        String path = unqualified(itemPath).toLowerCase(Locale.ROOT);
        String name = stripFormatting(displayName).trim().replaceAll("\\s+", " ");
        if (path.isBlank() || name.isBlank()
                || path.contains("stained_glass")
                || path.equals("clock")
                || path.equals("glowstone")
                || path.equals("glowstone_dust")
                || path.equals("black_dye")
                || path.equals("barrier")
                || path.equals("air")) {
            return null;
        }
        return path + "|" + name.toLowerCase(Locale.ROOT);
    }

    static Map<Integer, String> superpairsLabels(Map<Integer, String> cardAtSlot) {
        if (cardAtSlot == null || cardAtSlot.isEmpty()) return Map.of();

        Map<String, String> labelByCard = new LinkedHashMap<>();
        Map<Integer, String> result = new LinkedHashMap<>();
        cardAtSlot.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.naturalOrder()))
                .forEach(entry -> {
                    String key = entry.getValue();
                    if (key == null || key.isBlank()) return;
                    String label = labelByCard.computeIfAbsent(
                            key, ignored -> Integer.toString(labelByCard.size() + 1));
                    result.put(entry.getKey(), label);
                });
        return Map.copyOf(result);
    }

    static int inverseRgb(int rgb) {
        return 0xFFFFFF ^ (rgb & 0xFFFFFF);
    }

    private static String normalize(String value) {
        return stripFormatting(value).toLowerCase(Locale.ROOT)
                .replace('_', ' ')
                .replaceAll("[^a-z ]", " ")
                .replaceAll("\\s+", " ").trim();
    }

    private static boolean hasColorToken(String normalizedText, String color) {
        if (normalizedText.isBlank()) return false;
        return (" " + normalizedText + " ").contains(" " + color + " ");
    }

    private static String unqualified(String value) {
        if (value == null) return "";
        int separator = value.indexOf(':');
        return separator < 0 ? value : value.substring(separator + 1);
    }

    private static String stripFormatting(String value) {
        return value == null ? "" : value.replaceAll("§.", "");
    }
}

package com.keilory.shadowmantle.bazaar;

import java.util.List;
import java.util.Locale;

final class ScreenClassifier {
    private static final List<String> CHEST_NAMES = List.of(
            "wood", "gold", "diamond", "emerald", "obsidian", "bedrock"
    );

    private ScreenClassifier() {
    }

    static String normalize(String value) {
        if (value == null) return "";
        return value.replace('\u00A0', ' ')
                .replaceAll("§.", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    static DungeonChestScreenType classify(String title) {
        return classify(title, false);
    }

    static DungeonChestScreenType classify(String title, boolean hasRewardChestMarker) {
        String normalized = normalize(title);
        if (normalized.equalsIgnoreCase("Croesus")) {
            return DungeonChestScreenType.CROESUS;
        }
        String lowerTitle = normalized.toLowerCase(Locale.ROOT);
        if (lowerTitle.matches("^the catacombs - floor (?:\\d+|[ivxlcdm]+)$")) {
            return DungeonChestScreenType.SELECTION;
        }
        if (hasRewardChestMarker && isChestName(normalized)) {
            return DungeonChestScreenType.REWARD;
        }
        return DungeonChestScreenType.OTHER;
    }

    static boolean isCroesus(String title) {
        return classify(title) == DungeonChestScreenType.CROESUS;
    }

    static boolean isCatacombsSelection(String title) {
        return classify(title) == DungeonChestScreenType.SELECTION;
    }

    static boolean isRewardChest(String title, boolean hasRewardChestMarker) {
        return classify(title, hasRewardChestMarker) == DungeonChestScreenType.REWARD;
    }

    static boolean hasRewardChestMarker(net.minecraft.client.gui.screen.ingame.HandledScreen<?> screen) {
        for (var slot : screen.getScreenHandler().slots) {
            if (slot.inventory instanceof net.minecraft.entity.player.PlayerInventory || !slot.hasStack()) {
                continue;
            }
            if (normalize(slot.getStack().getName().getString()).equalsIgnoreCase("Open Reward Chest")) {
                return true;
            }
        }
        return false;
    }

    static boolean isChestName(String name) {
        String normalized = normalize(name).toLowerCase(Locale.ROOT);
        for (String chest : CHEST_NAMES) {
            if (normalized.equals(chest) || normalized.equals(chest + " chest")) {
                return true;
            }
        }
        return false;
    }

    static String chestTierName(String name) {
        String normalized = normalize(name).toLowerCase(Locale.ROOT);
        for (String chest : CHEST_NAMES) {
            if (normalized.equals(chest) || normalized.equals(chest + " chest")) {
                return chest;
            }
        }
        return normalized;
    }
}

package com.keilory.shadowmantle.chocolatefactory;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the seven employee/rabbit upgrade slots in the Chocolate Factory menu.
 * The current level is read from the item name (for example, "[106] Assistant"),
 * while the next promotion price is read from the tooltip's Cost section.
 */
public final class ChocolateFactoryRabbitParser {
    private static final int FIRST_RABBIT_SLOT = 28;
    private static final int LAST_RABBIT_SLOT = 34;
    private static final Pattern LEVEL_PATTERN =
            Pattern.compile("(?i)\\b(?:level|lvl\\.?|lv\\.?)\\s*[:#-]?\\s*(\\d+)\\b");
    private static final Pattern REVERSED_LEVEL_PATTERN =
            Pattern.compile("(?i)\\b(\\d+)\\s+(?:level|lvl)\\b");
    // SkyBlock renders rabbit levels as a bracketed number, e.g. [28].
    private static final Pattern BRACKETED_LEVEL_PATTERN =
            Pattern.compile("\\[(\\d+)\\]");
    private static final Pattern COST_AMOUNT_PATTERN =
            Pattern.compile("(?i)^\\s*\\[?\\s*([0-9][0-9,]*(?:\\.[0-9]+)?)\\s*([kmb]?)\\s*\\]?\\s*Chocolate\\s*$");

    private ChocolateFactoryRabbitParser() {
    }

    public static boolean isChocolateFactoryScreen(Screen screen) {
        if (!(screen instanceof HandledScreen<?>)) return false;
        String title = normalize(screen.getTitle().getString()).toLowerCase(Locale.ROOT);
        return title.startsWith("chocolate factory");
    }

    public static List<Rabbit> parse(HandledScreen<?> screen) {
        if (!isChocolateFactoryScreen(screen)) return List.of();

        List<Rabbit> rabbits = new ArrayList<>();
        for (Slot slot : screen.getScreenHandler().slots) {
            if (slot.id < FIRST_RABBIT_SLOT || slot.id > LAST_RABBIT_SLOT
                    || slot.inventory instanceof PlayerInventory || !slot.hasStack()) {
                continue;
            }

            ItemStack stack = slot.getStack();
            List<String> lines = new ArrayList<>();
            for (Text line : stack.getTooltip(Item.TooltipContext.DEFAULT, null, TooltipType.BASIC)) {
                lines.add(line.getString());
            }

            String name = normalize(stack.getName().getString());
            Integer level = parseLevel(name, lines);
            if (level == null || level < 0) continue;

            int employeeIndex = slot.id - FIRST_RABBIT_SLOT + 1;
            Double cost = parseCost(lines);
            if (name.isBlank()) name = "Rabbit " + employeeIndex;

            rabbits.add(new Rabbit(slot.id, employeeIndex, name, level, cost));
        }
        return List.copyOf(rabbits);
    }

    static Integer parseLevel(String itemName, List<String> lines) {
        // The level may be part of the rabbit's displayed item name (for example,
        // "Rabbit Bro [28]"), so inspect that first and never mistake the cost for a level.
        String normalizedName = normalize(itemName);
        Matcher nameMatcher = BRACKETED_LEVEL_PATTERN.matcher(normalizedName);
        if (nameMatcher.find()) return parseInteger(nameMatcher.group(1));

        for (String raw : lines) {
            String line = normalize(raw);
            Matcher matcher = LEVEL_PATTERN.matcher(line);
            if (matcher.find()) return parseInteger(matcher.group(1));

            matcher = REVERSED_LEVEL_PATTERN.matcher(line);
            if (matcher.find()) return parseInteger(matcher.group(1));

            // Keep bracketed-level fallback for servers that put it in a lore line.
            matcher = BRACKETED_LEVEL_PATTERN.matcher(line);
            if (matcher.find()) return parseInteger(matcher.group(1));
        }
        return null;
    }

    static Integer parseLevel(List<String> lines) {
        return parseLevel("", lines);
    }

    static Double parseCost(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            String line = normalize(lines.get(i));
            String lower = line.toLowerCase(Locale.ROOT);
            if (lower.contains("cost") && lower.contains("free")) return 0.0;

            boolean costLabel = lower.equals("cost") || lower.equals("cost:")
                    || lower.startsWith("cost ") || lower.endsWith(" cost");
            if (!costLabel) continue;

            // Cost is a section label; its amount is shown on the following tooltip line.
            for (int j = i + 1; j < Math.min(lines.size(), i + 3); j++) {
                String candidate = normalize(lines.get(j));
                String candidateLower = candidate.toLowerCase(Locale.ROOT);
                if (candidateLower.startsWith("promote") || candidateLower.startsWith("click to promote")) {
                    break;
                }

                Matcher matcher = COST_AMOUNT_PATTERN.matcher(candidate);
                if (matcher.matches()) {
                    double value = parseAmount(matcher.group(1), matcher.group(2));
                    if (Double.isFinite(value) && value >= 0.0) return value;
                }
            }
        }
        return null;
    }

    private static int parseInteger(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private static double parseAmount(String number, String suffix) {
        double value = Double.parseDouble(number.replace(",", ""));
        return value * switch (suffix.toLowerCase(Locale.ROOT)) {
            case "k" -> 1_000.0;
            case "m" -> 1_000_000.0;
            case "b" -> 1_000_000_000.0;
            default -> 1.0;
        };
    }

    private static String normalize(String value) {
        if (value == null) return "";
        return value.replace('\u00A0', ' ')
                .replaceAll("§.", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    /** Each promotion shown by the game increases this employee's output by +1 Chocolate/sec. */
    public record Rabbit(int slotId, int employeeIndex, String name, int level, Double cost) {
        public boolean hasUpgradeCost() {
            return cost != null && Double.isFinite(cost) && cost >= 0.0;
        }
    }

    public static Rabbit bestRabbit(List<Rabbit> rabbits, Set<Integer> excludedSlots) {
        if (rabbits == null || rabbits.isEmpty()) return null;
        Set<Integer> excluded = excludedSlots == null ? Set.of() : excludedSlots;
        return rabbits.stream()
                .filter(Rabbit::hasUpgradeCost)
                .filter(rabbit -> !excluded.contains(rabbit.slotId()))
                .min(Comparator.comparingDouble(Rabbit::cost)
                        .thenComparingInt(Rabbit::employeeIndex)
                        .thenComparingInt(Rabbit::slotId))
                .orElse(null);
    }
}

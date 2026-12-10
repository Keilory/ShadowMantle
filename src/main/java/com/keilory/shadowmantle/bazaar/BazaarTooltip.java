package com.keilory.shadowmantle.bazaar;

import com.keilory.shadowmantle.config.ShadowMantleSettings;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class BazaarTooltip {
    private static final Pattern QUANTITY_SUFFIX = Pattern.compile("^(.*?)(?:\\s+[x×](\\d+))$");
    private BazaarTooltip() {}

    public static void register(BazaarPriceDatabase database) {
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> addPriceLines(database, stack, lines));
    }

    private static void addPriceLines(BazaarPriceDatabase database, ItemStack stack, List<Text> lines) {
        if (!ShadowMantleSettings.bazaarTooltipsEnabled || stack.isEmpty() || isDungeonChestSelectionItem(stack)) return;
        try {
            BazaarPrice price = database.find(stack);
            if (price == null) return;
            double sellOne = nonNegative(price.sellPrice());
            double buyOne = nonNegative(price.buyPrice());
            int quantity = displayQuantity(stack);
            lines.add(Text.empty());

            String sellText = formatCoins(sellOne);
            String buyText = formatCoins(buyOne);
            boolean swapped = ShadowMantleSettings.bazaarSwapOrder;
            String firstLabel = swapped ? "Sell" : "Buy";
            String secondLabel = swapped ? "Buy" : "Sell";
            String firstPrice = swapped ? sellText : buyText;
            String secondPrice = swapped ? buyText : sellText;
            int firstColor = swapped ? ShadowMantleSettings.bazaarSellColor : ShadowMantleSettings.bazaarBuyColor;
            int secondColor = swapped ? ShadowMantleSettings.bazaarBuyColor : ShadowMantleSettings.bazaarSellColor;
            var textRenderer = MinecraftClient.getInstance().textRenderer;
            String[] padding = alignedPadding(textRenderer, firstLabel, firstPrice);
            MutableText headerLine = Text.literal(padding[0] + firstLabel).formatted(Formatting.GRAY);
            headerLine.append(Text.literal(" | ").formatted(Formatting.GRAY));
            headerLine.append(Text.literal(secondLabel).formatted(Formatting.GRAY));
            lines.add(headerLine);

            MutableText priceLine = Text.literal(padding[1] + firstPrice).styled(style -> style.withColor(firstColor));
            priceLine.append(Text.literal(" | ").formatted(Formatting.GRAY));
            priceLine.append(Text.literal(secondPrice).styled(style -> style.withColor(secondColor)));
            lines.add(priceLine);

            if (sellOne > 0.0 && quantity > 1) {
                lines.add(Text.literal(formatCoins(sellOne * quantity) + " [" + quantity + "]").formatted(Formatting.YELLOW));
            }
        } catch (SQLException e) {
            System.err.println("[ShadowMantle] Failed to read Bazaar price: " + e.getMessage());
        }
    }

    private static String[] alignedPadding(net.minecraft.client.font.TextRenderer renderer, String header, String price) {
        String[] spaces = {" ", "\\u2009", "\\u200A", "\\u2008", "\\u2007"};
        int[] widths = new int[spaces.length];
        for (int i = 0; i < spaces.length; i++) {
            widths[i] = renderer.getWidth(spaces[i]);
        }

        int headerWidth = renderer.getWidth(header);
        int priceWidth = renderer.getWidth(price);
        int targetWidth = Math.max(headerWidth, priceWidth);

        for (int target = targetWidth; target <= targetWidth + 64; target++) {
            String headerPadding = paddingForWidth(target - headerWidth, spaces, widths);
            if (headerPadding == null) continue;
            String pricePadding = paddingForWidth(target - priceWidth, spaces, widths);
            if (pricePadding != null) {
                return new String[] {headerPadding, pricePadding};
            }
        }

        int spaceWidth = Math.max(1, widths[0]);
        int fallbackWidth = ((targetWidth + spaceWidth - 1) / spaceWidth) * spaceWidth;
        return new String[] {
                " ".repeat(Math.max(0, (fallbackWidth - headerWidth) / spaceWidth)),
                " ".repeat(Math.max(0, (fallbackWidth - priceWidth) / spaceWidth))
        };
    }

    private static String paddingForWidth(int targetWidth, String[] spaces, int[] widths) {
        if (targetWidth < 0) return null;
        String[] best = new String[targetWidth + 1];
        best[0] = "";

        for (int width = 1; width <= targetWidth; width++) {
            for (int i = 0; i < spaces.length; i++) {
                int previousWidth = width - widths[i];
                if (widths[i] > 0 && previousWidth >= 0 && best[previousWidth] != null) {
                    String candidate = best[previousWidth] + spaces[i];
                    if (best[width] == null || candidate.length() < best[width].length()) {
                        best[width] = candidate;
                    }
                }
            }
        }
        return best[targetWidth];
    }

    private static boolean isDungeonChestSelectionItem(ItemStack stack) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!(client.currentScreen instanceof HandledScreen<?> screen)) return false;
        return DungeonChestParser.isChestSelection(screen) && DungeonChestParser.isChestName(stack.getName().getString());
    }

    private static int displayQuantity(ItemStack stack) {
        Matcher matcher = QUANTITY_SUFFIX.matcher(stack.getName().getString());
        if (matcher.matches()) {
            try {
                return Math.max(1, Integer.parseInt(matcher.group(2)));
            } catch (NumberFormatException ignored) {
            }
        }
        return Math.max(1, stack.getCount());
    }

    private static double nonNegative(Double value) {
        return value != null && Double.isFinite(value) && value >= 0.0 ? value : 0.0;
    }

    public static String formatCoins(double value) {
        if (value < 1.0) return String.format(Locale.ROOT, "%.1f", Math.max(0.0, value));
        if (value < 1_000) return Long.toString(Math.max(0L, Math.round(value)));
        if (value < 1_000_000) return formatDecimal(value / 1_000) + "k";
        if (value < 1_000_000_000) return formatDecimal(value / 1_000_000) + "m";
        if (value < 1_000_000_000_000L) return formatDecimal(value / 1_000_000_000) + "b";
        return formatDecimal(value / 1_000_000_000_000L) + "t";
    }

    private static String formatDecimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value).replaceAll("\\.0$", "");
    }
}

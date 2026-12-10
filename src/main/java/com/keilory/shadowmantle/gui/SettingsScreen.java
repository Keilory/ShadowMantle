package com.keilory.shadowmantle.gui;

import com.keilory.shadowmantle.config.ShadowMantleSettings;
import com.keilory.shadowmantle.gui.animation.AnimationManager;
import com.keilory.shadowmantle.gui.animation.Easing;
import com.keilory.shadowmantle.gui.animation.SettingsUiPreferences;
import com.keilory.shadowmantle.gui.settings.SettingsCatalog;
import com.keilory.shadowmantle.gui.settings.SettingsCatalog.RowType;
import com.keilory.shadowmantle.gui.settings.SettingsCatalog.SettingRow;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SettingsScreen extends Screen {
    private static final int PANEL_BORDER = 0xFF2B3243;
    private static final int PANEL_BACKGROUND = 0xF5101521;
    private static final int ROW_BACKGROUND = 0xFF1D2635;
    private static final int ROW_HOVER = 0xFF2A3548;
    private static final int SELECTED = 0xFF302B52;
    private static final int VANILLA_GOLD = 0xFF9A8BFF;
    private static final int TEXT_PRIMARY = 0xFFF2F4FA;
    private static final int TEXT_SECONDARY = 0xFFAEB9CC;

    private final Screen parent;
    private final AnimationManager animations = new AnimationManager();
    private Layout cachedLayout;
    private int cachedLayoutWidth = -1;
    private int cachedLayoutHeight = -1;
    private String cachedRowsCategory;
    private int cachedRowsFunction = -1;
    private String cachedRowsQuery;
    private List<SettingRow> cachedRows = List.of();
    private FunctionTabs cachedFunctionTabs;
    private String cachedTabsCategory;
    private int cachedTabsFunction = -1;
    private int cachedTabsWidth = -1;
    private boolean cachedTabsCompact;
    private String cachedCategoriesQuery;
    private List<String> cachedCategories = List.of();
    private float panelReveal = 1.0f;
    private String category = "Bazaar";
    private int selectedFunction;
    private int page;
    private TextFieldWidget search;

    private String activeColorKey;
    private float pickerHue;
    private float pickerSaturation;
    private float pickerBrightness = 1.0f;
    private int colorPickerDragTarget;

    private String backgroundStatus = "";
    private TextFieldWidget backgroundPathField;
    private boolean backgroundImportInProgress;
    private boolean draggingScoreTransparency;
    private int scoreTransparencySliderX;
    private int scoreTransparencySliderWidth;

    public SettingsScreen(Screen parent) {
        super(Text.literal("ShadowMantle Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        SettingsUiPreferences.load();
        animations.configure(SettingsUiPreferences.quality(), SettingsUiPreferences.reduceMotion());
        cachedLayout = null;
        cachedFunctionTabs = null;
        Layout layout = layout();
        search = new TextFieldWidget(textRenderer, layout.searchX, layout.searchY,
                layout.searchWidth, 20, Text.literal("Search categories"));
        search.setPlaceholder(Text.literal("Search categories or settings..."));
        search.setMaxLength(48);
        addDrawableChild(search);
        SettingsBackground.reload(client);
    }

    private Layout layout() {
        if (cachedLayout != null && cachedLayoutWidth == width && cachedLayoutHeight == height) {
            return cachedLayout;
        }
        cachedLayoutWidth = width;
        cachedLayoutHeight = height;
        cachedLayout = computeLayout();
        return cachedLayout;
    }

    private Layout computeLayout() {
        boolean compact = width < 620 || height < 370;
        if (compact) {
            int margin = 12;
            int panelY = Math.min(114, Math.max(80, height - 135));
            int navShift = 114 - panelY;
            int searchY = Math.max(0, 32 - navShift);
            int categoriesY = Math.max(26, 60 - navShift);
            int functionY = Math.max(53, 87 - navShift);
            int bottom = Math.max(panelY + 48, height - 22);
            return new Layout(
                    true,
                    margin, searchY, Math.max(80, width - margin * 2),
                    categoriesY, 23,
                    functionY, 23,
                    10, panelY, Math.max(120, width - 20), bottom,
                    panelY + 47, 44, 50
            );
        }

        int sidebarWidth = Math.max(148, Math.min(188, Math.round(width * 0.235f)));
        int panelX = sidebarWidth + 24;
        int panelWidth = Math.max(180, width - panelX - 12);
        int bottom = Math.max(124, height - 22);
        return new Layout(
                false,
                22, 70, sidebarWidth - 20,
                101, 34,
                0, 0,
                panelX, 80, panelWidth, bottom,
                137, 48, 56
        );
    }

    private String[] currentFunctions() {
        return SettingsCatalog.functionNames(category);
    }

    private void drawPanel(DrawContext context, int x, int y, int w, int h) {
        drawPanel(context, x, y, w, h, PANEL_BACKGROUND);
    }

    private void drawPanel(DrawContext context, int x, int y, int w, int h, int fillColor) {
        if (w <= 2 || h <= 2) return;
        Ui.drawRounded(context, x, y, w, h, 10, PANEL_BORDER);
        Ui.drawRounded(context, x + 1, y + 1, w - 2, h - 2, 9, fillColor);
        context.fill(x + 14, y + 1, x + w - 14, y + 2, VANILLA_GOLD);
    }

    private static int mixColor(int from, int to, float amount) {
        float t = Math.max(0.0f, Math.min(1.0f, amount));
        int a = Math.round(((from >>> 24) & 255) * (1.0f - t) + ((to >>> 24) & 255) * t);
        int r = Math.round(((from >>> 16) & 255) * (1.0f - t) + ((to >>> 16) & 255) * t);
        int g = Math.round(((from >>> 8) & 255) * (1.0f - t) + ((to >>> 8) & 255) * t);
        int b = Math.round((from & 255) * (1.0f - t) + (to & 255) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int multiplyAlpha(int color, float alpha) {
        int a = Math.round(((color >>> 24) & 255) * Math.max(0.0f, Math.min(1.0f, alpha)));
        return (color & 0x00FFFFFF) | (a << 24);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        animations.configure(SettingsUiPreferences.quality(), SettingsUiPreferences.reduceMotion());
        animations.beginFrame();
        panelReveal = animations.animate("panel.reveal", 1.0f, 0.0f, 220.0f, Easing.EASE_OUT_CUBIC);
        Layout layout = layout();
        SettingsBackground.render(context, width, height);
        context.fill(0, 0, width, 2, 0xFF777D85);
        context.fill(0, height - 2, width, height, 0xFF292C31);

        if (!layout.compact || layout.searchY >= 22) {
            drawText(context, "SHADOWMANTLE", 14, 10, TEXT_PRIMARY, true);
            drawTextRight(context, "SETTINGS", width - 14, 10, TEXT_SECONDARY);
        }
        if (!layout.compact) {
            drawPanel(context, layout.searchX - 3, layout.searchY - 3,
                    layout.searchWidth + 6, 26, 0xFF171F2B);
        }

        if (layout.compact) {
            renderCompactNavigation(context, layout, mouseX, mouseY);
        } else {
            renderWideNavigation(context, layout, mouseX, mouseY);
        }

        drawPanel(context, layout.panelX, layout.panelY,
                layout.panelWidth, layout.panelBottom - layout.panelY,
                mixColor(0x00101521, PANEL_BACKGROUND, panelReveal));
        renderSettings(context, layout, mouseX, mouseY);

        super.render(context, mouseX, mouseY, delta);
        drawText(context, "ESC  Back", 14, height - 15, TEXT_SECONDARY, false);

        if (activeColorKey != null) {
            renderColorPicker(context);
        }
    }

    private String categoryAnimationKey(String name) {
        return switch (name) {
            case "Bazaar" -> "category.bazaar";
            case "Dungeon" -> "category.dungeon";
            case "Minimap" -> "category.minimap";
            case "Experiments" -> "category.experiments";
            case "Movement" -> "category.movement";
            case "Chocolate Factory" -> "category.factory";
            case "GUI" -> "category.gui";
            default -> "category.other";
        };
    }

    private void renderWideNavigation(DrawContext context, Layout layout, int mouseX, int mouseY) {
        int sidebarWidth = layout.panelX - 24;
        drawPanel(context, 12, 42, sidebarWidth, Math.max(1, height - 64));
        drawText(context, "CATEGORIES", 22, 51, TEXT_SECONDARY, true);

        List<String> categories = filteredCategories();
        for (int i = 0; i < categories.size(); i++) {
            String name = categories.get(i);
            int y = layout.categoriesY + i * layout.categorySlotHeight;
            boolean selected = category.equals(name);
            boolean hovered = mouseX >= 20 && mouseX <= layout.panelX - 20
                    && mouseY >= y - 4 && mouseY < y + 28;
            float focus = animations.animate(categoryAnimationKey(name),
                    selected ? 1.0f : hovered ? 0.28f : 0.0f,
                    0.0f, 145.0f, Easing.EASE_OUT_CUBIC);
            if (focus > 0.005f) {
                Ui.drawRounded(context, 20, y - 4, layout.panelX - 40, 32, 8,
                        mixColor(0x001D2635, selected ? SELECTED : ROW_HOVER, focus));
            }
            if (selected) {
                Ui.drawRounded(context, 20, y + 1, 3, 22, 1, VANILLA_GOLD);
            }
            drawText(context, name, 31, y + 6,
                    selected ? TEXT_PRIMARY : TEXT_SECONDARY, selected);
        }
        if (categories.isEmpty()) {
            drawText(context, "No categories found", 22, layout.categoriesY + 6, TEXT_SECONDARY, false);
        }

        drawPanel(context, layout.panelX, 42, layout.panelWidth, 30);
        drawText(context, "FUNCTIONS", layout.panelX + 10, 51, TEXT_SECONDARY, true);
        renderFunctionTabs(context, layout, mouseX, mouseY);
    }

    private void renderCompactNavigation(DrawContext context, Layout layout, int mouseX, int mouseY) {
        drawPanel(context, 10, layout.searchY - 3, width - 20, 26);
        drawPanel(context, 10, layout.categoriesY - 2, width - 20, layout.categorySlotHeight + 2);
        drawPanel(context, 10, layout.functionY - 2, width - 20, 27);

        List<String> categories = filteredCategories();
        if (categories.isEmpty()) {
            drawCenteredText(context, "No categories found", width / 2, layout.categoriesY + 6,
                    TEXT_SECONDARY, false);
        } else {
            int availableWidth = width - 28;
            int slotWidth = availableWidth / categories.size();
            for (int i = 0; i < categories.size(); i++) {
                String name = categories.get(i);
                int x = 14 + i * slotWidth;
                boolean selected = category.equals(name);
                boolean hovered = mouseX >= x && mouseX < x + slotWidth
                        && mouseY >= layout.categoriesY && mouseY < layout.categoriesY + 22;
                float focus = animations.animate(categoryAnimationKey(name),
                        selected ? 1.0f : hovered ? 0.28f : 0.0f,
                        0.0f, 145.0f, Easing.EASE_OUT_CUBIC);
                if (focus > 0.005f) {
                    Ui.drawRounded(context, x, layout.categoriesY, slotWidth - 3, 21, 6,
                            mixColor(0x001D2635, selected ? SELECTED : ROW_HOVER, focus));
                }
                if (selected) {
                    Ui.drawRounded(context, x + 7, layout.categoriesY + 19,
                            Math.max(1, slotWidth - 17), 2, 1, VANILLA_GOLD);
                }
                String label = "Chocolate Factory".equals(name) ? "Factory" : name;
                drawCenteredText(context, label, x + (slotWidth - 3) / 2,
                        layout.categoriesY + 6, selected ? TEXT_PRIMARY : TEXT_SECONDARY, selected);
            }
        }

        renderFunctionTabs(context, layout, mouseX, mouseY);
    }

    private void renderFunctionTabs(DrawContext context, Layout layout, int mouseX, int mouseY) {
        String[] functions = currentFunctions();
        FunctionTabs tabs = functionTabsLayout(layout);
        int y = layout.compact ? layout.functionY : 46;
        int height = layout.compact ? 21 : 22;

        for (int i = tabs.firstIndex; i < tabs.firstIndex + tabs.visibleCount; i++) {
            int x = tabs.startX + (i - tabs.firstIndex) * (tabs.tabWidth + tabs.gap);
            boolean selected = i == selectedFunction;
            boolean hovered = mouseX >= x && mouseX <= x + tabs.tabWidth
                    && mouseY >= y && mouseY <= y + height;
            int fill = selected ? SELECTED : hovered ? ROW_HOVER : 0xFF222B39;
            Ui.drawRounded(context, x, y, tabs.tabWidth, height, 7, 0xFF2D394C);
            Ui.drawRounded(context, x + 1, y + 1, tabs.tabWidth - 2, height - 2, 6, fill);
            drawCenteredText(context, functions[i], x + tabs.tabWidth / 2, y + 6,
                    selected ? TEXT_PRIMARY : TEXT_SECONDARY, selected);
        }

        float selectedPosition = animations.animate("function.selected", selectedFunction,
                selectedFunction, 190.0f, Easing.EASE_IN_OUT_CUBIC);
        float local = Math.max(0.0f, Math.min(tabs.visibleCount - 1.0f, selectedPosition - tabs.firstIndex));
        int lower = (int) Math.floor(local);
        int upper = Math.min(tabs.visibleCount - 1, lower + 1);
        float fraction = local - lower;
        int lowerX = tabs.startX + lower * (tabs.tabWidth + tabs.gap);
        int upperX = tabs.startX + upper * (tabs.tabWidth + tabs.gap);
        int indicatorX = Math.round(lowerX + (upperX - lowerX) * fraction);
        Ui.drawRounded(context, indicatorX + 7, y + height - 3, tabs.tabWidth - 14, 2, 1, VANILLA_GOLD);
    }

    private FunctionTabs functionTabsLayout(Layout layout) {
        if (cachedFunctionTabs != null && category.equals(cachedTabsCategory)
                && selectedFunction == cachedTabsFunction && layout.panelWidth == cachedTabsWidth
                && layout.compact == cachedTabsCompact) return cachedFunctionTabs;

        String[] functions = currentFunctions();
        int startX = layout.compact ? 14 : layout.panelX + 91;
        int availableWidth = Math.max(1,
                layout.compact ? width - 28 : layout.panelWidth - 103);
        int gap = 6;
        int visibleCount = Math.min(functions.length,
                Math.max(1, (availableWidth + gap) / (58 + gap)));
        int firstIndex = Math.max(0, Math.min(functions.length - visibleCount,
                selectedFunction - visibleCount / 2));
        int tabWidth = Math.max(1, Math.min(132,
                (availableWidth - gap * (visibleCount - 1)) / visibleCount));
        if (visibleCount == 1 && tabWidth < 132) {
            startX += (availableWidth - tabWidth) / 2;
        }
        cachedTabsCategory = category;
        cachedTabsFunction = selectedFunction;
        cachedTabsWidth = layout.panelWidth;
        cachedTabsCompact = layout.compact;
        cachedFunctionTabs = new FunctionTabs(startX, gap, tabWidth, firstIndex, visibleCount);
        return cachedFunctionTabs;
    }

    private void restartPanelTransition() {
        animations.restart("panel.reveal", 0.0f, 1.0f, 175.0f, Easing.EASE_OUT_CUBIC);
    }

    private void renderSettings(DrawContext context, Layout layout, int mouseX, int mouseY) {
        List<SettingRow> rows = rows();
        String[] functions = currentFunctions();
        String function = functions[Math.min(selectedFunction, functions.length - 1)];

        int titleY = layout.panelY + 10;
        drawText(context, category + "  /  " + function,
                layout.panelX + 13, titleY, TEXT_PRIMARY, true);
        if (layout.compact) {
            drawText(context, "LMB: previous value  ·  RMB: next value",
                    layout.panelX + 13, titleY + 17, TEXT_SECONDARY, false);
        } else {
            drawText(context, "LMB: previous value  ·  RMB: next value",
                    layout.panelX + 13, titleY + 19, TEXT_SECONDARY, false);
        }

        int dividerY = layout.firstRowY - 9;
        context.fill(layout.panelX + 12, dividerY,
                layout.panelX + layout.panelWidth - 12, dividerY + 1, 0xFF555B63);

        int visibleRows = visibleRowCount(layout, rows.size());
        page = Math.max(0, Math.min(page, Math.max(0, rows.size() - visibleRows)));
        int rowRight = layout.panelX + layout.panelWidth - 12;
        int controlRight = rowRight - 10;
        int rowTextX = layout.panelX + 12;

        context.enableScissor(layout.panelX + 8, layout.firstRowY,
                rowRight, layout.panelBottom - 22);
        for (int i = page; i < rows.size() && i < page + visibleRows; i++) {
            SettingRow row = rows.get(i);
            int rowY = layout.firstRowY + (i - page) * layout.rowSpacing;
            int rowBottom = rowY + layout.rowHeight;
            int controlWidth = controlWidth(row.type(), layout.compact);
            int controlX = controlRight - controlWidth;
            boolean hovered = activeColorKey == null
                    && mouseX >= layout.panelX + 8 && mouseX <= rowRight
                    && mouseY >= rowY && mouseY <= rowBottom;
            float hoverProgress = animations.animate(row.hoverAnimationKey(), hovered ? 1.0f : 0.0f,
                    0.0f, 130.0f, Easing.EASE_OUT_CUBIC);
            int rowColor = mixColor(ROW_BACKGROUND, ROW_HOVER, hoverProgress);
            Ui.drawRounded(context, layout.panelX + 10, rowY, rowRight - layout.panelX - 10,
                    rowBottom - rowY, 7, mixColor(0x001D2635, rowColor, panelReveal));
            context.fill(layout.panelX + 18, rowY + 1, rowRight - 8, rowY + 2,
                    multiplyAlpha(0xFF39465B, panelReveal));

            int maxTextWidth = Math.max(32, controlX - rowTextX - 12);
            drawTextFitted(context, row.label(), rowTextX + 8, rowY + 7,
                    maxTextWidth, multiplyAlpha(TEXT_PRIMARY, panelReveal), true);

            if (!layout.compact && layout.panelWidth >= 430) {
                drawTextFitted(context, row.description(), rowTextX + 8, rowY + 26,
                        maxTextWidth, multiplyAlpha(TEXT_SECONDARY, panelReveal), false);
            }

            switch (row.type()) {
                case TOGGLE -> renderToggle(context, controlX, rowY, row, controlWidth);
                case COLOR -> renderColorControl(context, controlX, rowY, getColor(row.key()), controlWidth);
                case FONT_SIZE -> renderFontSizeControl(context, controlX, rowY);
                case BACKGROUND -> renderBackgroundControl(context, controlX, rowY, layout.compact);
                case LINE_WIDTH -> renderPathLineWidthControl(context, controlX, rowY);
                case PATH_REFRESH -> renderPathRefreshControl(context, controlX, rowY);
                case FACTORY_DELAY -> renderFactoryDelayControl(context, controlX, rowY);
                case EXPERIMENTATION_DELAY -> renderExperimentationDelayControl(context, controlX, rowY);
                case HUD_SETTINGS -> renderHudSettingsControl(context, controlX, rowY, controlWidth);
                case SCORE_TRANSPARENCY -> renderScoreTransparencyControl(
                        context, controlX, rowY, controlWidth, row.valueAnimationKey());
                case SCORE_MODE -> renderScoreModeControl(context, controlX, rowY, controlWidth);
                case CONFIG_SHARING -> renderConfigSharingControl(context, controlX, rowY, controlWidth);
                case ANIMATION_QUALITY -> renderAnimationQualityControl(context, controlX, rowY, controlWidth);
                case REDUCE_MOTION -> renderToggle(context, controlX, rowY, row, controlWidth);
                case MINIMAP_OPTION -> renderMinimapOption(context, controlX, rowY, row.key(), controlWidth);
                case MINIMAP_VALUE -> renderMinimapValue(context, controlX, rowY, row.key(), controlWidth);
            }
        }
        context.disableScissor();

        if (rows.isEmpty()) {
            drawText(context, "No settings available", layout.panelX + 13,
                    layout.firstRowY + 8, TEXT_SECONDARY, false);
        }

        if (!backgroundStatus.isEmpty() && category.equals("GUI")) {
            drawTextFitted(context, backgroundStatus, layout.panelX + 13,
                    layout.panelBottom - 15, layout.panelWidth - 26, TEXT_SECONDARY, false);
        } else if (rows.size() > visibleRows) {
            drawText(context, "Use the mouse wheel to scroll",
                    layout.panelX + 13, layout.panelBottom - 15, TEXT_SECONDARY, false);
        }
    }

    private int controlWidth(RowType type, boolean compact) {
        return switch (type) {
            case TOGGLE -> 66;
            case COLOR -> 78;
            case FONT_SIZE -> 94;
            case BACKGROUND -> compact ? 124 : 136;
            case LINE_WIDTH, PATH_REFRESH, FACTORY_DELAY, EXPERIMENTATION_DELAY -> 114;
            case HUD_SETTINGS, CONFIG_SHARING -> 114;
            case SCORE_TRANSPARENCY -> 128;
            case SCORE_MODE -> 114;
            case ANIMATION_QUALITY -> 124;
            case REDUCE_MOTION -> 66;
            case MINIMAP_OPTION -> 132;
            case MINIMAP_VALUE -> 114;
        };
    }

    private void renderToggle(DrawContext context, int x, int y, SettingRow row, int width) {
        boolean enabled = row.type() == RowType.REDUCE_MOTION
                ? SettingsUiPreferences.reduceMotion() : getToggle(row.key());
        float progress = animations.animate(row.toggleAnimationKey(), enabled ? 1.0f : 0.0f,
                enabled ? 1.0f : 0.0f, 190.0f, Easing.EASE_OUT_CUBIC);
        int track = mixColor(0xFF394354, 0xFF6354C7, progress);
        Ui.drawRounded(context, x, y + 10, width, 23, 12, track);
        int knobX = x + 3 + Math.round(progress * Math.max(0, width - 22));
        Ui.drawRounded(context, knobX, y + 13, 17, 17, 9, 0xFFF4F5FA);
        drawCenteredText(context, enabled ? "ON" : "OFF", x + width / 2,
                y + 17, multiplyAlpha(TEXT_PRIMARY, panelReveal), true);
    }

    private void renderAnimationQualityControl(DrawContext context, int x, int y, int width) {
        drawSmallButton(context, x, y + 9, width, 26,
                SettingsUiPreferences.quality().label(), true);
    }

    private void renderColorControl(DrawContext context, int x, int y, int color, int width) {
        context.fill(x, y + 8, x + width, y + 36, 0xFF111316);
        context.fill(x + 2, y + 10, x + width - 2, y + 34, color);
        drawCenteredText(context, "EDIT", x + width / 2, y + 17,
                (color & 0x00FFFFFF) > 0x00808080 ? 0xFF101214 : TEXT_PRIMARY, true);
    }

    private void renderFontSizeControl(DrawContext context, int x, int y) {
        drawSmallButton(context, x, y + 9, 94, 26,
                Math.round(ShadowMantleSettings.guiFontScale * 100.0f) + "%", true);
    }

    private void renderPathLineWidthControl(DrawContext context, int x, int y) {
        drawSmallButton(context, x, y + 9, 114, 26,
                String.format(Locale.ROOT, "%.3f", ShadowMantleSettings.dungeonPathLineWidth), true);
    }

    private void renderPathRefreshControl(DrawContext context, int x, int y) {
        drawSmallButton(context, x, y + 9, 114, 26,
                ShadowMantleSettings.dungeonPathRefreshInterval + " ticks", true);
    }

    private void renderFactoryDelayControl(DrawContext context, int x, int y) {
        drawSmallButton(context, x, y + 9, 114, 26,
                ShadowMantleSettings.chocolateFactoryUpgradeDelayTicks + " ticks", true);
    }

    private void renderExperimentationDelayControl(DrawContext context, int x, int y) {
        drawSmallButton(context, x, y + 9, 114, 26,
                ShadowMantleSettings.experimentationAutoSolveDelayTicks + " ticks", true);
    }

    private void renderMinimapOption(DrawContext context, int x, int y,
                                      String key, int controlWidth) {
        String value = switch (key) {
            case "minimap.shape" -> "CIRCLE".equals(ShadowMantleSettings.minimapShape)
                    ? "CIRCLE" : "SQUARE";
            case "minimap.orientation" -> "PLAYER_UP".equals(ShadowMantleSettings.minimapOrientation)
                    ? "PLAYER UP" : "NORTH UP";
            case "minimap.markerStyle" -> switch (ShadowMantleSettings.minimapMarkerStyle) {
                case "TRIANGLE" -> "TRIANGLE";
                case "CHEVRON" -> "CHEVRON";
                case "OUTLINED_ARROW" -> "OUTLINED";
                default -> "ARROW";
            };
            default -> "DEFAULT";
        };
        drawSmallButton(context, x, y + 9, controlWidth, 26, value, true);
    }

    private void renderMinimapValue(DrawContext context, int x, int y,
                                    String key, int controlWidth) {
        String value = switch (key) {
            case "minimap.size" -> ShadowMantleSettings.minimapSize + " px";
            case "minimap.zoom" -> String.format(Locale.ROOT, "%.1fx", ShadowMantleSettings.minimapZoom);
            case "minimap.transparency" -> ShadowMantleSettings.minimapTransparency + "%";
            case "minimap.markerSize" -> ShadowMantleSettings.minimapMarkerSize + " px";
            case "minimap.markerOpacity" -> ShadowMantleSettings.minimapMarkerOpacity + "%";
            case "minimap.outlineWidth" -> ShadowMantleSettings.minimapOutlineWidth + " px";
            case "minimap.updateIntervalTicks" -> ShadowMantleSettings.minimapUpdateIntervalTicks + " ticks";
            default -> "-";
        };
        drawSmallButton(context, x, y + 9, controlWidth, 26, value, true);
    }

    private void renderHudSettingsControl(DrawContext context, int x, int y, int controlWidth) {
        drawSmallButton(context, x, y + 9, controlWidth, 26, "EDIT", true);
    }


    private void renderScoreModeControl(DrawContext context, int x, int y, int controlWidth) {
        drawSmallButton(context, x, y + 9, controlWidth, 26,
                ShadowMantleSettings.dungeonScoreHudUnderMap ? "UNDER MAP" : "FLOATING", true);
    }

    private void renderScoreTransparencyControl(DrawContext context, int x, int y,
                                                int controlWidth, String animationKey) {
        int value = ShadowMantleSettings.dungeonScoreHudTransparency;
        float progress = animations.animate(animationKey, value / 100.0f, value / 100.0f,
                150.0f, Easing.EASE_OUT_CUBIC);
        int displayValue = Math.round(progress * 100.0f);
        drawTextRight(context, displayValue + "%", x + controlWidth, y + 6, TEXT_PRIMARY);
        int barX = x + 5;
        int barRight = x + controlWidth - 5;
        int barY = y + 25;
        int fillRight = barX + Math.round((barRight - barX) * progress);
        context.fill(barX, barY, barRight, barY + 5, 0xFF111316);
        if (fillRight > barX) {
            context.fill(barX, barY, fillRight, barY + 5, VANILLA_GOLD);
        }
        context.fill(fillRight - 2, barY - 2, fillRight + 3, barY + 7, 0xFFFFFFFF);
    }

    private void updateScoreTransparencySlider(double mouseX) {
        if (scoreTransparencySliderWidth <= 0) return;
        double fraction = (mouseX - scoreTransparencySliderX)
                / (double) scoreTransparencySliderWidth;
        int value = (int) Math.round(Math.max(0.0, Math.min(1.0, fraction)) * 100.0);
        ShadowMantleSettings.dungeonScoreHudTransparency = value;
    }

    private void renderConfigSharingControl(DrawContext context, int x, int y, int controlWidth) {
        drawSmallButton(context, x, y + 9, controlWidth, 26, "OPEN", true);
    }

    private void renderBackgroundControl(DrawContext context, int x, int y, boolean compact) {
        int browseWidth = compact ? 66 : 72;
        int removeWidth = compact ? 52 : 58;
        drawSmallButton(context, x, y + 9, browseWidth, 26,
                backgroundPathField == null ? "Path..." : "Load", false);
        drawSmallButton(context, x + browseWidth + 5, y + 9, removeWidth, 26, "Clear", false);
    }

    private void drawSmallButton(DrawContext context, int x, int y, int w, int h,
                                 String label, boolean emphasized) {
        Ui.drawRounded(context, x, y, w, h, 7, emphasized ? 0xFF35334F : 0xFF242D3B);
        if (emphasized) context.fill(x + 8, y + h - 2, x + w - 8, y + h - 1, VANILLA_GOLD);
        drawCenteredText(context, label, x + w / 2, y + (h - 8) / 2,
                TEXT_PRIMARY, true);
    }

    private int visibleRowCount(Layout layout, int rowCount) {
        if (rowCount <= 0) return 0;
        int available = layout.panelBottom - 22 - layout.firstRowY - layout.rowHeight;
        int fittingRows = 1 + Math.max(0, available / layout.rowSpacing);
        return Math.max(1, Math.min(rowCount, fittingRows));
    }

    private String searchQuery() {
        return search == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
    }

    private List<String> filteredCategories() {
        String query = searchQuery();
        if (query.equals(cachedCategoriesQuery)) return cachedCategories;
        List<String> result = new ArrayList<>();
        for (String name : SettingsCatalog.categories()) {
            if (query.isEmpty() || name.toLowerCase(Locale.ROOT).contains(query)) result.add(name);
        }
        if (!query.isEmpty() && result.isEmpty()) {
            for (String name : SettingsCatalog.categories()) result.add(name);
        }
        cachedCategoriesQuery = query;
        cachedCategories = List.copyOf(result);
        return cachedCategories;
    }

    private List<SettingRow> rows() {
        String query = searchQuery();
        if (category.equals(cachedRowsCategory) && selectedFunction == cachedRowsFunction
                && query.equals(cachedRowsQuery)) return cachedRows;
        List<SettingRow> result = new ArrayList<>(SettingsCatalog.rowsFor(category, selectedFunction));
        if (!query.isEmpty()) {
            result.removeIf(row -> !row.label().toLowerCase(Locale.ROOT).contains(query)
                    && !row.description().toLowerCase(Locale.ROOT).contains(query)
                    && !row.key().toLowerCase(Locale.ROOT).contains(query));
        }
        if (cachedRowsQuery != null && !cachedRowsQuery.equals(query)) restartPanelTransition();
        cachedRowsCategory = category;
        cachedRowsFunction = selectedFunction;
        cachedRowsQuery = query;
        cachedRows = List.copyOf(result);
        return cachedRows;
    }

    private boolean getToggle(String key) {
        return switch (key) {
            case "bazaar.scanner" -> ShadowMantleSettings.bazaarScannerEnabled;
            case "bazaar.tooltips" -> ShadowMantleSettings.bazaarTooltipsEnabled;
            case "bazaar.swapOrder" -> ShadowMantleSettings.bazaarSwapOrder;
            case "dungeon.chests.enabled" -> ShadowMantleSettings.dungeonChestsEnabled;
            case "dungeon.chests.attackToOpen" -> ShadowMantleSettings.dungeonChestsOpenWithAttack;
            case "player.autoSprint" -> ShadowMantleSettings.autoSprintEnabled;
            case "experimentation.solver.enabled" -> ShadowMantleSettings.experimentationSolverEnabled;
            case "experimentation.chronomatron.enabled" -> ShadowMantleSettings.experimentationChronomatronEnabled;
            case "experimentation.ultrasequencer.enabled" -> ShadowMantleSettings.experimentationUltrasequencerEnabled;
            case "experimentation.superpairs.enabled" -> ShadowMantleSettings.experimentationSuperpairsEnabled;
            case "experimentation.autoSolve.enabled" -> ShadowMantleSettings.experimentationAutoSolveEnabled;
            case "dungeon.mobs.enabled" -> ShadowMantleSettings.dungeonMobsEnabled;
            case "dungeon.allies.highlight" -> ShadowMantleSettings.dungeonAllyHighlightEnabled;
            case "minimap.enabled" -> ShadowMantleSettings.minimapEnabled;
            case "minimap.showTerrain" -> ShadowMantleSettings.minimapShowTerrain;
            case "minimap.showPlayers" -> ShadowMantleSettings.minimapShowPlayers;
            case "minimap.showSelf" -> ShadowMantleSettings.minimapShowSelf;
            case "dungeon.stats.history.enabled" -> ShadowMantleSettings.dungeonStatsHistoryEnabled;
            case "dungeon.score.hud" -> ShadowMantleSettings.hudElementVisible("dungeon_score");
            case "dungeon.navigation.witherDoor.guide" -> ShadowMantleSettings.dungeonWitherDoorGuideEnabled;
            case "dungeon.navigation.witherDoor.highlight" -> ShadowMantleSettings.dungeonWitherDoorHighlightEnabled;
            case "dungeon.navigation.bloodDoor.guide" -> ShadowMantleSettings.dungeonBloodDoorGuideEnabled;
            case "dungeon.navigation.bloodDoor.highlight" -> ShadowMantleSettings.dungeonBloodDoorHighlightEnabled;
            case "dungeon.bloodRoom.mobHighlight" -> ShadowMantleSettings.dungeonBloodRoomMobHighlightEnabled;
            case "dungeon.bloodRoom.notification" -> ShadowMantleSettings.dungeonBloodRoomNotificationEnabled;
            default -> false;
        };
    }

    private int getColor(String key) {
        return switch (key) {
            case "bazaar.sellColor" -> ShadowMantleSettings.bazaarSellColor;
            case "bazaar.buyColor" -> ShadowMantleSettings.bazaarBuyColor;
            case "dungeon.chests.bestColor" -> ShadowMantleSettings.chestBestColor;
            case "dungeon.chests.worstColor" -> ShadowMantleSettings.chestWorstColor;
            case "dungeon.mobs.color" -> ShadowMantleSettings.mobGlowColor;
            case "dungeon.allies.color" -> ShadowMantleSettings.dungeonAllyGlowColor;
            case "dungeon.navigation.path.lineColor" -> ShadowMantleSettings.dungeonPathLineColor;
            case "dungeon.navigation.path.jumpColor" -> ShadowMantleSettings.dungeonPathJumpColor;
            case "dungeon.navigation.path.blockColor" -> ShadowMantleSettings.dungeonPathBlockColor;
            case "dungeon.threeWeirdos.chestColor" -> ShadowMantleSettings.threeWeirdosChestColor;
            case "minimap.markerColor" -> ShadowMantleSettings.minimapMarkerColor;
            case "minimap.selfMarkerColor" -> ShadowMantleSettings.minimapSelfMarkerColor;
            case "minimap.outlineColor" -> ShadowMantleSettings.minimapOutlineColor;
            default -> 0xFFFFFFFF;
        };
    }

    private void toggle(String key) {
        switch (key) {
            case "bazaar.scanner" -> ShadowMantleSettings.bazaarScannerEnabled = !ShadowMantleSettings.bazaarScannerEnabled;
            case "bazaar.tooltips" -> ShadowMantleSettings.bazaarTooltipsEnabled = !ShadowMantleSettings.bazaarTooltipsEnabled;
            case "bazaar.swapOrder" -> ShadowMantleSettings.bazaarSwapOrder = !ShadowMantleSettings.bazaarSwapOrder;
            case "dungeon.chests.enabled" -> ShadowMantleSettings.dungeonChestsEnabled = !ShadowMantleSettings.dungeonChestsEnabled;
            case "dungeon.chests.attackToOpen" -> ShadowMantleSettings.dungeonChestsOpenWithAttack = !ShadowMantleSettings.dungeonChestsOpenWithAttack;
            case "player.autoSprint" -> ShadowMantleSettings.autoSprintEnabled = !ShadowMantleSettings.autoSprintEnabled;
            case "experimentation.solver.enabled" -> ShadowMantleSettings.experimentationSolverEnabled = !ShadowMantleSettings.experimentationSolverEnabled;
            case "experimentation.chronomatron.enabled" -> ShadowMantleSettings.experimentationChronomatronEnabled = !ShadowMantleSettings.experimentationChronomatronEnabled;
            case "experimentation.ultrasequencer.enabled" -> ShadowMantleSettings.experimentationUltrasequencerEnabled = !ShadowMantleSettings.experimentationUltrasequencerEnabled;
            case "experimentation.superpairs.enabled" -> ShadowMantleSettings.experimentationSuperpairsEnabled = !ShadowMantleSettings.experimentationSuperpairsEnabled;
            case "experimentation.autoSolve.enabled" -> ShadowMantleSettings.experimentationAutoSolveEnabled = !ShadowMantleSettings.experimentationAutoSolveEnabled;
            case "dungeon.mobs.enabled" -> ShadowMantleSettings.dungeonMobsEnabled = !ShadowMantleSettings.dungeonMobsEnabled;
            case "dungeon.allies.highlight" -> ShadowMantleSettings.dungeonAllyHighlightEnabled = !ShadowMantleSettings.dungeonAllyHighlightEnabled;
            case "minimap.enabled" -> ShadowMantleSettings.minimapEnabled = !ShadowMantleSettings.minimapEnabled;
            case "minimap.showTerrain" -> ShadowMantleSettings.minimapShowTerrain = !ShadowMantleSettings.minimapShowTerrain;
            case "minimap.showPlayers" -> ShadowMantleSettings.minimapShowPlayers = !ShadowMantleSettings.minimapShowPlayers;
            case "minimap.showSelf" -> ShadowMantleSettings.minimapShowSelf = !ShadowMantleSettings.minimapShowSelf;
            case "dungeon.stats.history.enabled" -> ShadowMantleSettings.dungeonStatsHistoryEnabled =
                    !ShadowMantleSettings.dungeonStatsHistoryEnabled;
            case "dungeon.score.hud" -> ShadowMantleSettings.setHudElementVisible("dungeon_score",
                    !ShadowMantleSettings.hudElementVisible("dungeon_score"));
            case "dungeon.navigation.witherDoor.guide" -> ShadowMantleSettings.dungeonWitherDoorGuideEnabled = !ShadowMantleSettings.dungeonWitherDoorGuideEnabled;
            case "dungeon.navigation.witherDoor.highlight" -> ShadowMantleSettings.dungeonWitherDoorHighlightEnabled = !ShadowMantleSettings.dungeonWitherDoorHighlightEnabled;
            case "dungeon.navigation.bloodDoor.guide" -> ShadowMantleSettings.dungeonBloodDoorGuideEnabled = !ShadowMantleSettings.dungeonBloodDoorGuideEnabled;
            case "dungeon.navigation.bloodDoor.highlight" -> ShadowMantleSettings.dungeonBloodDoorHighlightEnabled = !ShadowMantleSettings.dungeonBloodDoorHighlightEnabled;
            case "dungeon.bloodRoom.mobHighlight" -> ShadowMantleSettings.dungeonBloodRoomMobHighlightEnabled = !ShadowMantleSettings.dungeonBloodRoomMobHighlightEnabled;
            case "dungeon.bloodRoom.notification" -> ShadowMantleSettings.dungeonBloodRoomNotificationEnabled = !ShadowMantleSettings.dungeonBloodRoomNotificationEnabled;
        }
        ShadowMantleSettings.save();
    }

    private void cycleMinimapOption(String key, int direction) {
        switch (key) {
            case "minimap.shape" -> ShadowMantleSettings.minimapShape =
                    "CIRCLE".equals(ShadowMantleSettings.minimapShape) ? "SQUARE" : "CIRCLE";
            case "minimap.orientation" -> ShadowMantleSettings.minimapOrientation =
                    "PLAYER_UP".equals(ShadowMantleSettings.minimapOrientation)
                            ? "NORTH_UP" : "PLAYER_UP";
            case "minimap.markerStyle" -> {
                String[] styles = {"TRIANGLE", "ARROW", "CHEVRON", "OUTLINED_ARROW"};
                int current = 0;
                for (int i = 0; i < styles.length; i++) {
                    if (styles[i].equals(ShadowMantleSettings.minimapMarkerStyle)) current = i;
                }
                ShadowMantleSettings.minimapMarkerStyle =
                        styles[Math.floorMod(current + direction, styles.length)];
            }
        }
        ShadowMantleSettings.save();
    }

    private void changeMinimapValue(String key, int direction) {
        switch (key) {
            case "minimap.size" -> ShadowMantleSettings.minimapSize =
                    Math.max(96, Math.min(220, ShadowMantleSettings.minimapSize + direction * 8));
            case "minimap.zoom" -> {
                float value = ShadowMantleSettings.minimapZoom + direction * 0.1f;
                ShadowMantleSettings.minimapZoom =
                        Math.round(Math.max(0.25f, Math.min(4.0f, value)) * 100.0f) / 100.0f;
            }
            case "minimap.transparency" -> ShadowMantleSettings.minimapTransparency =
                    Math.max(0, Math.min(100, ShadowMantleSettings.minimapTransparency + direction * 5));
            case "minimap.markerSize" -> ShadowMantleSettings.minimapMarkerSize =
                    Math.max(4, Math.min(16, ShadowMantleSettings.minimapMarkerSize + direction));
            case "minimap.markerOpacity" -> ShadowMantleSettings.minimapMarkerOpacity =
                    Math.max(0, Math.min(100, ShadowMantleSettings.minimapMarkerOpacity + direction * 5));
            case "minimap.outlineWidth" -> ShadowMantleSettings.minimapOutlineWidth =
                    Math.max(0, Math.min(4, ShadowMantleSettings.minimapOutlineWidth + direction));
            case "minimap.updateIntervalTicks" -> ShadowMantleSettings.minimapUpdateIntervalTicks =
                    Math.max(1, Math.min(40, ShadowMantleSettings.minimapUpdateIntervalTicks + direction));
        }
        ShadowMantleSettings.save();
    }

    private void changePathLineWidth(float amount) {
        float width = ShadowMantleSettings.dungeonPathLineWidth + amount;
        width = Math.max(0.04f, Math.min(0.20f, width));
        ShadowMantleSettings.dungeonPathLineWidth = Math.round(width * 1000.0f) / 1000.0f;
        ShadowMantleSettings.save();
    }

    private void changePathRefreshInterval(int amount) {
        ShadowMantleSettings.dungeonPathRefreshInterval = Math.max(5,
                Math.min(12, ShadowMantleSettings.dungeonPathRefreshInterval + amount));
        ShadowMantleSettings.save();
    }

    private void changeFactoryUpgradeDelay(int amount) {
        ShadowMantleSettings.chocolateFactoryUpgradeDelayTicks = Math.max(1,
                Math.min(40, ShadowMantleSettings.chocolateFactoryUpgradeDelayTicks + amount));
        ShadowMantleSettings.save();
    }

    private void changeExperimentationAutoSolveDelay(int amount) {
        ShadowMantleSettings.experimentationAutoSolveDelayTicks = Math.max(1,
                Math.min(20, ShadowMantleSettings.experimentationAutoSolveDelayTicks + amount));
        ShadowMantleSettings.save();
    }

    private void changeFontScale(float amount) {
        float scale = ShadowMantleSettings.guiFontScale + amount;
        scale = Math.max(0.75f, Math.min(1.40f, scale));
        ShadowMantleSettings.guiFontScale = Math.round(scale * 20.0f) / 20.0f;
        ShadowMantleSettings.save();
    }

    private void browseBackground() {
        if (backgroundPathField == null) {
            Layout layout = layout();
            backgroundPathField = new TextFieldWidget(textRenderer,
                    layout.panelX + 13, layout.panelBottom - 43,
                    Math.max(80, layout.panelWidth - 26), 20,
                    Text.literal("Image file path"));
            backgroundPathField.setPlaceholder(Text.literal("Paste the full image path here..."));
            backgroundPathField.setMaxLength(1024);
            addDrawableChild(backgroundPathField);
        }
        backgroundPathField.setFocused(true);
        backgroundStatus = "Paste an image path, then click Load.";
    }

    private void loadBackgroundFromPath() {
        if (backgroundImportInProgress) {
            backgroundStatus = "Image import is already in progress.";
            return;
        }
        if (backgroundPathField == null || backgroundPathField.getText().isBlank()) {
            backgroundStatus = "Enter the full path to an image file.";
            return;
        }

        Path selected;
        try {
            selected = Path.of(backgroundPathField.getText().trim());
        } catch (RuntimeException error) {
            backgroundStatus = "Invalid image path.";
            return;
        }

        backgroundImportInProgress = true;
        Thread importer = new Thread(() -> importBackground(selected),
                "ShadowMantle-image-import");
        importer.setDaemon(true);
        importer.start();
    }

    private void importBackground(Path source) {
        try {
            if (!Files.isRegularFile(source)) {
                throw new IOException("Selected file does not exist.");
            }
            long fileSize = Files.size(source);
            if (fileSize > 64L * 1024L * 1024L) {
                throw new IOException("Image file is larger than 64 MB.");
            }

            BufferedImage image = ImageIO.read(source.toFile());
            if (image == null) {
                throw new IOException("Unsupported or invalid image format.");
            }
            long pixels = (long) image.getWidth() * image.getHeight();
            if (image.getWidth() <= 0 || image.getHeight() <= 0 || pixels > 32_000_000L) {
                throw new IOException("Image dimensions are too large.");
            }

            Path target = FabricLoader.getInstance().getConfigDir()
                    .resolve("shadowmantle-background.png");
            Files.createDirectories(target.getParent());
            if (!ImageIO.write(image, "png", target.toFile())) {
                throw new IOException("Could not convert the image to PNG.");
            }

            String savedPath = target.toAbsolutePath().normalize().toString();
            client.execute(() -> {
                ShadowMantleSettings.guiBackgroundPath = savedPath;
                ShadowMantleSettings.save();
                SettingsBackground.reload(client);
                backgroundImportInProgress = false;
                backgroundStatus = "Background loaded: " + source.getFileName();
            });
        } catch (Exception error) {
            String message = error.getMessage() == null ? "Unknown image error." : error.getMessage();
            client.execute(() -> {
                backgroundImportInProgress = false;
                backgroundStatus = "Image error: " + message;
            });
        }
    }

    private void clearBackground() {
        SettingsBackground.clear(client);
        ShadowMantleSettings.guiBackgroundPath = "";
        ShadowMantleSettings.save();
        if (backgroundPathField != null) {
            backgroundPathField.setText("");
            backgroundPathField.setFocused(true);
        }
        backgroundStatus = "Background and image path cleared.";
    }

    private void openColorPicker(String key) {
        activeColorKey = key;
        int color = getColor(key);
        float[] hsb = java.awt.Color.RGBtoHSB(
                (color >> 16) & 0xFF,
                (color >> 8) & 0xFF,
                color & 0xFF,
                null);
        pickerHue = hsb[0];
        pickerSaturation = hsb[1];
        pickerBrightness = hsb[2];
    }

    private void applyPickedColor() {
        int color = 0xFF000000 | (java.awt.Color.HSBtoRGB(
                pickerHue, pickerSaturation, pickerBrightness) & 0x00FFFFFF);
        switch (activeColorKey) {
            case "bazaar.sellColor" -> ShadowMantleSettings.bazaarSellColor = color;
            case "bazaar.buyColor" -> ShadowMantleSettings.bazaarBuyColor = color;
            case "dungeon.chests.bestColor" -> ShadowMantleSettings.chestBestColor = color;
            case "dungeon.chests.worstColor" -> ShadowMantleSettings.chestWorstColor = color;
            case "dungeon.mobs.color" -> ShadowMantleSettings.mobGlowColor = color;
            case "dungeon.allies.color" -> ShadowMantleSettings.dungeonAllyGlowColor = color;
            case "dungeon.navigation.path.lineColor" -> ShadowMantleSettings.dungeonPathLineColor = color;
            case "dungeon.navigation.path.jumpColor" -> ShadowMantleSettings.dungeonPathJumpColor = color;
            case "dungeon.navigation.path.blockColor" -> ShadowMantleSettings.dungeonPathBlockColor = color;
            case "dungeon.threeWeirdos.chestColor" -> ShadowMantleSettings.threeWeirdosChestColor = color;
            case "minimap.markerColor" -> ShadowMantleSettings.minimapMarkerColor = color;
            case "minimap.selfMarkerColor" -> ShadowMantleSettings.minimapSelfMarkerColor = color;
            case "minimap.outlineColor" -> ShadowMantleSettings.minimapOutlineColor = color;
            default -> { }
        }
        ShadowMantleSettings.save();
    }

    private ColorPickerLayout colorPickerLayout() {
        int panelWidth = Math.max(120, Math.min(238, width - 16));
        int panelHeight = Math.max(120, Math.min(220, height - 16));
        int panelX = (width - panelWidth) / 2;
        int panelY = (height - panelHeight) / 2;
        int radius = Math.min(54, Math.max(18, (panelHeight - 112) / 2));
        int centerX = width / 2;
        int wheelY = panelY + 33 + radius;
        int sliderX = panelX + 18;
        int sliderY = wheelY + radius + 25;
        int sliderWidth = Math.max(60, panelWidth - 36);
        int previewY = panelY + panelHeight - 33;
        return new ColorPickerLayout(panelX, panelY, panelWidth, panelHeight,
                centerX, wheelY, radius, sliderX, sliderY, sliderWidth, previewY);
    }

    private void renderColorPicker(DrawContext context) {
        ColorPickerLayout picker = colorPickerLayout();
        context.fill(0, 0, width, height, 0x99000000);
        drawPanel(context, picker.panelX, picker.panelY, picker.panelWidth, picker.panelHeight);
        drawCenteredText(context, "COLOUR PICKER", width / 2,
                picker.panelY + 12, TEXT_PRIMARY, true);

        int radius = picker.radius;
        int pixelStep = switch (animations.effectiveQuality()) {
            case MAXIMUM -> 2;
            case BALANCED -> 3;
            case MINIMAL -> 5;
            case OFF -> 8;
        };
        for (int py = -radius; py <= radius; py += pixelStep) {
            for (int px = -radius; px <= radius; px += pixelStep) {
                float distance = (float) Math.sqrt(px * px + py * py);
                if (distance > radius) continue;
                float saturation = Math.min(1.0f, distance / radius);
                float hue = (float) ((Math.atan2(-py, px) / (Math.PI * 2.0) + 1.0) % 1.0);
                int rgb = java.awt.Color.HSBtoRGB(hue, saturation, pickerBrightness);
                context.fill(picker.centerX + px, picker.wheelY + py,
                        picker.centerX + px + pixelStep, picker.wheelY + py + pixelStep,
                        0xFF000000 | (rgb & 0x00FFFFFF));
            }
        }

        int markerX = picker.centerX + Math.round((float) Math.cos(pickerHue * Math.PI * 2.0)
                * pickerSaturation * radius);
        int markerY = picker.wheelY - Math.round((float) Math.sin(pickerHue * Math.PI * 2.0)
                * pickerSaturation * radius);
        context.fill(markerX - 3, markerY - 3, markerX + 4, markerY + 4, 0xFF101214);
        context.fill(markerX - 2, markerY - 2, markerX + 3, markerY + 3, 0xFFFFFFFF);

        context.fill(picker.sliderX, picker.sliderY,
                picker.sliderX + picker.sliderWidth, picker.sliderY + 10, 0xFF101214);
        for (int i = 0; i < picker.sliderWidth; i++) {
            int rgb = java.awt.Color.HSBtoRGB(pickerHue, pickerSaturation,
                    1.0f - i / (float) Math.max(1, picker.sliderWidth - 1));
            context.fill(picker.sliderX + i, picker.sliderY + 1,
                    picker.sliderX + i + 1, picker.sliderY + 9,
                    0xFF000000 | (rgb & 0x00FFFFFF));
        }
        int brightnessX = picker.sliderX + Math.round(
                (1.0f - pickerBrightness) * (picker.sliderWidth - 1));
        context.fill(brightnessX - 2, picker.sliderY - 2,
                brightnessX + 3, picker.sliderY + 12, 0xFFFFFFFF);

        int preview = 0xFF000000 | (java.awt.Color.HSBtoRGB(
                pickerHue, pickerSaturation, pickerBrightness) & 0x00FFFFFF);
        context.fill(picker.panelX + 18, picker.previewY,
                picker.panelX + 42, picker.previewY + 20, 0xFF08090B);
        context.fill(picker.panelX + 20, picker.previewY + 2,
                picker.panelX + 40, picker.previewY + 18, preview);
        drawText(context, "Brightness", picker.panelX + 48,
                picker.previewY + 5, TEXT_SECONDARY, false);
        drawTextRight(context, Math.round(pickerBrightness * 100) + "%",
                picker.panelX + picker.panelWidth - 16,
                picker.previewY + 5, TEXT_PRIMARY);
    }

    private void updateWheel(double mouseX, double mouseY) {
        ColorPickerLayout picker = colorPickerLayout();
        double dx = mouseX - picker.centerX;
        double dy = picker.wheelY - mouseY;
        double distance = Math.sqrt(dx * dx + dy * dy);
        pickerSaturation = (float) Math.min(1.0, distance / picker.radius);
        pickerHue = (float) ((Math.atan2(dy, dx) / (Math.PI * 2.0) + 1.0) % 1.0);
        applyPickedColor();
    }

    private void updateBrightness(double mouseX) {
        ColorPickerLayout picker = colorPickerLayout();
        pickerBrightness = 1.0f - (float) Math.max(0.0,
                Math.min(1.0, (mouseX - picker.sliderX) / (double) picker.sliderWidth));
        applyPickedColor();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = click.x();
        double mouseY = click.y();

        if (activeColorKey != null) {
            ColorPickerLayout picker = colorPickerLayout();
            double dx = mouseX - picker.centerX;
            double dy = mouseY - picker.wheelY;
            colorPickerDragTarget = 0;

            if (Math.sqrt(dx * dx + dy * dy) <= picker.radius + 3) {
                colorPickerDragTarget = 1;
                updateWheel(mouseX, mouseY);
            } else if (mouseX >= picker.sliderX - 3
                    && mouseX <= picker.sliderX + picker.sliderWidth + 3
                    && mouseY >= picker.sliderY - 4
                    && mouseY <= picker.sliderY + 14) {
                colorPickerDragTarget = 2;
                updateBrightness(mouseX);
            } else if (mouseX < picker.panelX || mouseX > picker.panelX + picker.panelWidth
                    || mouseY < picker.panelY || mouseY > picker.panelY + picker.panelHeight) {
                activeColorKey = null;
            }
            return true;
        }

        if (super.mouseClicked(click, doubled)) return true;

        Layout layout = layout();
        if (layout.compact && mouseY >= layout.categoriesY
                && mouseY <= layout.categoriesY + 22
                && mouseX >= 12 && mouseX <= width - 12) {
            List<String> categories = filteredCategories();
            if (!categories.isEmpty()) {
                int slotWidth = (width - 28) / categories.size();
                int index = (int) ((mouseX - 14) / Math.max(1, slotWidth));
                if (index >= 0 && index < categories.size()) {
                    selectCategory(categories.get(index));
                    return true;
                }
            }
        } else if (!layout.compact && mouseX >= 20 && mouseX <= layout.panelX - 20
                && mouseY >= layout.categoriesY - 4) {
            List<String> categories = filteredCategories();
            int index = (int) ((mouseY - layout.categoriesY) / (double) layout.categorySlotHeight);
            if (index >= 0 && index < categories.size()) {
                selectCategory(categories.get(index));
                return true;
            }
        }

        FunctionTabs tabs = functionTabsLayout(layout);
        int tabY = layout.compact ? layout.functionY : 46;
        int tabHeight = layout.compact ? 23 : 22;
        for (int i = tabs.firstIndex; i < tabs.firstIndex + tabs.visibleCount; i++) {
            int x = tabs.startX + (i - tabs.firstIndex) * (tabs.tabWidth + tabs.gap);
            if (mouseX >= x && mouseX <= x + tabs.tabWidth
                    && mouseY >= tabY && mouseY <= tabY + tabHeight) {
                selectedFunction = i;
                page = 0;
                cachedRowsCategory = null;
                restartPanelTransition();
                return true;
            }
        }

        List<SettingRow> visibleRows = rows();
        int visibleCount = visibleRowCount(layout, visibleRows.size());
        int rowRight = layout.panelX + layout.panelWidth - 12;
        int controlRight = rowRight - 10;
        for (int i = page; i < visibleRows.size() && i < page + visibleCount; i++) {
            SettingRow row = visibleRows.get(i);
            int rowY = layout.firstRowY + (i - page) * layout.rowSpacing;
            int rowBottom = rowY + layout.rowHeight;
            if (mouseX < layout.panelX + 10 || mouseX > rowRight
                    || mouseY < rowY || mouseY > rowBottom) {
                continue;
            }

            int controlWidth = controlWidth(row.type(), layout.compact);
            int controlX = controlRight - controlWidth;
            int direction = click.button() == 1 ? 1 : -1;
            if (row.type() == RowType.TOGGLE) {
                toggle(row.key());
            } else if (row.type() == RowType.COLOR) {
                openColorPicker(row.key());
            } else if (row.type() == RowType.FONT_SIZE) {
                changeFontScale(direction * 0.05f);
            } else if (row.type() == RowType.LINE_WIDTH) {
                changePathLineWidth(direction * 0.01f);
            } else if (row.type() == RowType.PATH_REFRESH) {
                changePathRefreshInterval(direction);
            } else if (row.type() == RowType.FACTORY_DELAY) {
                changeFactoryUpgradeDelay(direction);
            } else if (row.type() == RowType.EXPERIMENTATION_DELAY) {
                changeExperimentationAutoSolveDelay(direction);
            } else if (row.type() == RowType.MINIMAP_OPTION) {
                cycleMinimapOption(row.key(), direction);
            } else if (row.type() == RowType.MINIMAP_VALUE) {
                changeMinimapValue(row.key(), direction);
            } else if (row.type() == RowType.SCORE_MODE) {
                ShadowMantleSettings.dungeonScoreHudUnderMap =
                        !ShadowMantleSettings.dungeonScoreHudUnderMap;
                ShadowMantleSettings.save();
            } else if (row.type() == RowType.SCORE_TRANSPARENCY) {
                scoreTransparencySliderX = controlX + 5;
                scoreTransparencySliderWidth = controlWidth - 10;
                if (mouseX >= scoreTransparencySliderX
                        && mouseX <= scoreTransparencySliderX + scoreTransparencySliderWidth) {
                    draggingScoreTransparency = true;
                    updateScoreTransparencySlider(mouseX);
                }
            } else if (row.type() == RowType.HUD_SETTINGS) {
                client.setScreen(new HudLayoutScreen(this));
            } else if (row.type() == RowType.CONFIG_SHARING) {
                client.setScreen(new ConfigShareScreen(this));
            } else if (row.type() == RowType.ANIMATION_QUALITY) {
                SettingsUiPreferences.cycleQuality(direction);
                animations.configure(SettingsUiPreferences.quality(), SettingsUiPreferences.reduceMotion());
            } else if (row.type() == RowType.REDUCE_MOTION) {
                SettingsUiPreferences.setReduceMotion(!SettingsUiPreferences.reduceMotion());
                animations.configure(SettingsUiPreferences.quality(), SettingsUiPreferences.reduceMotion());
            } else if (row.type() == RowType.BACKGROUND) {
                int browseWidth = layout.compact ? 66 : 72;
                int removeWidth = layout.compact ? 52 : 58;
                int clearX = controlX + browseWidth + 5;
                if (mouseX >= controlX && mouseX < controlX + browseWidth) {
                    if (backgroundPathField == null) browseBackground();
                    else loadBackgroundFromPath();
                } else if (mouseX >= clearX && mouseX <= clearX + removeWidth) {
                    clearBackground();
                }
            }
            return true;
        }

        return false;
    }

    private void selectCategory(String selected) {
        if (category.equals(selected)) return;
        category = selected;
        selectedFunction = 0;
        page = 0;
        cachedRowsCategory = null;
        restartPanelTransition();
        if (backgroundPathField != null) {
            backgroundPathField.visible = "GUI".equals(selected);
            if (!backgroundPathField.visible) backgroundPathField.setFocused(false);
        }
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (draggingScoreTransparency) {
            updateScoreTransparencySlider(click.x());
            return true;
        }
        if (activeColorKey != null) {
            if (colorPickerDragTarget == 1) {
                updateWheel(click.x(), click.y());
            } else if (colorPickerDragTarget == 2) {
                updateBrightness(click.x());
            }
            return true;
        }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (draggingScoreTransparency) {
            draggingScoreTransparency = false;
            ShadowMantleSettings.save();
            return true;
        }
        if (activeColorKey != null) {
            colorPickerDragTarget = 0;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY,
                                 double horizontalAmount, double verticalAmount) {
        if (activeColorKey != null) return true;
        Layout layout = layout();

        if (layout.compact && mouseY >= layout.categoriesY - 2
                && mouseY <= layout.categoriesY + 25) {
            List<String> categories = filteredCategories();
            int current = categories.indexOf(category);
            if (!categories.isEmpty()) {
                int next = Math.max(0, Math.min(categories.size() - 1,
                        current - (int) Math.signum(verticalAmount)));
                if (next != current) selectCategory(categories.get(next));
            }
            return true;
        }

        int functionTop = layout.compact ? layout.functionY - 2 : 42;
        if (mouseY >= functionTop && mouseY <= functionTop + 32
                && mouseX >= (layout.compact ? 10 : layout.panelX)) {
            String[] functions = currentFunctions();
            double amount = horizontalAmount != 0 ? horizontalAmount : verticalAmount;
            int nextFunction = Math.max(0, Math.min(functions.length - 1,
                    selectedFunction - (int) Math.signum(amount)));
            if (nextFunction != selectedFunction) {
                selectedFunction = nextFunction;
                page = 0;
                cachedRowsCategory = null;
                restartPanelTransition();
            }
            return true;
        }

        if (!layout.compact && mouseX < layout.panelX - 8) {
            List<String> categories = filteredCategories();
            int current = categories.indexOf(category);
            if (!categories.isEmpty()) {
                int next = Math.max(0, Math.min(categories.size() - 1,
                        current - (int) Math.signum(verticalAmount)));
                if (next != current) selectCategory(categories.get(next));
            }
            return true;
        }

        if (mouseX >= layout.panelX && mouseX <= layout.panelX + layout.panelWidth
                && mouseY >= layout.firstRowY && mouseY <= layout.panelBottom - 22) {
            List<SettingRow> visibleRows = rows();
            int visibleCount = visibleRowCount(layout, visibleRows.size());
            int maxPage = Math.max(0, visibleRows.size() - visibleCount);
            int wheelSteps = verticalAmount == 0.0 ? 0
                    : Math.max(1, (int) Math.ceil(Math.abs(verticalAmount)));
            if (wheelSteps > 0) {
                page = Math.max(0, Math.min(maxPage,
                        page - (int) Math.signum(verticalAmount) * wheelSteps));
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private void drawText(DrawContext context, String value, int x, int y,
                          int color, boolean shadow) {
        float scale = ShadowMantleSettings.guiFontScale;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(x, y);
        context.getMatrices().scale(scale, scale);
        if (shadow) context.drawTextWithShadow(textRenderer, Text.literal(value), 0, 0, color);
        else context.drawText(textRenderer, Text.literal(value), 0, 0, color, false);
        context.getMatrices().popMatrix();
    }

    private void drawTextRight(DrawContext context, String value, int right, int y, int color) {
        int x = right - Math.round(textRenderer.getWidth(value) * ShadowMantleSettings.guiFontScale);
        drawText(context, value, x, y, color, true);
    }

    private void drawCenteredText(DrawContext context, String value, int centerX, int y,
                                  int color, boolean shadow) {
        int x = centerX - Math.round(textRenderer.getWidth(value)
                * ShadowMantleSettings.guiFontScale / 2.0f);
        drawText(context, value, x, y, color, shadow);
    }

    private void drawTextFitted(DrawContext context, String value, int x, int y,
                                int maxWidth, int color, boolean shadow) {
        if (maxWidth <= 0) return;
        float scale = ShadowMantleSettings.guiFontScale;
        int available = Math.max(1, (int) (maxWidth / scale));
        String fitted = value;
        if (textRenderer.getWidth(fitted) > available) {
            String suffix = "...";
            int end = fitted.length();
            while (end > 0 && textRenderer.getWidth(fitted.substring(0, end) + suffix) > available) {
                end--;
            }
            fitted = end > 0 ? fitted.substring(0, end) + suffix : "";
        }
        if (!fitted.isEmpty()) drawText(context, fitted, x, y, color, shadow);
    }

    @Override
    public void close() {
        animations.clear();
        SettingsBackground.clear(client);
        client.setScreen(parent);
    }



    private record FunctionTabs(int startX, int gap, int tabWidth,
                                int firstIndex, int visibleCount) {}

    private record Layout(
            boolean compact,
            int searchX, int searchY, int searchWidth,
            int categoriesY, int categorySlotHeight,
            int functionY, int functionHeight,
            int panelX, int panelY, int panelWidth, int panelBottom,
            int firstRowY, int rowHeight, int rowSpacing
    ) {}

    private record ColorPickerLayout(
            int panelX, int panelY, int panelWidth, int panelHeight,
            int centerX, int wheelY, int radius,
            int sliderX, int sliderY, int sliderWidth, int previewY
    ) {}
}

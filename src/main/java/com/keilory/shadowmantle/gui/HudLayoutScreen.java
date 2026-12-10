package com.keilory.shadowmantle.gui;

import com.keilory.shadowmantle.config.ShadowMantleSettings;
import com.keilory.shadowmantle.core.render.HudLayoutEditorState;
import com.keilory.shadowmantle.core.render.HudLayoutEditorState.HitRect;
import com.keilory.shadowmantle.core.render.HudLayoutEditorState.RenderedElement;
import com.keilory.shadowmantle.core.render.HudLayoutEditorState.Point;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Edits the live Minecraft HUD and replays previously captured real elements when requested. */
public final class HudLayoutScreen extends Screen {
    private static final int GOLD = 0xFF9A8BFF;
    private static final int MUTED = 0xFFAEB9CC;
    private static final int BORDER = 0xFF2B3243;
    private static final int GRID_STEP = 8;

    private static final List<HudElement> ELEMENTS = List.of(
            new HudElement("dungeon_map", "Minimap"),
            new HudElement("dungeon_score", "Dungeon score badge (floating mode)"),
            new HudElement("chest_overlay", "Dungeon chest overlay"),
            new HudElement("vanilla_hotbar", "Hotbar"),
            new HudElement("vanilla_experience", "Experience bar"),
            new HudElement("vanilla_experience_level", "Experience level"),
            new HudElement("vanilla_status", "Health / armor / hunger"),
            new HudElement("vanilla_mount", "Mount health"),
            new HudElement("vanilla_boss_bars", "Boss bars"),
            new HudElement("vanilla_effects", "Status effects"),
            new HudElement("vanilla_subtitles", "Subtitles"),
            new HudElement("vanilla_autosave", "Autosave indicator"),
            new HudElement("vanilla_crosshair", "Crosshair"),
            new HudElement("vanilla_scoreboard", "Scoreboard"),
            new HudElement("vanilla_player_list", "Player list"),
            new HudElement("vanilla_chat", "Chat"),
            new HudElement("vanilla_held_item", "Held item name"),
            new HudElement("vanilla_actionbar", "Action bar"),
            new HudElement("vanilla_titles", "Titles"),
            new HudElement("vanilla_demo_timer", "Demo timer"),
            new HudElement("vanilla_debug", "Debug HUD")
    );

    private static boolean renderingLiveHud;

    private final Screen parent;
    private int selectedIndex = -1;
    private String draggingId;
    private double dragStartMouseX;
    private double dragStartMouseY;
    private int dragStartOffsetX;
    private int dragStartOffsetY;
    private boolean dirty;
    private boolean editorChromeVisible = true;

    public HudLayoutScreen(Screen parent) {
        super(Text.literal("HUD Settings"));
        this.parent = parent;
        HudLayoutEditorState.setEditorActive(true);
        HudLayoutEditorState.setPreviewEnabled(true);
    }

    /** Used by the InGameHud mixin to allow exactly one live HUD render in this screen. */
    public static boolean isRenderingLiveHud() {
        return renderingLiveHud;
    }

    private String selectedId() {
        return selectedIndex < 0 || selectedIndex >= ELEMENTS.size()
                ? null : ELEMENTS.get(selectedIndex).id;
    }

    private HudElement selected() {
        return selectedIndex < 0 || selectedIndex >= ELEMENTS.size()
                ? null : ELEMENTS.get(selectedIndex);
    }

    private void select(String id) {
        for (int i = 0; i < ELEMENTS.size(); i++) {
            if (ELEMENTS.get(i).id.equals(id)) {
                selectedIndex = i;
                return;
            }
        }
        selectedIndex = -1;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (client != null && client.world != null && client.player != null) {
            // InGameHudLayoutMixin brackets this call with beginFrame/endFrame.
            // Every captured operation is the same one Minecraft draws in gameplay.
            renderingLiveHud = true;
            try {
                client.inGameHud.render(context, client.getRenderTickCounter());
            } finally {
                renderingLiveHud = false;
            }
            HudLayoutEditorState.replayInactive(context);

            if (ShadowMantleSettings.hudEditorGridEnabled) drawGrid(context);
            RenderedElement hovered = HudLayoutEditorState.hitTest(mouseX, mouseY);
            if (hovered != null) drawOuterOutline(context, hovered, 0xFF7EDCFF);
            RenderedElement selected = selectedRenderedElement();
            if (selected != null) drawHitBoxes(context, selected, GOLD);
        } else {
            HudLayoutEditorState.beginFrame();
            HudLayoutEditorState.endFrame();
            context.fill(0, 0, width, height, 0xE5090C11);
            drawCenteredText(context, "Enter a world to edit the live HUD",
                    width / 2, height / 2 - 5, 0xFFFFFFFF);
            drawCenteredText(context, "No placeholder elements are shown",
                    width / 2, height / 2 + 10, MUTED);
        }

        if (editorChromeVisible) renderEditorChrome(context);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private RenderedElement selectedRenderedElement() {
        String id = selectedId();
        if (id == null) return null;
        List<RenderedElement> rendered = HudLayoutEditorState.renderedElements();
        for (int i = rendered.size() - 1; i >= 0; i--) {
            RenderedElement element = rendered.get(i);
            if (element.id().equals(id)) return element;
        }
        return null;
    }

    private void drawGrid(DrawContext context) {
        for (int x = 0; x <= width; x += GRID_STEP) {
            int color = x % 32 == 0 ? 0x355E7B8D : 0x185E7B8D;
            context.fill(x, 0, x + 1, height, color);
        }
        for (int y = 0; y <= height; y += GRID_STEP) {
            int color = y % 32 == 0 ? 0x355E7B8D : 0x185E7B8D;
            context.fill(0, y, width, y + 1, color);
        }
    }

    /** Shows the actual draw-operation hit regions (text widths, icons, textures, bars). */
    private void drawHitBoxes(DrawContext context, RenderedElement element, int color) {
        for (HitRect rect : element.hitRects()) {
            drawRectOutline(context, (int) Math.floor(rect.minX()),
                    (int) Math.floor(rect.minY()),
                    (int) Math.ceil(rect.maxX()), (int) Math.ceil(rect.maxY()), color);
        }
    }

    private void drawOuterOutline(DrawContext context, RenderedElement element, int color) {
        drawRectOutline(context, (int) Math.floor(element.minX()),
                (int) Math.floor(element.minY()),
                (int) Math.ceil(element.maxX()), (int) Math.ceil(element.maxY()), color);
    }

    private void drawRectOutline(DrawContext context, int x1, int y1,
                                 int x2, int y2, int color) {
        if (x2 <= x1 || y2 <= y1) return;
        context.fill(x1, y1, x2, y1 + 1, color);
        context.fill(x1, y2 - 1, x2, y2, color);
        context.fill(x1, y1, x1 + 1, y2, color);
        context.fill(x2 - 1, y1, x2, y2, color);
    }

    private void renderEditorChrome(DrawContext context) {
        drawText(context, "LIVE HUD EDITOR", 16, 14, 0xFFFFFFFF, true);
        String instructions = "Drag real content · Right click: rotate · TAB: cycle · P: preview · F1: hide UI";
        drawText(context, textRenderer.trimToWidth(instructions,
                Math.max(1, width - 32)), 16, 28, MUTED, false);
        drawTextRight(context, monitorDimensionsLabel(), width - 16, 14, 0xFFB8C4CC);

        String selectedText;
        String id = selectedId();
        if (id == null) {
            selectedText = "Click an actual HUD element or press TAB to cycle through elements.";
        } else {
            HudElement element = selected();
            selectedText = element.label
                    + "  ·  X " + ShadowMantleSettings.hudOffsetX(id)
                    + "  Y " + ShadowMantleSettings.hudOffsetY(id)
                    + "  R " + ShadowMantleSettings.hudRotation(id) + "°";
            if (!ShadowMantleSettings.hudElementVisible(id)) selectedText += "  ·  disabled";
            if (selectedRenderedElement() == null) {
                selectedText += "  ·  no captured appearance yet";
            } else if (HudLayoutEditorState.previewEnabled()) {
                selectedText += "  ·  preview may show last captured frame";
            }
        }
        drawText(context, textRenderer.trimToWidth(selectedText,
                Math.max(1, width - 32)), 16, height - 51, GOLD, true);
        renderToolbar(context);
    }

    private String monitorDimensionsLabel() {
        if (client == null || client.getWindow() == null) {
            return width + " × " + height + " HUD GUI px";
        }
        var window = client.getWindow();
        return window.getWidth() + " × " + window.getHeight()
                + " physical px  ·  " + width + " × " + height + " HUD GUI px";
    }

    private ToolbarLayout toolbarLayout() {
        boolean compact = width < 560;
        int[] preferred = compact
                ? new int[] {48, 58, 60, 54, 48, 48}
                : new int[] {72, 88, 98, 84, 72, 76};
        String id = selectedId();
        String[] labels = compact
                ? new String[] {
                    ShadowMantleSettings.hudEditorGridEnabled ? "Grid ON" : "Grid OFF",
                    HudLayoutEditorState.previewEnabled() ? "Preview ON" : "Preview OFF",
                    id == null ? "Show" : ShadowMantleSettings.hudElementVisible(id) ? "Hide" : "Show",
                    "Rotate", "Reset", "Done"
                }
                : new String[] {
                    ShadowMantleSettings.hudEditorGridEnabled ? "Grid: ON" : "Grid: OFF",
                    HudLayoutEditorState.previewEnabled() ? "Preview: ON" : "Preview: OFF",
                    id == null ? "Show / hide" : ShadowMantleSettings.hudElementVisible(id) ? "Hide" : "Show",
                    "Rotate 90°", "Reset", "Done"
                };

        int gap = compact ? 3 : 6;
        int preferredTotal = 0;
        for (int value : preferred) preferredTotal += value;
        int available = Math.max(6, width - 20 - gap * (preferred.length - 1));
        float factor = Math.min(1.0f, available / (float) preferredTotal);
        int[] widths = new int[preferred.length];
        int total = 0;
        for (int i = 0; i < widths.length; i++) {
            widths[i] = Math.max(1, Math.round(preferred[i] * factor));
            total += widths[i];
        }
        widths[widths.length - 1] = Math.max(1,
                widths[widths.length - 1] + Math.min(available, preferredTotal) - total);

        int used = gap * (widths.length - 1);
        for (int value : widths) used += value;
        return new ToolbarLayout(Math.max(4, (width - used) / 2),
                Math.max(0, height - 34), compact ? 22 : 25,
                gap, widths, labels);
    }

    private int toolbarButtonX(ToolbarLayout layout, int index) {
        int x = layout.x;
        for (int i = 0; i < index; i++) x += layout.widths[i] + layout.gap;
        return x;
    }

    private void renderToolbar(DrawContext context) {
        ToolbarLayout layout = toolbarLayout();
        String id = selectedId();
        for (int i = 0; i < layout.widths.length; i++) {
            boolean emphasized = switch (i) {
                case 0 -> ShadowMantleSettings.hudEditorGridEnabled;
                case 1 -> HudLayoutEditorState.previewEnabled();
                case 2 -> id != null && !ShadowMantleSettings.hudElementVisible(id);
                case 5 -> true;
                default -> false;
            };
            drawButton(context, toolbarButtonX(layout, i), layout.y,
                    layout.widths[i], layout.height, layout.labels[i], emphasized);
        }
    }

    private void drawButton(DrawContext context, int x, int y, int w, int h,
                            String label, boolean emphasized) {
        context.fill(x, y, x + w, y + h, emphasized ? GOLD : BORDER);
        context.fill(x + 1, y + 1, x + w - 1, y + h - 1,
                emphasized ? 0xFF454035 : 0xFF292D32);
        String fitted = textRenderer.trimToWidth(label, Math.max(1, w - 8));
        int textX = x + (w - textRenderer.getWidth(fitted)) / 2;
        drawText(context, fitted, textX, y + Math.max(2, (h - 8) / 2),
                0xFFFFFFFF, true);
    }

    private void drawText(DrawContext context, String value, int x, int y,
                          int color, boolean shadow) {
        if (shadow) context.drawTextWithShadow(textRenderer, Text.literal(value), x, y, color);
        else context.drawText(textRenderer, Text.literal(value), x, y, color, false);
    }

    private void drawTextRight(DrawContext context, String value, int right, int y, int color) {
        drawText(context, value, right - textRenderer.getWidth(value), y, color, true);
    }

    private void drawCenteredText(DrawContext context, String value,
                                  int centerX, int y, int color) {
        drawText(context, value, centerX - textRenderer.getWidth(value) / 2, y, color, true);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0 && click.button() != 1) return false;
        double mouseX = click.x();
        double mouseY = click.y();

        if (editorChromeVisible) {
            ToolbarLayout layout = toolbarLayout();
            if (mouseY >= layout.y && mouseY <= layout.y + layout.height) {
                for (int i = 0; i < layout.widths.length; i++) {
                    int buttonX = toolbarButtonX(layout, i);
                    if (mouseX < buttonX || mouseX > buttonX + layout.widths[i]) continue;
                    String id = selectedId();
                    switch (i) {
                        case 0 -> {
                            ShadowMantleSettings.hudEditorGridEnabled =
                                    !ShadowMantleSettings.hudEditorGridEnabled;
                            ShadowMantleSettings.save();
                        }
                        case 1 -> HudLayoutEditorState.setPreviewEnabled(
                                !HudLayoutEditorState.previewEnabled());
                        case 2 -> {
                            if (id != null) {
                                ShadowMantleSettings.setHudElementVisible(id,
                                        !ShadowMantleSettings.hudElementVisible(id));
                                ShadowMantleSettings.save();
                            }
                        }
                        case 3 -> rotateSelected();
                        case 4 -> resetSelected();
                        case 5 -> {
                            ShadowMantleSettings.save();
                            client.setScreen(parent);
                        }
                        default -> { }
                    }
                    return true;
                }
            }
        }

        RenderedElement target = HudLayoutEditorState.hitTest(mouseX, mouseY);
        if (target == null) {
            if (click.button() == 0) selectedIndex = -1;
            return true;
        }

        select(target.id());
        if (click.button() == 1) rotateSelected();
        else beginDrag(target.id(), mouseX, mouseY);
        return true;
    }

    private void beginDrag(String id, double mouseX, double mouseY) {
        draggingId = id;
        dragStartMouseX = mouseX;
        dragStartMouseY = mouseY;
        dragStartOffsetX = ShadowMantleSettings.hudOffsetX(id);
        dragStartOffsetY = ShadowMantleSettings.hudOffsetY(id);
        dirty = false;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (draggingId == null || click.button() != 0) {
            return super.mouseDragged(click, deltaX, deltaY);
        }

        int dx = (int) Math.round(click.x() - dragStartMouseX);
        int dy = (int) Math.round(click.y() - dragStartMouseY);
        if (ShadowMantleSettings.hudEditorGridEnabled) {
            dx = snapToGrid(dx);
            dy = snapToGrid(dy);
        }

        ShadowMantleSettings.setHudOffset(draggingId,
                dragStartOffsetX + dx, dragStartOffsetY + dy);
        dirty = true;
        return true;
    }

    private int snapToGrid(int value) {
        return Math.round(value / (float) GRID_STEP) * GRID_STEP;
    }

    private void rotateSelected() {
        String id = selectedId();
        if (id != null) ShadowMantleSettings.rotateHudElement(id);
    }

    private void resetSelected() {
        String id = selectedId();
        if (id != null) {
            ShadowMantleSettings.resetHudElement(id);
            dirty = false;
        }
    }

    private void selectNext() {
        selectedIndex = (selectedIndex + 1) % ELEMENTS.size();
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (draggingId != null) {
            if (dirty) ShadowMantleSettings.save();
            draggingId = null;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (key == GLFW.GLFW_KEY_F1) {
            editorChromeVisible = !editorChromeVisible;
            draggingId = null;
            return true;
        }
        if (key == GLFW.GLFW_KEY_TAB) {
            selectNext();
            return true;
        }
        if (key == GLFW.GLFW_KEY_G) {
            ShadowMantleSettings.hudEditorGridEnabled =
                    !ShadowMantleSettings.hudEditorGridEnabled;
            ShadowMantleSettings.save();
            return true;
        }
        if (key == GLFW.GLFW_KEY_P) {
            HudLayoutEditorState.setPreviewEnabled(
                    !HudLayoutEditorState.previewEnabled());
            return true;
        }
        if (key == GLFW.GLFW_KEY_R) {
            rotateSelected();
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) {
            resetSelected();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        ShadowMantleSettings.save();
        client.setScreen(parent);
    }

    @Override
    public void removed() {
        if (dirty) ShadowMantleSettings.save();
        HudLayoutEditorState.setEditorActive(false);
        super.removed();
    }

    private record HudElement(String id, String label) {}
    private record ToolbarLayout(int x, int y, int height, int gap,
                                 int[] widths, String[] labels) {}
}

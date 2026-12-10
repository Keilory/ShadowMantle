package com.keilory.shadowmantle.gui;

import com.keilory.shadowmantle.config.ShadowMantleSettings;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/** Screen for exporting and importing portable configuration share codes. */
public final class ConfigShareScreen extends Screen {
    private static final int PANEL = 0xF5101521;
    private static final int BORDER = 0xFF2B3243;
    private static final int GOLD = 0xFF9A8BFF;
    private static final int TEXT = 0xFFF2F4FA;
    private static final int MUTED = 0xFFAEB9CC;
    private static final int SUCCESS = 0xFF65E6A3;
    private static final int ERROR = 0xFFFF7777;

    private final Screen parent;
    private TextFieldWidget codeField;
    private String status = "Export copies a share code. Import replaces the current settings.";
    private boolean statusIsError;

    public ConfigShareScreen(Screen parent) {
        super(Text.literal("Config Sharing"));
        this.parent = parent;
    }

    private int panelWidth() {
        return Math.min(660, Math.max(280, width - 16));
    }

    private int panelX() {
        return (width - panelWidth()) / 2;
    }

    private int fieldY() {
        return 103;
    }

    @Override
    protected void init() {
        int x = panelX();
        codeField = new TextFieldWidget(textRenderer, x + 14, fieldY(),
                panelWidth() - 28, 22, Text.literal("Configuration share code"));
        codeField.setPlaceholder(Text.literal("Paste the compact SM2 code (or legacy SMCFG1) here..."));
        codeField.setMaxLength(131_072);
        addDrawableChild(codeField);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xAA070A0F);

        int x = panelX();
        int w = panelWidth();
        int top = 14;
        int bottom = height - 14;
        Ui.drawRounded(context, x, top, w, bottom - top, 12, BORDER);
        Ui.drawRounded(context, x + 1, top + 1, w - 2, bottom - top - 2, 11, PANEL);

        drawText(context, "CONFIG SHARING", x + 16, 25, TEXT, true);
        drawText(context, "Export creates a portable code and copies it to the clipboard.",
                x + 16, 51, MUTED);
        drawText(context, "Send the entire code to another player; paste it here to import.",
                x + 16, 66, MUTED);
        drawText(context, "Compact checked profile. Local background image paths are not shared.",
                x + 16, 81, MUTED);

        super.render(context, mouseX, mouseY, delta);

        int buttonY = buttonTop();
        if (width < 600) {
            drawButton(context, x + 12, buttonY, 136, 24, "Export + Copy", true, mouseX, mouseY);
            drawButton(context, x + 156, buttonY, w - 168, 24, "Paste", false, mouseX, mouseY);
            drawButton(context, x + 12, buttonY + 30, 136, 24, "Import", true, mouseX, mouseY);
            drawButton(context, x + 156, buttonY + 30, w - 168, 24, "Back", false, mouseX, mouseY);
        } else {
            drawButton(context, x + 12, buttonY, 150, 24, "Export + Copy", true, mouseX, mouseY);
            drawButton(context, x + 170, buttonY, 120, 24, "Paste", false, mouseX, mouseY);
            drawButton(context, x + 298, buttonY, 126, 24, "Import", true, mouseX, mouseY);
            drawButton(context, x + w - 118, buttonY, 106, 24, "Back", false, mouseX, mouseY);
        }

        if (!status.isBlank()) {
            int statusY = height - (width < 600 ? 27 : 24);
            String fitted = textRenderer.trimToWidth(status, w - 28);
            drawText(context, fitted, x + 14, statusY,
                    statusIsError ? ERROR : SUCCESS, false);
        }
    }

    private int buttonTop() {
        return height - (width < 600 ? 91 : 55);
    }

    private void drawText(DrawContext context, String value, int x, int y, int color) {
        context.drawText(textRenderer, Text.literal(value), x, y, color, false);
    }

    private void drawText(DrawContext context, String value, int x, int y,
                          int color, boolean shadow) {
        if (shadow) context.drawTextWithShadow(textRenderer, Text.literal(value), x, y, color);
        else context.drawText(textRenderer, Text.literal(value), x, y, color, false);
    }

    private void drawButton(DrawContext context, int x, int y, int w, int h,
                            String label, boolean emphasized, int mouseX, int mouseY) {
        boolean hovered = mouseX >= x && mouseX <= x + w
                && mouseY >= y && mouseY <= y + h;
        int fill = hovered ? 0xFF2A3548 : 0xFF1D2635;
        Ui.drawRounded(context, x, y, w, h, 7, emphasized ? 0xFF302B52 : fill);
        if (emphasized) context.fill(x + 8, y + h - 2, x + w - 8, y + h - 1, GOLD);
        int textX = x + (w - textRenderer.getWidth(label)) / 2;
        context.drawTextWithShadow(textRenderer, Text.literal(label), textX, y + 8, TEXT);
    }

    private boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        if (click.button() != 0) return false;

        int x = panelX();
        int w = panelWidth();
        int y = buttonTop();
        if (width < 600) {
            if (inside(click.x(), click.y(), x + 12, y, 136, 24)) {
                exportAndCopy();
                return true;
            }
            if (inside(click.x(), click.y(), x + 156, y, w - 168, 24)) {
                pasteFromClipboard();
                return true;
            }
            if (inside(click.x(), click.y(), x + 12, y + 30, 136, 24)) {
                importCode();
                return true;
            }
            if (inside(click.x(), click.y(), x + 156, y + 30, w - 168, 24)) {
                close();
                return true;
            }
        } else {
            if (inside(click.x(), click.y(), x + 12, y, 150, 24)) {
                exportAndCopy();
                return true;
            }
            if (inside(click.x(), click.y(), x + 170, y, 120, 24)) {
                pasteFromClipboard();
                return true;
            }
            if (inside(click.x(), click.y(), x + 298, y, 126, 24)) {
                importCode();
                return true;
            }
            if (inside(click.x(), click.y(), x + w - 118, y, 106, 24)) {
                close();
                return true;
            }
        }
        return false;
    }

    private void exportAndCopy() {
        try {
            String code = ShadowMantleSettings.createShareCode();
            codeField.setText(code);
            client.keyboard.setClipboard(code);
            status = "Share code copied. Send the complete code to the other player.";
            statusIsError = false;
        } catch (RuntimeException error) {
            status = "Export failed: " + safeMessage(error);
            statusIsError = true;
        }
    }

    private void pasteFromClipboard() {
        String clipboard = client.keyboard.getClipboard();
        if (clipboard == null || clipboard.isBlank()) {
            status = "Clipboard is empty.";
            statusIsError = true;
            return;
        }
        codeField.setText(clipboard.trim());
        codeField.setFocused(true);
        status = "Code pasted. Press Import to apply it.";
        statusIsError = false;
    }

    private void importCode() {
        try {
            ShadowMantleSettings.importShareCode(codeField.getText());
            SettingsBackground.reload(client);
            status = "Configuration imported and saved.";
            statusIsError = false;
        } catch (Exception error) {
            status = "Import failed: " + safeMessage(error);
            statusIsError = true;
        }
    }

    private String safeMessage(Exception error) {
        return error.getMessage() == null ? "Unknown error." : error.getMessage();
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}

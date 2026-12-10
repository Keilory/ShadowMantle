package com.keilory.shadowmantle.account;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.io.IOException;

public final class NicknameScreen extends Screen {
    private final Screen parent;
    private TextFieldWidget nicknameField;
    private String error = "";

    public NicknameScreen(Screen parent) {
        super(Text.literal("Изменение ника"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int center = width / 2;
        nicknameField = new TextFieldWidget(textRenderer, center - 100, height / 2 - 12, 200, 20, Text.literal("Никнейм"));
        nicknameField.setMaxLength(16);
        nicknameField.setText(NicknameManager.currentNickname(client));
        nicknameField.setPlaceholder(Text.literal("Введите ник"));
        addDrawableChild(nicknameField);

        addDrawableChild(ButtonWidget.builder(Text.literal("Сохранить"), button -> save())
                .dimensions(center - 100, height / 2 + 18, 98, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Отмена"), button -> client.setScreen(parent))
                .dimensions(center + 2, height / 2 + 18, 98, 20).build());
        setInitialFocus(nicknameField);
    }

    private void save() {
        String nickname = nicknameField.getText().trim();
        if (!NicknameManager.isValid(nickname)) {
            error = "Используйте 1-16 символов: A-Z, 0-9 и _";
            return;
        }
        try {
            NicknameManager.saveAndApply(client, nickname);
            client.setScreen(parent);
        } catch (IOException exception) {
            error = "Не удалось сохранить ник";
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xC0101010);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 48, 0xFFFFFFFF);
        super.render(context, mouseX, mouseY, delta);
        if (!error.isEmpty()) context.drawCenteredTextWithShadow(textRenderer, error, width / 2, height / 2 + 48, 0xFFFF6666);
        context.drawCenteredTextWithShadow(textRenderer,
                "Ник применяется для входа на offline-mode серверы", width / 2, height / 2 + 62, 0xFFAAAAAA);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}

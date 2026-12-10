package com.keilory.shadowmantle.mixin;

import com.keilory.shadowmantle.account.NicknameScreen;
import com.keilory.shadowmantle.gui.SettingsScreen;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenNicknameMixin extends Screen {
    @Unique
    private ButtonWidget shadowmantle$nicknameButton;
    @Unique
    private ButtonWidget shadowmantle$settingsButton;

    protected TitleScreenNicknameMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void shadowmantle$addButtons(CallbackInfo ci) {
        ScreenAccessor accessor = (ScreenAccessor) (Object) this;
        shadowmantle$nicknameButton = ButtonWidget.builder(Text.empty(),
                        button -> client.setScreen(new NicknameScreen((Screen) (Object) this)))
                .dimensions(width - 30, 8, 22, 22)
                .tooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.literal("Изменить ник")))
                .build();
        shadowmantle$settingsButton = ButtonWidget.builder(Text.empty(),
                        button -> client.setScreen(new SettingsScreen((Screen) (Object) this)))
                .dimensions(width - 56, 8, 22, 22)
                .tooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.literal("Настройки ShadowMantle")))
                .build();

        // Register both buttons as regular title-screen widgets. Minecraft's
        // own fadeWidgets animation then updates their alpha with the other buttons.
        accessor.fakePixel$addDrawableChild(shadowmantle$nicknameButton);
        accessor.fakePixel$addDrawableChild(shadowmantle$settingsButton);
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void shadowmantle$drawButtonIcons(
            DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        Identifier skin = Identifier.ofVanilla("textures/entity/player/wide/steve.png");
        int nicknameX = width - 27;
        int nicknameY = 11;
        float nicknameAlpha = shadowmantle$widgetAlpha(shadowmantle$nicknameButton);
        int skinTint = shadowmantle$withAlpha(0xFFFFFFFF, nicknameAlpha);

        context.drawTexture(RenderPipelines.GUI_TEXTURED, skin,
                nicknameX, nicknameY, 8.0F, 8.0F, 16, 16, 8, 8, 64, 64, skinTint);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, skin,
                nicknameX, nicknameY, 40.0F, 8.0F, 16, 16, 8, 8, 64, 64, skinTint);

        shadowmantle$drawGear(context, width - 45, 19,
                shadowmantle$widgetAlpha(shadowmantle$settingsButton));
    }

    @Unique
    private float shadowmantle$widgetAlpha(ButtonWidget button) {
        if (button == null) return 0.0F;
        return ((ClickableWidgetAccessor) (Object) button).shadowmantle$getAlpha();
    }

    @Unique
    private int shadowmantle$withAlpha(int color, float alpha) {
        float clampedAlpha = Math.max(0.0F, Math.min(1.0F, alpha));
        int originalAlpha = color >>> 24;
        int adjustedAlpha = Math.round(originalAlpha * clampedAlpha);
        return (color & 0x00FFFFFF) | (adjustedAlpha << 24);
    }

    @Unique
    private void shadowmantle$drawGear(DrawContext context, int centerX, int centerY, float alpha) {
        int color = shadowmantle$withAlpha(0xFFFFFFFF, alpha);
        int centerColor = shadowmantle$withAlpha(0xFF202020, alpha);
        context.fill(centerX - 2, centerY - 8, centerX + 2, centerY - 4, color);
        context.fill(centerX - 2, centerY + 4, centerX + 2, centerY + 8, color);
        context.fill(centerX - 8, centerY - 2, centerX - 4, centerY + 2, color);
        context.fill(centerX + 4, centerY - 2, centerX + 8, centerY + 2, color);
        context.fill(centerX - 6, centerY - 6, centerX - 3, centerY - 3, color);
        context.fill(centerX + 3, centerY - 6, centerX + 6, centerY - 3, color);
        context.fill(centerX - 6, centerY + 3, centerX - 3, centerY + 6, color);
        context.fill(centerX + 3, centerY + 3, centerX + 6, centerY + 6, color);
        context.fill(centerX - 5, centerY - 5, centerX + 5, centerY + 5, color);
        context.fill(centerX - 2, centerY - 2, centerX + 2, centerY + 2, centerColor);
    }
}

package com.keilory.shadowmantle.mixin;

import com.keilory.shadowmantle.gui.SettingsScreen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameMenuScreen.class)
public abstract class PauseScreenSettingsMixin extends Screen {
    protected PauseScreenSettingsMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void shadowmantle$addSettingsButton(CallbackInfo ci) {
        ((ScreenAccessor) (Object) this).fakePixel$addDrawableChild(
                ButtonWidget.builder(Text.empty(),
                                button -> client.setScreen(new SettingsScreen((Screen) (Object) this)))
                        .dimensions(width - 30, 8, 22, 22)
                        .tooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.literal("Настройки ShadowMantle")))
                        .build());
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void shadowmantle$drawSettingsIcon(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        int centerX = width - 19;
        int centerY = 19;
        int color = 0xFFFFFFFF;
        context.fill(centerX - 2, centerY - 8, centerX + 2, centerY - 4, color);
        context.fill(centerX - 2, centerY + 4, centerX + 2, centerY + 8, color);
        context.fill(centerX - 8, centerY - 2, centerX - 4, centerY + 2, color);
        context.fill(centerX + 4, centerY - 2, centerX + 8, centerY + 2, color);
        context.fill(centerX - 6, centerY - 6, centerX - 3, centerY - 3, color);
        context.fill(centerX + 3, centerY - 6, centerX + 6, centerY - 3, color);
        context.fill(centerX - 6, centerY + 3, centerX - 3, centerY + 6, color);
        context.fill(centerX + 3, centerY + 3, centerX + 6, centerY + 6, color);
        context.fill(centerX - 5, centerY - 5, centerX + 5, centerY + 5, color);
        context.fill(centerX - 2, centerY - 2, centerX + 2, centerY + 2, 0xFF202020);
    }
}

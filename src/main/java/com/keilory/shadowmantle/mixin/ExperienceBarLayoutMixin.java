package com.keilory.shadowmantle.mixin;

import com.keilory.shadowmantle.core.render.HudLayoutTransform;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.bar.ExperienceBar;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives the vanilla experience bar independent layout settings. */
@Mixin(ExperienceBar.class)
public abstract class ExperienceBarLayoutMixin {
    private static void shadowmantle$pushExperienceBar(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        float centerX = client.getWindow().getScaledWidth() / 2.0f;
        float centerY = client.getWindow().getScaledHeight() - 32.0f;
        HudLayoutTransform.push(context, "vanilla_experience", centerX, centerY);
    }

    @Inject(method = "renderBar", at = @At("HEAD"))
    private void shadowmantle$pushExperienceBarRender(DrawContext context,
                                                       RenderTickCounter tickCounter,
                                                       CallbackInfo ci) {
        shadowmantle$pushExperienceBar(context);
    }

    @Inject(method = "renderBar", at = @At("RETURN"))
    private void shadowmantle$popExperienceBarRender(DrawContext context,
                                                      RenderTickCounter tickCounter,
                                                      CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }
}

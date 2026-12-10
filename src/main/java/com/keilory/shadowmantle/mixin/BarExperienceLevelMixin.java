package com.keilory.shadowmantle.mixin;

import com.keilory.shadowmantle.config.ShadowMantleSettings;
import com.keilory.shadowmantle.core.render.HudLayoutTransform;
import com.keilory.shadowmantle.core.render.HudLayoutEditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.bar.Bar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Controls the vanilla experience-level text at its actual draw call. */
@Mixin(Bar.class)
public interface BarExperienceLevelMixin {
    @Inject(method = "drawExperienceLevel", at = @At("HEAD"), cancellable = true)
    private static void shadowmantle$controlExperienceLevel(DrawContext context,
                                                              TextRenderer textRenderer,
                                                              int level,
                                                              CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        float centerX = client.getWindow().getScaledWidth() / 2.0f;
        float centerY = client.getWindow().getScaledHeight() - 32.0f;
        if (!ShadowMantleSettings.hudElementVisible("vanilla_experience_level")
                && !HudLayoutEditorState.isPreviewEnabled()) {
            ci.cancel();
            return;
        }

        HudLayoutTransform.push(context, "vanilla_experience_level",
                centerX, centerY, 40.0f, 14.0f);
    }

    @Inject(method = "drawExperienceLevel", at = @At("RETURN"))
    private static void shadowmantle$restoreExperienceLevel(DrawContext context,
                                                             TextRenderer textRenderer,
                                                             int level,
                                                             CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }
}

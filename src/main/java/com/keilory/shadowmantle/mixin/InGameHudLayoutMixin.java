package com.keilory.shadowmantle.mixin;

import com.keilory.shadowmantle.core.render.HudLayoutTransform;
import com.keilory.shadowmantle.core.render.HudLayoutEditorState;
import com.keilory.shadowmantle.gui.HudLayoutScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds independent layout transforms to the major vanilla HUD groups. */
@Mixin(net.minecraft.client.gui.hud.InGameHud.class)
public abstract class InGameHudLayoutMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void shadowmantle$captureLiveHudFrame(DrawContext context,
                                                   RenderTickCounter tickCounter,
                                                   CallbackInfo ci) {
        HudLayoutEditorState.beginFrame();
        if (MinecraftClient.getInstance().currentScreen instanceof HudLayoutScreen
                && !HudLayoutScreen.isRenderingLiveHud()) {
            HudLayoutEditorState.endFrame();
            ci.cancel();
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void shadowmantle$finishLiveHudFrame(DrawContext context,
                                                  RenderTickCounter tickCounter,
                                                  CallbackInfo ci) {
        HudLayoutEditorState.endFrame();
    }
    private static float sm$screenWidth() {
        Window window = MinecraftClient.getInstance().getWindow();
        return window.getScaledWidth();
    }

    private static float sm$screenHeight() {
        Window window = MinecraftClient.getInstance().getWindow();
        return window.getScaledHeight();
    }

    private static void sm$push(DrawContext context, String id, float pivotX, float pivotY) {
        HudLayoutTransform.push(context, id, pivotX, pivotY);
    }

    @Inject(method = "renderHotbar", at = @At("HEAD"))
    private void shadowmantle$pushHotbar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        sm$push(context, "vanilla_hotbar", sm$screenWidth() / 2.0f, sm$screenHeight() - 20.0f);
    }

    @Inject(method = "renderHotbar", at = @At("RETURN"))
    private void shadowmantle$popHotbar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }

    @Inject(method = "renderStatusBars", at = @At("HEAD"))
    private void shadowmantle$pushStatusBars(DrawContext context, CallbackInfo ci) {
        sm$push(context, "vanilla_status", sm$screenWidth() / 2.0f, sm$screenHeight() - 40.0f);
    }

    @Inject(method = "renderStatusBars", at = @At("RETURN"))
    private void shadowmantle$popStatusBars(DrawContext context, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }

    @Inject(method = "renderMountHealth", at = @At("HEAD"))
    private void shadowmantle$pushMountHud(DrawContext context, CallbackInfo ci) {
        sm$push(context, "vanilla_mount", sm$screenWidth() / 2.0f, sm$screenHeight() - 40.0f);
    }

    @Inject(method = "renderMountHealth", at = @At("RETURN"))
    private void shadowmantle$popMountHud(DrawContext context, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }

    @Inject(method = "renderBossBarHud", at = @At("HEAD"))
    private void shadowmantle$pushBossBars(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        sm$push(context, "vanilla_boss_bars", sm$screenWidth() / 2.0f, 30.0f);
    }

    @Inject(method = "renderBossBarHud", at = @At("RETURN"))
    private void shadowmantle$popBossBars(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }

    @Inject(method = "renderStatusEffectOverlay", at = @At("HEAD"))
    private void shadowmantle$pushStatusEffects(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        sm$push(context, "vanilla_effects", sm$screenWidth() - 28.0f, sm$screenHeight() / 2.0f);
    }

    @Inject(method = "renderStatusEffectOverlay", at = @At("RETURN"))
    private void shadowmantle$popStatusEffects(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }

    @Inject(method = "renderSubtitlesHud", at = @At("HEAD"))
    private void shadowmantle$pushSubtitles(DrawContext context, boolean defer, CallbackInfo ci) {
        sm$push(context, "vanilla_subtitles", sm$screenWidth() - 100.0f, sm$screenHeight() - 60.0f);
    }

    @Inject(method = "renderSubtitlesHud", at = @At("RETURN"))
    private void shadowmantle$popSubtitles(DrawContext context, boolean defer, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }

    @Inject(method = "renderAutosaveIndicator", at = @At("HEAD"))
    private void shadowmantle$pushAutosave(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        sm$push(context, "vanilla_autosave", sm$screenWidth() - 50.0f, 18.0f);
    }

    @Inject(method = "renderAutosaveIndicator", at = @At("RETURN"))
    private void shadowmantle$popAutosave(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"))
    private void shadowmantle$pushCrosshair(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        sm$push(context, "vanilla_crosshair", sm$screenWidth() / 2.0f, sm$screenHeight() / 2.0f);
    }

    @Inject(method = "renderCrosshair", at = @At("RETURN"))
    private void shadowmantle$popCrosshair(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }

    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V", at = @At("HEAD"))
    private void shadowmantle$pushScoreboard(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        sm$push(context, "vanilla_scoreboard", sm$screenWidth() - 72.0f, sm$screenHeight() / 2.0f);
    }

    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V", at = @At("RETURN"))
    private void shadowmantle$popScoreboard(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }

    @Inject(method = "renderPlayerList", at = @At("HEAD"))
    private void shadowmantle$pushPlayerList(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        sm$push(context, "vanilla_player_list", sm$screenWidth() / 2.0f, 72.0f);
    }

    @Inject(method = "renderPlayerList", at = @At("RETURN"))
    private void shadowmantle$popPlayerList(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }

    @Inject(method = "renderChat", at = @At("HEAD"))
    private void shadowmantle$pushChat(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        sm$push(context, "vanilla_chat", 100.0f, sm$screenHeight() - 54.0f);
    }

    @Inject(method = "renderChat", at = @At("RETURN"))
    private void shadowmantle$popChat(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }

    @Inject(method = "renderHeldItemTooltip", at = @At("HEAD"))
    private void shadowmantle$pushHeldItem(DrawContext context, CallbackInfo ci) {
        sm$push(context, "vanilla_held_item", sm$screenWidth() / 2.0f, sm$screenHeight() - 62.0f);
    }

    @Inject(method = "renderHeldItemTooltip", at = @At("RETURN"))
    private void shadowmantle$popHeldItem(DrawContext context, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }

    @Inject(method = "renderOverlayMessage", at = @At("HEAD"))
    private void shadowmantle$pushActionBar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        sm$push(context, "vanilla_actionbar", sm$screenWidth() / 2.0f, sm$screenHeight() - 82.0f);
    }

    @Inject(method = "renderOverlayMessage", at = @At("RETURN"))
    private void shadowmantle$popActionBar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }

    @Inject(method = "renderTitleAndSubtitle", at = @At("HEAD"))
    private void shadowmantle$pushTitles(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        sm$push(context, "vanilla_titles", sm$screenWidth() / 2.0f, sm$screenHeight() / 3.0f);
    }

    @Inject(method = "renderTitleAndSubtitle", at = @At("RETURN"))
    private void shadowmantle$popTitles(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }

    @Inject(method = "renderDemoTimer", at = @At("HEAD"))
    private void shadowmantle$pushDemoTimer(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        sm$push(context, "vanilla_demo_timer", 82.0f, 22.0f);
    }

    @Inject(method = "renderDemoTimer", at = @At("RETURN"))
    private void shadowmantle$popDemoTimer(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }

    @Inject(method = "renderDebugHud", at = @At("HEAD"))
    private void shadowmantle$pushDebugHud(DrawContext context, CallbackInfo ci) {
        sm$push(context, "vanilla_debug", 115.0f, 55.0f);
    }

    @Inject(method = "renderDebugHud", at = @At("RETURN"))
    private void shadowmantle$popDebugHud(DrawContext context, CallbackInfo ci) {
        HudLayoutTransform.pop(context);
    }
}

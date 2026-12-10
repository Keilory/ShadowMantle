package com.keilory.shadowmantle.mixin;

import com.keilory.shadowmantle.core.render.HudLayoutEditorState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.item.ItemStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Captures the real drawn rectangles, including exact text and texture sizes. */
@Mixin(DrawContext.class)
public abstract class DrawContextHudCaptureMixin {
    private DrawContext shadowmantle$self() {
        return (DrawContext) (Object) this;
    }

    private void shadowmantle$captureText(TextRenderer renderer, String text,
                                           int x, int y, int color,
                                           java.util.function.Consumer<DrawContext> operation) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        if (text == null) return;
        int textWidth = renderer.getWidth(text);
        HudLayoutEditorState.capture(shadowmantle$self(), x, y,
                x + textWidth, y + renderer.fontHeight,
                "text:" + x + ":" + y + ":" + textWidth + ":" + color + ":" + text.hashCode(),
                operation);
    }

    private void shadowmantle$captureText(TextRenderer renderer, Text text,
                                           int x, int y, int color,
                                           java.util.function.Consumer<DrawContext> operation) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        if (text == null) return;
        int textWidth = renderer.getWidth(text);
        HudLayoutEditorState.capture(shadowmantle$self(), x, y,
                x + textWidth, y + renderer.fontHeight,
                "text:" + x + ":" + y + ":" + textWidth + ":" + color + ":" + text.getString(),
                operation);
    }

    private void shadowmantle$captureText(TextRenderer renderer, OrderedText text,
                                           int x, int y, int color,
                                           java.util.function.Consumer<DrawContext> operation) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        if (text == null) return;
        int textWidth = renderer.getWidth(text);
        HudLayoutEditorState.capture(shadowmantle$self(), x, y,
                x + textWidth, y + renderer.fontHeight,
                "text:" + x + ":" + y + ":" + textWidth + ":" + color + ":" + text.hashCode(),
                operation);
    }

    @Inject(method = "fill(IIIII)V", at = @At("HEAD"), require = 0)
    private void shadowmantle$captureFill(int x1, int y1, int x2, int y2,
                                          int color, CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        HudLayoutEditorState.capture(shadowmantle$self(), x1, y1, x2, y2,
                "fill:" + x1 + ":" + y1 + ":" + x2 + ":" + y2 + ":" + color,
                context -> context.fill(x1, y1, x2, y2, color));
    }

    @Inject(method = "fill(Lcom/mojang/blaze3d/pipeline/RenderPipeline;IIIII)V",
            at = @At("HEAD"), require = 0)
    private void shadowmantle$capturePipelineFill(RenderPipeline pipeline,
                                                  int x1, int y1, int x2, int y2,
                                                  int color, CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        HudLayoutEditorState.capture(shadowmantle$self(), x1, y1, x2, y2,
                "fill:" + x1 + ":" + y1 + ":" + x2 + ":" + y2 + ":" + color,
                context -> context.fill(pipeline, x1, y1, x2, y2, color));
    }

    @Inject(method = "fill(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/texture/TextureSetup;IIII)V",
            at = @At("HEAD"), require = 0)
    private void shadowmantle$captureTextureFill(RenderPipeline pipeline,
                                                 TextureSetup textureSetup,
                                                 int x1, int y1, int x2, int y2,
                                                 CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        HudLayoutEditorState.capture(shadowmantle$self(), x1, y1, x2, y2,
                "texture-fill:" + x1 + ":" + y1 + ":" + x2 + ":" + y2,
                context -> context.fill(pipeline, textureSetup, x1, y1, x2, y2));
    }

    @Inject(method = "drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;III)V",
            at = @At("HEAD"), require = 0)
    private void shadowmantle$captureShadowString(TextRenderer renderer, String text,
                                                  int x, int y, int color, CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        shadowmantle$captureText(renderer, text, x, y, color,
                context -> context.drawTextWithShadow(renderer, text, x, y, color));
    }

    @Inject(method = "drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;III)V",
            at = @At("HEAD"), require = 0)
    private void shadowmantle$captureShadowText(TextRenderer renderer, Text text,
                                                int x, int y, int color, CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        shadowmantle$captureText(renderer, text, x, y, color,
                context -> context.drawTextWithShadow(renderer, text, x, y, color));
    }

    @Inject(method = "drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;III)V",
            at = @At("HEAD"), require = 0)
    private void shadowmantle$captureShadowOrderedText(TextRenderer renderer, OrderedText text,
                                                       int x, int y, int color, CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        shadowmantle$captureText(renderer, text, x, y, color,
                context -> context.drawTextWithShadow(renderer, text, x, y, color));
    }

    @Inject(method = "drawText(Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;IIIZ)V",
            at = @At("HEAD"), require = 0)
    private void shadowmantle$captureString(TextRenderer renderer, String text,
                                            int x, int y, int color, boolean shadow,
                                            CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        shadowmantle$captureText(renderer, text, x, y, color,
                context -> context.drawText(renderer, text, x, y, color, shadow));
    }

    @Inject(method = "drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;IIIZ)V",
            at = @At("HEAD"), require = 0)
    private void shadowmantle$captureText(TextRenderer renderer, Text text,
                                          int x, int y, int color, boolean shadow,
                                          CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        shadowmantle$captureText(renderer, text, x, y, color,
                context -> context.drawText(renderer, text, x, y, color, shadow));
    }

    @Inject(method = "drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;IIIZ)V",
            at = @At("HEAD"), require = 0)
    private void shadowmantle$captureOrderedText(TextRenderer renderer, OrderedText text,
                                                 int x, int y, int color, boolean shadow,
                                                 CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        shadowmantle$captureText(renderer, text, x, y, color,
                context -> context.drawText(renderer, text, x, y, color, shadow));
    }

    @Inject(method = "drawCenteredTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;III)V",
            at = @At("HEAD"), require = 0)
    private void shadowmantle$captureCenteredText(TextRenderer renderer, Text text,
                                                  int centerX, int y, int color, CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        if (text == null) return;
        int textWidth = renderer.getWidth(text);
        int x = centerX - textWidth / 2;
        shadowmantle$captureText(renderer, text, x, y, color,
                context -> context.drawCenteredTextWithShadow(renderer, text, centerX, y, color));
    }

    @Inject(method = "drawCenteredTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;III)V",
            at = @At("HEAD"), require = 0)
    private void shadowmantle$captureCenteredOrderedText(TextRenderer renderer, OrderedText text,
                                                         int centerX, int y, int color, CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        if (text == null) return;
        int textWidth = renderer.getWidth(text);
        int x = centerX - textWidth / 2;
        shadowmantle$captureText(renderer, text, x, y, color,
                context -> context.drawCenteredTextWithShadow(renderer, text, centerX, y, color));
    }

    @Inject(method = "drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIII)V",
            at = @At("HEAD"), require = 0)
    private void shadowmantle$captureTexture(RenderPipeline pipeline, Identifier texture,
                                             int x, int y, float u, float v,
                                             int drawWidth, int drawHeight,
                                             int textureWidth, int textureHeight,
                                             CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        HudLayoutEditorState.capture(shadowmantle$self(), x, y,
                x + drawWidth, y + drawHeight,
                "texture:" + texture + ":" + x + ":" + y + ":" + drawWidth + ":" + drawHeight,
                context -> context.drawTexture(pipeline, texture, x, y, u, v,
                        drawWidth, drawHeight, textureWidth, textureHeight));
    }

    @Inject(method = "drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIIIII)V",
            at = @At("HEAD"), require = 0)
    private void shadowmantle$captureTextureRegion(RenderPipeline pipeline, Identifier texture,
                                                   int x, int y, float u, float v,
                                                   int drawWidth, int drawHeight,
                                                   int regionWidth, int regionHeight,
                                                   int textureWidth, int textureHeight,
                                                   CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        HudLayoutEditorState.capture(shadowmantle$self(), x, y,
                x + drawWidth, y + drawHeight,
                "texture:" + texture + ":" + x + ":" + y + ":" + drawWidth + ":" + drawHeight,
                context -> context.drawTexture(pipeline, texture, x, y, u, v,
                        drawWidth, drawHeight, regionWidth, regionHeight, textureWidth, textureHeight));
    }

    @Inject(method = "drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V",
            at = @At("HEAD"), require = 0)
    private void shadowmantle$captureGuiTexture(RenderPipeline pipeline, Identifier texture,
                                                int x, int y, int drawWidth, int drawHeight,
                                                CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        HudLayoutEditorState.capture(shadowmantle$self(), x, y,
                x + drawWidth, y + drawHeight,
                "gui-texture:" + texture + ":" + x + ":" + y + ":" + drawWidth + ":" + drawHeight,
                context -> context.drawGuiTexture(pipeline, texture, x, y, drawWidth, drawHeight));
    }

    @Inject(method = "drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIIIF)V",
            at = @At("HEAD"), require = 0)
    private void shadowmantle$captureGuiTextureAlpha(RenderPipeline pipeline, Identifier texture,
                                                     int x, int y, int drawWidth, int drawHeight,
                                                     float alpha, CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        HudLayoutEditorState.capture(shadowmantle$self(), x, y,
                x + drawWidth, y + drawHeight,
                "gui-texture:" + texture + ":" + x + ":" + y + ":" + drawWidth + ":" + drawHeight,
                context -> context.drawGuiTexture(pipeline, texture, x, y, drawWidth, drawHeight, alpha));
    }

    @Inject(method = "drawItem(Lnet/minecraft/item/ItemStack;II)V", at = @At("HEAD"), require = 0)
    private void shadowmantle$captureItem(ItemStack stack, int x, int y, CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        ItemStack copy = stack.copy();
        HudLayoutEditorState.capture(shadowmantle$self(), x, y, x + 16, y + 16,
                "item:" + stack.getItem() + ":" + stack.getCount() + ":" + x + ":" + y,
                context -> context.drawItem(copy, x, y));
    }

    @Inject(method = "drawItem(Lnet/minecraft/item/ItemStack;III)V", at = @At("HEAD"), require = 0)
    private void shadowmantle$captureItemSeed(ItemStack stack, int x, int y,
                                              int seed, CallbackInfo ci) {
        if (!HudLayoutEditorState.isEditorActive()) return;
        ItemStack copy = stack.copy();
        HudLayoutEditorState.capture(shadowmantle$self(), x, y, x + 16, y + 16,
                "item:" + stack.getItem() + ":" + stack.getCount() + ":" + x + ":" + y,
                context -> context.drawItem(copy, x, y, seed));
    }

}

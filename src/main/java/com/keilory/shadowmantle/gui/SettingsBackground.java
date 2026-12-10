package com.keilory.shadowmantle.gui;

import com.keilory.shadowmantle.config.ShadowMantleSettings;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

final class SettingsBackground {
    private static Identifier textureId;
    private static int imageWidth;
    private static int imageHeight;

    private SettingsBackground() {}

    static void reload(MinecraftClient client) {
        String configuredPath = ShadowMantleSettings.guiBackgroundPath;
        if (configuredPath == null || configuredPath.isBlank()) {
            clear(client);
            return;
        }

        Path path;
        try {
            path = Path.of(configuredPath);
        } catch (RuntimeException error) {
            clear(client);
            return;
        }

        if (!Files.isRegularFile(path)) {
            clear(client);
            return;
        }

        try (InputStream input = Files.newInputStream(path)) {
            NativeImage image = NativeImage.read(input);
            int newWidth = image.getWidth();
            int newHeight = image.getHeight();
            NativeImageBackedTexture texture =
                    new NativeImageBackedTexture(() -> "ShadowMantle settings background", image);
            Identifier newId = Identifier.of("shadowmantle", "settings_background");
            if (textureId != null) {
                client.getTextureManager().destroyTexture(textureId);
                textureId = null;
            }
            client.getTextureManager().registerTexture(newId, texture);
            textureId = newId;
            imageWidth = newWidth;
            imageHeight = newHeight;
        } catch (IOException | RuntimeException error) {
            System.err.println("[ShadowMantle] Failed to load settings background: " + error.getMessage());
            clear(client);
        }
    }

    static void clear(MinecraftClient client) {
        if (textureId != null) {
            client.getTextureManager().destroyTexture(textureId);
            textureId = null;
        }
        imageWidth = 0;
        imageHeight = 0;
    }

    static boolean render(DrawContext context, int width, int height) {
        if (textureId == null || imageWidth <= 0 || imageHeight <= 0) {
            context.fill(0, 0, width, height, 0xF5080A0D);
            return false;
        }

        float screenAspect = width / (float) height;
        float imageAspect = imageWidth / (float) imageHeight;
        int sourceX = 0;
        int sourceY = 0;
        int sourceWidth = imageWidth;
        int sourceHeight = imageHeight;

        if (imageAspect > screenAspect) {
            sourceWidth = Math.max(1, Math.round(imageHeight * screenAspect));
            sourceX = (imageWidth - sourceWidth) / 2;
        } else if (imageAspect < screenAspect) {
            sourceHeight = Math.max(1, Math.round(imageWidth / screenAspect));
            sourceY = (imageHeight - sourceHeight) / 2;
        }

        context.drawTexture(RenderPipelines.GUI_TEXTURED, textureId,
                0, 0, sourceX, sourceY,
                width, height,
                sourceWidth, sourceHeight,
                imageWidth, imageHeight);
        context.fill(0, 0, width, height, 0xB8080A0D);
        return true;
    }
}

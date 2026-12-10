package com.keilory.shadowmantle.core.minimap;

import com.keilory.shadowmantle.config.ShadowMantleSettings;
import com.keilory.shadowmantle.core.feature.DungeonScoreTracker;
import com.keilory.shadowmantle.core.render.HudLayoutTransform;
import net.minecraft.block.MapColor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Renders cached map pixels and projects live dungeon players into map space. */
public final class MinimapRenderer {
    private static final int MAP_SIZE = 128;
    private static final int PANEL_BACKGROUND = 0xD9101218;
    private static final int PANEL_BORDER = 0xFF626A73;
    private static final int MAP_BORDER = 0xFF252C36;
    private static final int FOOTER_HEIGHT = 18;

    private final MinimapMovementHeadingTracker movementHeadingTracker =
            new MinimapMovementHeadingTracker();
    private final MinimapPositionSmoother selfPositionSmoother =
            new MinimapPositionSmoother();
    private NativeImageBackedTexture texture;
    private Identifier textureId;
    private long uploadedRevision = Long.MIN_VALUE;
    private int uploadedTransparency = -1;
    private boolean uploadedDungeonMap;
    private int uploadedMapOriginX = Integer.MIN_VALUE;
    private int uploadedMapOriginZ = Integer.MIN_VALUE;
    private int uploadedMapRegionSize = -1;

    public void renderHud(MinecraftClient client, DrawContext context,
                          MinimapSnapshot snapshot, float tickDelta) {
        if (client == null || client.player == null || snapshot == null
                || !ShadowMantleSettings.minimapEnabled
                || !ShadowMantleSettings.hudElementVisible("dungeon_map")) return;

        ensureTexture(client);
        uploadIfRequired(snapshot);

        int size = Math.max(96, Math.min(220, ShadowMantleSettings.minimapSize));
        int outerSize = size + 12;
        String scoreText = ShadowMantleSettings.dungeonScoreHudUnderMap
                && ShadowMantleSettings.hudElementVisible("dungeon_score")
                ? DungeonScoreTracker.underMapScoreText() : null;
        int panelHeight = outerSize + (scoreText == null ? 0 : FOOTER_HEIGHT);
        int left = 12;
        int top = 12;
        int mapX = left + 6;
        int mapY = top + 6;
        int centerX = mapX + size / 2;
        int centerY = mapY + size / 2;

        HudLayoutTransform.push(context, "dungeon_map",
                left + outerSize / 2.0f, top + panelHeight / 2.0f,
                outerSize, panelHeight);
        try {
            context.fill(left, top, left + outerSize, top + panelHeight, PANEL_BORDER);
            context.fill(left + 1, top + 1, left + outerSize - 1,
                    top + panelHeight - 1, PANEL_BACKGROUND);

            boolean circle = "CIRCLE".equals(ShadowMantleSettings.minimapShape);
            if (!circle) {
                context.fill(mapX - 1, mapY - 1, mapX + size + 1, mapY + size + 1, MAP_BORDER);
            }

            double zoom = Math.max(0.25, Math.min(4.0, ShadowMantleSettings.minimapZoom));
            double cropSize = MAP_SIZE / zoom;

            // Hypixel's local player marker is projected from the live entity, not
            // guessed from the party decorations. Follow actual horizontal travel.
            var livePosition = client.player.getLerpedPos(tickDelta);
            float liveYaw = client.player.getYaw(tickDelta);
            double playerHeading = movementHeadingTracker.update(
                    client.player.getUuid(), livePosition.x, livePosition.z,
                    liveYaw, System.nanoTime());
            // Keep the map fixed to north-up. Only the local player arrow rotates
            // with movement; zoom never recentres the map around the player.
            double focusX = MAP_SIZE / 2.0;
            double focusZ = MAP_SIZE / 2.0;
            double mapRotation = 0.0;

            context.enableScissor(mapX, mapY, mapX + size, mapY + size);
            var matrices = context.getMatrices();
            matrices.pushMatrix();
            matrices.translate(centerX, centerY);
            matrices.rotate((float) Math.toRadians(mapRotation));
            matrices.translate(-centerX, -centerY);

            if (ShadowMantleSettings.minimapShowTerrain && textureId != null) {
                drawMapTexture(context, mapX, mapY, size, focusX, focusZ, cropSize);
            }
            matrices.popMatrix();

            drawMarkers(context, snapshot, mapX, mapY, size,
                    focusX, focusZ, cropSize, circle,
                    livePosition.x, livePosition.z, playerHeading, mapRotation);
            context.disableScissor();

            if (circle) {
                maskCircleCorners(context, mapX, mapY, size);
                drawCircleBorder(context, mapX, mapY, size);
            }

            if (scoreText != null) {
                int scoreWidth = client.textRenderer.getWidth(scoreText);
                int scoreX = mapX + (size - scoreWidth) / 2;
                int dividerY = mapY + size + 2;
                context.fill(mapX + 8, dividerY, mapX + size - 8,
                        dividerY + 1, PANEL_BORDER);
                int scoreY = dividerY + 5;
                context.drawTextWithShadow(client.textRenderer, Text.literal(scoreText),
                        scoreX, scoreY, DungeonScoreTracker.underMapRankColor());
            }
        } finally {
            HudLayoutTransform.pop(context);
        }
    }

    private void drawMapTexture(DrawContext context, int mapX, int mapY, int size,
                                double focusX, double focusZ, double cropSize) {
        double sourceLeft = focusX - cropSize / 2.0;
        double sourceTop = focusZ - cropSize / 2.0;
        double sourceRight = sourceLeft + cropSize;
        double sourceBottom = sourceTop + cropSize;

        double clippedLeft = Math.max(0.0, sourceLeft);
        double clippedTop = Math.max(0.0, sourceTop);
        double clippedRight = Math.min(MAP_SIZE, sourceRight);
        double clippedBottom = Math.min(MAP_SIZE, sourceBottom);
        if (clippedRight <= clippedLeft || clippedBottom <= clippedTop) return;

        double scale = size / cropSize;
        int destinationX = mapX + (int) Math.round((clippedLeft - sourceLeft) * scale);
        int destinationY = mapY + (int) Math.round((clippedTop - sourceTop) * scale);
        int destinationWidth = Math.max(1, (int) Math.round((clippedRight - clippedLeft) * scale));
        int destinationHeight = Math.max(1, (int) Math.round((clippedBottom - clippedTop) * scale));
        int sourceX = (int) Math.floor(clippedLeft);
        int sourceY = (int) Math.floor(clippedTop);
        int regionWidth = Math.max(1, (int) Math.ceil(clippedRight) - sourceX);
        int regionHeight = Math.max(1, (int) Math.ceil(clippedBottom) - sourceY);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, textureId,
                destinationX, destinationY,
                (float) clippedLeft, (float) clippedTop,
                destinationWidth, destinationHeight,
                regionWidth, regionHeight, MAP_SIZE, MAP_SIZE);
    }

    private void drawMarkers(DrawContext context, MinimapSnapshot snapshot,
                             int mapX, int mapY, int size,
                             double focusX, double focusZ, double cropSize, boolean circle,
                             double livePlayerX, double livePlayerZ,
                             double playerHeading, double mapRotation) {
        double pixelsPerMapPixel = size / cropSize;
        int markerSize = Math.max(4, Math.min(16, ShadowMantleSettings.minimapMarkerSize));
        int markerColor = ShadowMantleSettings.minimapMarkerColor;
        int selfMarkerColor = ShadowMantleSettings.minimapSelfMarkerColor;
        int outlineColor = ShadowMantleSettings.minimapOutlineColor;
        int opacity = ShadowMantleSettings.minimapMarkerOpacity;
        int outlineWidth = ShadowMantleSettings.minimapOutlineWidth;
        PlayerMarkerStyle style = PlayerMarkerStyle.fromConfig(ShadowMantleSettings.minimapMarkerStyle);
        float centerX = mapX + size / 2.0f;
        float centerY = mapY + size / 2.0f;
        double rotationRadians = Math.toRadians(mapRotation);
        double rotationCos = Math.cos(rotationRadians);
        double rotationSin = Math.sin(rotationRadians);

        double dungeonTextureScale = snapshot.dungeonMap()
                ? MAP_SIZE / (double) snapshot.mapRegionSize() : 1.0;

        for (MinimapMarker marker : snapshot.markers()) {
            if (marker.localPlayer()) {
                if (!ShadowMantleSettings.minimapShowSelf) continue;

                // Keep Hypixel's FRAME decoration as the absolute anchor because it
                // belongs to the currently calibrated map crop. Interpolate only
                // movement since the map snapshot, in that same coordinate space.
                double selfMapX = snapshot.dungeonMap()
                        ? MinimapTransform.dungeonMapPixelToTexturePixel(
                                marker.mapPixelX(), snapshot.mapOriginX(), snapshot.mapRegionSize())
                        : marker.mapPixelX();
                double selfMapZ = snapshot.dungeonMap()
                        ? MinimapTransform.dungeonMapPixelToTexturePixel(
                                marker.mapPixelZ(), snapshot.mapOriginZ(), snapshot.mapRegionSize())
                        : marker.mapPixelZ();
                double worldDeltaX = livePlayerX - snapshot.playerX();
                double worldDeltaZ = livePlayerZ - snapshot.playerZ();
                if (snapshot.dungeonMap()) {
                    selfMapX += MinimapTransform.dungeonWorldDeltaToTexturePixels(
                            worldDeltaX, snapshot.mapPixelsPerBlock(), snapshot.mapRegionSize());
                    selfMapZ += MinimapTransform.dungeonWorldDeltaToTexturePixels(
                            worldDeltaZ, snapshot.mapPixelsPerBlock(), snapshot.mapRegionSize());
                } else {
                    selfMapX += worldDeltaX * snapshot.mapPixelsPerBlock();
                    selfMapZ += worldDeltaZ * snapshot.mapPixelsPerBlock();
                }

                // Ease small positional jumps along a straight segment. The smoother
                // works in calibrated texture space, before zoom and screen projection.
                MinimapPositionSmoother.Position smoothPosition = selfPositionSmoother.update(
                        selfMapX, selfMapZ,
                        snapshot.mapId(), snapshot.dimensionId(), snapshot.dungeonMap(),
                        snapshot.mapOriginX(), snapshot.mapOriginZ(), snapshot.mapRegionSize(),
                        System.nanoTime());
                selfMapX = smoothPosition.x();
                selfMapZ = smoothPosition.z();

                float selfX = projectX(centerX, selfMapX - focusX,
                        selfMapZ - focusZ, pixelsPerMapPixel, rotationCos, rotationSin);
                float selfY = projectY(centerY, selfMapX - focusX,
                        selfMapZ - focusZ, pixelsPerMapPixel, rotationCos, rotationSin);
                if (insideViewport(selfX, selfY, centerX, centerY,
                        size, circle, markerSize)) {
                    PlayerMarkerRenderer.draw(context, selfX, selfY, playerHeading,
                            markerSize, selfMarkerColor, opacity,
                            outlineColor, outlineWidth, style);
                }
                continue;
            }

            if (marker.player() && !ShadowMantleSettings.minimapShowPlayers) continue;
            double markerMapX = snapshot.dungeonMap()
                    ? MinimapTransform.dungeonMapPixelToTexturePixel(
                            marker.mapPixelX(), snapshot.mapOriginX(), snapshot.mapRegionSize())
                    : marker.mapPixelX();
            double markerMapZ = snapshot.dungeonMap()
                    ? MinimapTransform.dungeonMapPixelToTexturePixel(
                            marker.mapPixelZ(), snapshot.mapOriginZ(), snapshot.mapRegionSize())
                    : marker.mapPixelZ();
            float markerX = projectX(centerX, markerMapX - focusX,
                    markerMapZ - focusZ, pixelsPerMapPixel, rotationCos, rotationSin);
            float markerY = projectY(centerY, markerMapX - focusX,
                    markerMapZ - focusZ, pixelsPerMapPixel, rotationCos, rotationSin);
            if (!insideViewport(markerX, markerY, centerX, centerY,
                    size, circle, markerSize)) continue;

            if (marker.player()) {
                double heading = snapshot.dungeonMap()
                        ? MinimapTransform.dungeonDecorationHeading(marker.rotation())
                        : MinimapTransform.decorationHeading(marker.rotation());
                PlayerMarkerRenderer.draw(context, markerX, markerY, heading,
                        markerSize, markerColor, opacity,
                        outlineColor, outlineWidth, style);
            } else {
                int alpha = opacity * 255 / 100;
                int color = (0xFFFFD27A & 0x00FFFFFF) | (alpha << 24);
                context.fill(Math.round(markerX) - 2, Math.round(markerY) - 2,
                        Math.round(markerX) + 2, Math.round(markerY) + 2, color);
            }
        }
    }

    private static float projectX(float centerX, double deltaX, double deltaZ,
                                  double pixelsPerMapPixel, double rotationCos,
                                  double rotationSin) {
        return (float) MinimapTransform.screenX(centerX, deltaX, deltaZ,
                pixelsPerMapPixel, rotationCos, rotationSin);
    }

    private static float projectY(float centerY, double deltaX, double deltaZ,
                                  double pixelsPerMapPixel, double rotationCos,
                                  double rotationSin) {
        return (float) MinimapTransform.screenY(centerY, deltaX, deltaZ,
                pixelsPerMapPixel, rotationCos, rotationSin);
    }

    private static boolean insideViewport(float x, float y, float centerX, float centerY,
                                          int size, boolean circle, int margin) {
        float dx = x - centerX;
        float dy = y - centerY;
        float limit = Math.max(0.0f, size / 2.0f - margin);
        if (circle) return dx * dx + dy * dy <= limit * limit;
        return Math.abs(dx) <= limit && Math.abs(dy) <= limit;
    }

    private static void maskCircleCorners(DrawContext context, int x, int y, int size) {
        double radius = size / 2.0 - 1.0;
        double center = size / 2.0;
        for (int row = 0; row < size; row++) {
            double dy = row + 0.5 - center;
            double halfWidth = Math.sqrt(Math.max(0.0, radius * radius - dy * dy));
            int left = x + (int) Math.floor(center - halfWidth);
            int right = x + (int) Math.ceil(center + halfWidth);
            if (left > x) context.fill(x, y + row, left, y + row + 1, PANEL_BACKGROUND);
            if (right < x + size) {
                context.fill(right, y + row, x + size, y + row + 1, PANEL_BACKGROUND);
            }
        }
    }

    private static void drawCircleBorder(DrawContext context, int x, int y, int size) {
        double radius = size / 2.0;
        double center = size / 2.0;
        for (int row = 0; row < size; row++) {
            double dy = row + 0.5 - center;
            double halfWidth = Math.sqrt(Math.max(0.0, radius * radius - dy * dy));
            int left = x + (int) Math.floor(center - halfWidth);
            int right = x + (int) Math.ceil(center + halfWidth);
            context.fill(left, y + row, Math.min(left + 1, right), y + row + 1, MAP_BORDER);
            context.fill(Math.max(left, right - 1), y + row, right, y + row + 1, MAP_BORDER);
        }
    }

    private void ensureTexture(MinecraftClient client) {
        if (texture != null) return;
        texture = new NativeImageBackedTexture(
                () -> "ShadowMantle custom minimap", MAP_SIZE, MAP_SIZE, false);
        textureId = Identifier.of("shadowmantle", "custom_minimap");
        client.getTextureManager().registerTexture(textureId, texture);
    }

    private void uploadIfRequired(MinimapSnapshot snapshot) {
        int transparency = Math.max(0, Math.min(100, ShadowMantleSettings.minimapTransparency));
        boolean geometryChanged = uploadedDungeonMap != snapshot.dungeonMap()
                || uploadedMapOriginX != snapshot.mapOriginX()
                || uploadedMapOriginZ != snapshot.mapOriginZ()
                || uploadedMapRegionSize != snapshot.mapRegionSize();
        if (uploadedRevision == snapshot.colorRevision()
                && uploadedTransparency == transparency && !geometryChanged) return;

        NativeImage image = texture.getImage();
        if (image == null) return;
        int alpha = (100 - transparency) * 255 / 100;
        byte[] colors = snapshot.colors();
        for (int z = 0; z < MAP_SIZE; z++) {
            for (int x = 0; x < MAP_SIZE; x++) {
                int sourceX = x;
                int sourceZ = z;
                if (snapshot.dungeonMap()) {
                    sourceX = (int) Math.floor(snapshot.mapOriginX()
                            + (x + 0.5) * snapshot.mapRegionSize() / MAP_SIZE);
                    sourceZ = (int) Math.floor(snapshot.mapOriginZ()
                            + (z + 0.5) * snapshot.mapRegionSize() / MAP_SIZE);
                }
                int packed = sourceX < 0 || sourceX >= MAP_SIZE
                        || sourceZ < 0 || sourceZ >= MAP_SIZE
                        ? 0 : Byte.toUnsignedInt(colors[sourceZ * MAP_SIZE + sourceX]);
                int argb = packed == 0 ? 0xFF111318 : MapColor.getRenderColor(packed);
                int combinedAlpha = ((argb >>> 24) & 255) * alpha / 255;
                image.setColorArgb(x, z, (argb & 0x00FFFFFF) | (combinedAlpha << 24));
            }
        }
        texture.upload();
        uploadedRevision = snapshot.colorRevision();
        uploadedTransparency = transparency;
        uploadedDungeonMap = snapshot.dungeonMap();
        uploadedMapOriginX = snapshot.mapOriginX();
        uploadedMapOriginZ = snapshot.mapOriginZ();
        uploadedMapRegionSize = snapshot.mapRegionSize();
    }

    public void close(MinecraftClient client) {
        if (textureId != null && client != null) {
            client.getTextureManager().destroyTexture(textureId);
        }
        texture = null;
        textureId = null;
        uploadedRevision = Long.MIN_VALUE;
        uploadedTransparency = -1;
        uploadedDungeonMap = false;
        uploadedMapOriginX = Integer.MIN_VALUE;
        uploadedMapOriginZ = Integer.MIN_VALUE;
        uploadedMapRegionSize = -1;
        movementHeadingTracker.reset();
        selfPositionSmoother.reset();
    }
}

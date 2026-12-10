package com.keilory.shadowmantle.core.feature;

import com.keilory.shadowmantle.config.ShadowMantleSettings;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Blood Room fake-player outlines and the Watcher's Blood Ready notification. */
public final class BloodRoomAssistant {
    private static final int READY_NOTIFICATION_TICKS = 40;
    private static final double MOB_SCAN_RADIUS = 16.0;
    private static final double MOB_SCAN_HEIGHT = 16.0;

    private List<PlayerEntity> bloodMobs = List.of();
    private int readyTicks;
    private int mobRefreshTicks;
    private boolean bloodRoomActive;
    private BlockPos bloodRoomOrigin;

    public void onGameMessage(Text message) {
        if (message == null) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || !DungeonRoomDetectionFeature.isInDungeon()) return;

        String line = stripFormatting(message.getString()).trim();
        String lowerLine = line.toLowerCase(Locale.ROOT);

        if (lowerLine.startsWith("[boss] the watcher:")) {
            if (!bloodRoomActive) {
                bloodRoomOrigin = client.player.getBlockPos().toImmutable();
            }
            bloodRoomActive = true;
            mobRefreshTicks = 0;
        }

        // Confirmed legacy Fakepixel message emitted when the Watcher has
        // finished spawning the Blood Room waves.
        if (lowerLine.startsWith("[boss] the watcher: that will be enough for now.")) {
            if (!bloodRoomActive) {
                bloodRoomOrigin = client.player.getBlockPos().toImmutable();
            }
            bloodRoomActive = true;
            readyTicks = READY_NOTIFICATION_TICKS;
            mobRefreshTicks = 0;
        }
    }

    public void tick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null
                || !DungeonRoomDetectionFeature.isInDungeon()) {
            reset();
            return;
        }

        if (readyTicks > 0) readyTicks--;
        if (bloodRoomActive && bloodRoomOrigin != null) {
            double dx = client.player.getX() - (bloodRoomOrigin.getX() + 0.5);
            double dz = client.player.getZ() - (bloodRoomOrigin.getZ() + 0.5);
            if (dx * dx + dz * dz > 40.0 * 40.0) {
                reset();
                return;
            }
        }
        if (!bloodRoomActive || !ShadowMantleSettings.dungeonBloodRoomMobHighlightEnabled) {
            bloodMobs = List.of();
            DungeonMobGlow.clearBloodRoomMobs();
            return;
        }

        if (mobRefreshTicks > 0) {
            mobRefreshTicks--;
            return;
        }
        mobRefreshTicks = 4;

        BlockPos origin = bloodRoomOrigin == null
                ? client.player.getBlockPos() : bloodRoomOrigin;
        Box roomSearch = new Box(
                origin.getX() - MOB_SCAN_RADIUS,
                origin.getY() - MOB_SCAN_HEIGHT,
                origin.getZ() - MOB_SCAN_RADIUS,
                origin.getX() + MOB_SCAN_RADIUS + 1.0,
                origin.getY() + MOB_SCAN_HEIGHT,
                origin.getZ() + MOB_SCAN_RADIUS + 1.0);
        Set<UUID> realPlayers = client.getNetworkHandler() == null ? Set.of()
                : client.getNetworkHandler().getPlayerList().stream()
                .map(entry -> entry.getProfile().id())
                .collect(Collectors.toSet());
        bloodMobs = client.world.getEntitiesByClass(
                PlayerEntity.class,
                roomSearch,
                entity -> entity != client.player
                        && !realPlayers.contains(entity.getUuid())
                        && !entity.isRemoved()
                        && entity.isAlive()
                        && !entity.isSpectator()
                        && DungeonMobGlow.isBloodRoomMobName(entity.getName().getString())
        );
        // Blood Room fake players are not guaranteed to have a starred nameplate, so
        // use the Watcher encounter's room-local scan as the source of truth.
        DungeonMobGlow.setBloodRoomMobs(bloodMobs);
    }

    public void renderMobHighlights(WorldRenderContext context) {
        if (!bloodRoomActive || !ShadowMantleSettings.dungeonBloodRoomMobHighlightEnabled
                || bloodMobs.isEmpty()) return;

        DungeonWorldOverlay.render(context, lines -> {
            for (PlayerEntity mob : bloodMobs) {
                if (mob.isRemoved() || !mob.isAlive()) continue;
                Box bounds = mob.getBoundingBox().expand(0.035);
                DungeonWorldOverlay.drawBox(lines, bounds, 0xFFFF3F35);
            }
        });
    }

    public void renderHud(MinecraftClient client, DrawContext context, int y) {
        if (readyTicks <= 0 || !ShadowMantleSettings.dungeonBloodRoomNotificationEnabled
                || client == null || client.textRenderer == null) return;

        String title = "BLOOD ROOM READY";
        String subtitle = "The Watcher has finished spawning";
        int centerX = client.getWindow().getScaledWidth() / 2;
        int panelWidth = 248;
        int left = centerX - panelWidth / 2;
        int titleWidth = client.textRenderer.getWidth(title);
        int subtitleWidth = client.textRenderer.getWidth(subtitle);

        context.fill(left, y - 5, left + panelWidth, y + 33, 0xE5101218);
        context.fill(left, y - 5, left + panelWidth, y - 3, 0xFFFF5555);
        context.drawTextWithShadow(client.textRenderer, Text.literal(title),
                centerX - titleWidth / 2, y + 2, 0xFFFF7777);
        context.drawTextWithShadow(client.textRenderer, Text.literal(subtitle),
                centerX - subtitleWidth / 2, y + 17, 0xFFFFFFFF);
    }

    public void reset() {
        bloodRoomActive = false;
        bloodRoomOrigin = null;
        readyTicks = 0;
        mobRefreshTicks = 0;
        bloodMobs = List.of();
        DungeonMobGlow.clearBloodRoomMobs();
    }

    private static String stripFormatting(String value) {
        return value == null ? "" : value.replaceAll("§.", "");
    }
}

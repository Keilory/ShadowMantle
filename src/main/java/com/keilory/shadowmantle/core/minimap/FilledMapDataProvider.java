package com.keilory.shadowmantle.core.minimap;

import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.MapIdComponent;
import net.minecraft.item.FilledMapItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.map.MapDecoration;
import net.minecraft.item.map.MapDecorationTypes;
import net.minecraft.item.map.MapState;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Reads Hypixel's Magical Map from hotbar slot nine. In dungeon mode, the
 * room/door raster is calibrated from the entrance tile and player decorations
 * are kept as teammates; the local player is never guessed from that list.
 */
public final class FilledMapDataProvider implements MinimapDataProvider {
    private static final int MAP_PIXELS = 128;
    private static final int MAP_COLOR_COUNT = MAP_PIXELS * MAP_PIXELS;
    private static final int SOURCE_HOTBAR_INDEX = 8;
    private static final int CALIBRATION_RETRY_CAPTURES = 10;
    private String cachedMapId = "";
    private byte[] cachedColors;
    private double cachedMapPixelsPerBlock = 20.0 / 32.0;
    private boolean mapScaleResolved;
    private DungeonMapCalibration.Calibration cachedCalibration;
    private int calibrationRetryCaptures;

    @Override
    public String sourceIdentity(MinecraftClient client) {
        if (client == null || client.player == null) return "";
        ItemStack stack = client.player.getInventory().getStack(SOURCE_HOTBAR_INDEX);
        if (!isMagicalMap(stack)) return "";
        MapIdComponent id = stack.get(DataComponentTypes.MAP_ID);
        return id == null ? "" : id.toString();
    }

    private static boolean isMagicalMap(ItemStack stack) {
        return stack != null
                && stack.getItem() instanceof FilledMapItem
                && stack.getName().getString().toLowerCase(Locale.ROOT).contains("magical map");
    }

    @Override
    public MinimapSnapshot capture(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return null;

        ItemStack stack = client.player.getInventory().getStack(SOURCE_HOTBAR_INDEX);
        if (!isMagicalMap(stack)) return null;

        MapIdComponent id = stack.get(DataComponentTypes.MAP_ID);
        if (id == null) return null;

        MapState state;
        try {
            state = FilledMapItem.getMapState(stack, client.world);
        } catch (RuntimeException unavailable) {
            return null;
        }
        if (state == null || state.colors == null || state.colors.length < MAP_COLOR_COUNT) return null;

        String mapId = id.toString();
        if (!mapId.equals(cachedMapId)) {
            reset();
            cachedMapId = mapId;
        }

        // MapState mutates its colour array in place. Keep an immutable copy and
        // replace it only when the raster actually changes, avoiding a 16 KB
        // allocation on every client tick.
        boolean colorsChanged = cachedColors == null
                || !Arrays.equals(cachedColors, 0, MAP_COLOR_COUNT,
                        state.colors, 0, MAP_COLOR_COUNT);
        if (colorsChanged) {
            cachedColors = Arrays.copyOf(state.colors, MAP_COLOR_COUNT);
            if (!mapScaleResolved) {
                double detectedMapScale = DungeonMapCalibration.mapPixelsPerBlock(cachedColors);
                if (detectedMapScale > 0.0) {
                    cachedMapPixelsPerBlock = detectedMapScale;
                    mapScaleResolved = true;
                }
            }
            cachedCalibration = null;
            calibrationRetryCaptures = 0;
        }

        // Entrance-grid calibration and tab/scoreboard floor parsing are
        // needed only until the map geometry is identified. Retry occasionally
        // while the map is loading instead of rescanning it on every tick.
        if (cachedCalibration == null) {
            if (calibrationRetryCaptures == 0) {
                cachedCalibration = DungeonMapCalibration.calibrate(
                        cachedColors, DungeonMapCalibration.floorNumber(client));
                calibrationRetryCaptures = cachedCalibration == null
                        ? CALIBRATION_RETRY_CAPTURES : 0;
            } else {
                calibrationRetryCaptures--;
            }
        }

        double mapPixelsPerBlock = cachedMapPixelsPerBlock;
        boolean dungeonMap = true;
        String localPlayerName = client.player.getName().getString();
        List<MinimapMarker> markers = new ArrayList<>();
        int localPlayerIndex = -1;
        for (MapDecoration decoration : state.getDecorations()) {
            String assetPath = decoration.getAssetId().getPath().toLowerCase(Locale.ROOT);
            boolean frame = decoration.type().value().equals(MapDecorationTypes.FRAME.value());
            boolean blueMarker = decoration.type().value().equals(MapDecorationTypes.BLUE_MARKER.value());
            boolean playerIcon = decoration.type().value().equals(MapDecorationTypes.PLAYER.value())
                    || assetPath.contains("player");
            String markerName = decoration.name()
                    .map(net.minecraft.text.Text::getString).orElse("");
            boolean namedLocalPlayer = !markerName.isBlank()
                    && markerName.equalsIgnoreCase(localPlayerName);
            MinimapMarker.Type markerType = MinimapDecorationTypeClassifier.classify(
                    true, frame || namedLocalPlayer, blueMarker, playerIcon);
            markers.add(new MinimapMarker(
                    assetPath, markerName, decoration.x(), decoration.z(),
                    decoration.rotation(), markerType));
            if (markerType == MinimapMarker.Type.LOCAL_PLAYER) {
                localPlayerIndex = markers.size() - 1;
            }
        }

        DungeonMapCalibration.Calibration calibration = cachedCalibration;

        World world = client.world;
        int mapOriginX = calibration == null ? 0 : calibration.originX();
        int mapOriginZ = calibration == null ? 0 : calibration.originZ();
        int mapRegionSize = calibration == null ? MAP_PIXELS : calibration.regionSize();
        double worldMapScale = dungeonMap
                ? mapPixelsPerBlock
                : 1.0 / MinimapTransform.blocksPerMapPixel(Byte.toUnsignedInt(state.scale));
        return new MinimapSnapshot(
                id.toString(),
                world.getRegistryKey().getValue().toString(),
                Byte.toUnsignedInt(state.scale),
                cachedColors,
                markers,
                localPlayerIndex,
                client.player.getX(),
                client.player.getZ(),
                client.player.getYaw(),
                0L,
                dungeonMap,
                mapOriginX,
                mapOriginZ,
                mapRegionSize,
                worldMapScale
        );
    }

    @Override
    public void reset() {
        cachedMapId = "";
        cachedColors = null;
        cachedMapPixelsPerBlock = 20.0 / 32.0;
        mapScaleResolved = false;
        cachedCalibration = null;
        calibrationRetryCaptures = 0;
    }
}

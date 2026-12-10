package com.keilory.shadowmantle.core.feature;

import com.keilory.shadowmantle.config.ShadowMantleSettings;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Detects the legacy Fakepixel door structure and guides key holders to it.
 * The player must open the door manually.
 */
public final class WitherDoorAssistant {
    private static final int SCAN_RADIUS = 64;
    private static final int RESCAN_TICKS = 80;
    private static final int MAX_TRACKED_KEYS = 5;
    private static final int PICKUP_MESSAGE_GRACE_TICKS = 20;
    private static final int OPEN_CONFIRM_TICKS = 5;

    private static final String WITHER_ROUTE_OWNER = "wither_door";
    private static final String BLOOD_ROUTE_OWNER = "blood_door";
    private static final String KEY_ROUTE_OWNER = "dungeon_key";

    private final Set<BlockPos> doors = new LinkedHashSet<>();
    private final Map<UUID, GroundKey> groundKeys = new HashMap<>();
    private final Set<BlockPos> openedWitherDoors = new HashSet<>();
    private final Set<BlockPos> openedBloodDoors = new HashSet<>();
    private final DoorOpenTracker witherDoorOpenTracker = new DoorOpenTracker();
    private final DoorOpenTracker bloodDoorOpenTracker = new DoorOpenTracker();
    private int witherKeys;
    private int bloodKeys;
    private int witherMessageGrace;
    private int bloodMessageGrace;
    private int witherKeyNoticeTicks;
    private int bloodKeyNoticeTicks;
    private int doorSelectionTicks;
    private BlockPos lastDoorSelectionPlayer;
    private int scanTicks;
    private boolean active;
    private BlockPos selectedWitherDoor;
    private BlockPos selectedBloodDoor;
    private BlockPos selectedWitherApproach;
    private BlockPos selectedBloodApproach;
    private RegistryKey<World> currentWorld;

    public void onGameMessage(Text message) {
        if (message == null) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || !DungeonRoomDetectionFeature.isInDungeon()) return;

        String line = stripFormatting(message.getString()).trim().toLowerCase(Locale.ROOT);

        if (line.contains("wither key") && isPickupMessage(line)) {
            witherKeys = Math.min(MAX_TRACKED_KEYS, witherKeys + 1);
            witherMessageGrace = PICKUP_MESSAGE_GRACE_TICKS;
            witherKeyNoticeTicks = 50;
            doorSelectionTicks = 0;
            scanTicks = 0;
        } else if (line.contains("wither door")
                && (line.contains("opened") || line.contains("unlocked"))) {
            if (selectedWitherDoor != null) {
                openedWitherDoors.add(selectedWitherDoor.toImmutable());
            }
            witherKeys = Math.max(0, witherKeys - 1);
            selectedWitherDoor = null;
            selectedWitherApproach = null;
            witherDoorOpenTracker.reset();
            if (witherKeys == 0) DungeonPathGuide.clearTarget(WITHER_ROUTE_OWNER);
            doorSelectionTicks = 0;
            scanTicks = 0;
        }

        if (line.contains("blood key") && isPickupMessage(line)) {
            bloodKeys = Math.min(MAX_TRACKED_KEYS, bloodKeys + 1);
            bloodMessageGrace = PICKUP_MESSAGE_GRACE_TICKS;
            bloodKeyNoticeTicks = 50;
            doorSelectionTicks = 0;
            scanTicks = 0;
        } else if (line.contains("blood door")
                && (line.contains("opened") || line.contains("unlocked"))) {
            bloodKeys = Math.max(0, bloodKeys - 1);
            if (selectedBloodDoor != null) {
                openedBloodDoors.add(selectedBloodDoor.toImmutable());
            }
            selectedBloodDoor = null;
            selectedBloodApproach = null;
            bloodDoorOpenTracker.reset();
            if (bloodKeys == 0) DungeonPathGuide.clearTarget(BLOOD_ROUTE_OWNER);
            doorSelectionTicks = 0;
            scanTicks = 0;
        }
    }

    public void tick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) {
            leaveDungeon();
            return;
        }

        RegistryKey<World> worldKey = client.world.getRegistryKey();
        if (currentWorld != null && !currentWorld.equals(worldKey)) leaveDungeon();
        currentWorld = worldKey;

        if (!DungeonRoomDetectionFeature.isInDungeon()) {
            leaveDungeon();
            return;
        }

        active = true;
        if (witherMessageGrace > 0) witherMessageGrace--;
        if (bloodMessageGrace > 0) bloodMessageGrace--;
        if (witherKeyNoticeTicks > 0) witherKeyNoticeTicks--;
        if (bloodKeyNoticeTicks > 0) bloodKeyNoticeTicks--;
        updateGroundKeyPickups(client);

        boolean needsDoorData = ShadowMantleSettings.dungeonWitherDoorHighlightEnabled
                || ShadowMantleSettings.dungeonWitherDoorGuideEnabled
                || ShadowMantleSettings.dungeonBloodDoorHighlightEnabled
                || ShadowMantleSettings.dungeonBloodDoorGuideEnabled;

        if (!needsDoorData) {
            doors.clear();
            selectedWitherDoor = null;
            selectedBloodDoor = null;
            witherDoorOpenTracker.reset();
            bloodDoorOpenTracker.reset();
            scanTicks = 0;
            doorSelectionTicks = 0;
            lastDoorSelectionPlayer = null;
            DungeonPathGuide.clearTarget(WITHER_ROUTE_OWNER);
            DungeonPathGuide.clearTarget(BLOOD_ROUTE_OWNER);
            DungeonPathGuide.clearTarget(KEY_ROUTE_OWNER);
            return;
        }

        if (scanTicks > 0) {
            scanTicks--;
        } else {
            doors.clear();
            doors.addAll(DungeonDoorScanner.findDoors(client.world, client.player, SCAN_RADIUS));
            scanTicks = RESCAN_TICKS;
            doorSelectionTicks = 0;
        }

        // Key-consumed chat messages are deliberately not enough to clear the
        // target: keep both visuals until the actual door structure has changed.
        // Confirm that change across several ticks so a transient block update
        // cannot clear the highlight or route.
        if (selectedWitherDoor != null
                && isConfirmedDoorOpen(client, selectedWitherDoor, witherDoorOpenTracker)) {
            openedWitherDoors.add(selectedWitherDoor.toImmutable());
            witherKeys = Math.max(0, witherKeys - 1);
            selectedWitherDoor = null;
            selectedWitherApproach = null;
            witherDoorOpenTracker.reset();
            DungeonPathGuide.clearTarget(WITHER_ROUTE_OWNER);
            doorSelectionTicks = 0;
            scanTicks = 0;
        }
        if (selectedBloodDoor != null
                && isConfirmedDoorOpen(client, selectedBloodDoor, bloodDoorOpenTracker)) {
            openedBloodDoors.add(selectedBloodDoor.toImmutable());
            bloodKeys = Math.max(0, bloodKeys - 1);
            selectedBloodDoor = null;
            selectedBloodApproach = null;
            bloodDoorOpenTracker.reset();
            DungeonPathGuide.clearTarget(BLOOD_ROUTE_OWNER);
            doorSelectionTicks = 0;
            scanTicks = 0;
        }

        BlockPos playerPosition = client.player.getBlockPos().toImmutable();
        boolean playerMoved = lastDoorSelectionPlayer == null
                || playerPosition.getManhattanDistance(lastDoorSelectionPlayer) >= 2;
        if (playerMoved) doorSelectionTicks = 0;
        if (doorSelectionTicks > 0) doorSelectionTicks--;

        if (doorSelectionTicks <= 0) {
            boolean needsWitherDoor = witherKeys > 0
                    && (ShadowMantleSettings.dungeonWitherDoorGuideEnabled
                    || ShadowMantleSettings.dungeonWitherDoorHighlightEnabled);
            boolean needsBloodDoor = bloodKeys > 0
                    && (ShadowMantleSettings.dungeonBloodDoorGuideEnabled
                    || ShadowMantleSettings.dungeonBloodDoorHighlightEnabled);

            BlockPos reachableWitherDoor = null;
            BlockPos reachableWitherApproach = null;
            if (needsWitherDoor && !doors.isEmpty()) {
                // Select cheaply here; the shared pathfinder performs the
                // single expensive reachability search for the chosen approach.
                reachableWitherDoor = findNearestDoor(
                        client.world, playerPosition, doors.stream()
                                .filter(door -> !openedWitherDoors.contains(door))
                                .filter(door -> DungeonDoorScanner.isDoorChunksLoaded(client.world, door)
                                        && DungeonDoorScanner.isDoorStructure(client.world, door)).toList());
                if (reachableWitherDoor != null) {
                    reachableWitherApproach = findDoorApproach(client.world, playerPosition, reachableWitherDoor);
                }
            }

            BlockPos reachableBloodDoor = null;
            BlockPos reachableBloodApproach = null;
            if (needsBloodDoor && !doors.isEmpty()) {
                reachableBloodDoor = findNearestDoor(client.world, playerPosition,
                        doors.stream().filter(door -> !openedBloodDoors.contains(door))
                                .filter(door -> DungeonDoorScanner.isDoorChunksLoaded(client.world, door)
                                        && DungeonDoorScanner.isDoorStructure(client.world, door)).toList());
                if (reachableBloodDoor != null) {
                    reachableBloodApproach = findDoorApproach(client.world, playerPosition, reachableBloodDoor);
                }
            }

            // Once a key selects a door, lock that selection until the door is
            // physically confirmed open. Do not release it because a scan missed
            // the door, a chunk unloaded, or the player moved and another door
            // became closer.
            boolean keepWitherDoor = needsWitherDoor && witherKeys > 0
                    && selectedWitherDoor != null
                    && !openedWitherDoors.contains(selectedWitherDoor);
            boolean keepBloodDoor = needsBloodDoor && bloodKeys > 0
                    && selectedBloodDoor != null
                    && !openedBloodDoors.contains(selectedBloodDoor);

            if (!keepWitherDoor) {
                selectedWitherDoor = needsWitherDoor ? reachableWitherDoor : null;
                selectedWitherApproach = needsWitherDoor ? reachableWitherApproach : null;
            }
            if (!keepBloodDoor) {
                selectedBloodDoor = needsBloodDoor ? reachableBloodDoor : null;
                selectedBloodApproach = needsBloodDoor ? reachableBloodApproach : null;
            }

            if (selectedWitherDoor != null
                    && ShadowMantleSettings.dungeonWitherDoorGuideEnabled) {
                DungeonPathGuide.setTarget(WITHER_ROUTE_OWNER, "WITHER DOOR",
                        selectedWitherApproach, 100);
            } else {
                DungeonPathGuide.clearTarget(WITHER_ROUTE_OWNER);
            }

            if (selectedBloodDoor != null
                    && ShadowMantleSettings.dungeonBloodDoorGuideEnabled) {
                DungeonPathGuide.setTarget(BLOOD_ROUTE_OWNER, "BLOOD DOOR",
                        selectedBloodApproach, 110);
            } else {
                DungeonPathGuide.clearTarget(BLOOD_ROUTE_OWNER);
            }

            lastDoorSelectionPlayer = playerPosition;
            doorSelectionTicks = 40;
        }
    }

    /**
     * Select the closest floor-level approach tile around a 3x3x4 door.
     * A single route search is then performed by DungeonPathGuide.
     */
    private static BlockPos findNearestDoor(
            World world, BlockPos player, java.util.Collection<BlockPos> candidates) {
        BlockPos bestDoor = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (BlockPos door : candidates) {
            BlockPos approach = findDoorApproach(world, player, door);
            if (approach == null) continue;
            double dx = approach.getX() - player.getX();
            double dz = approach.getZ() - player.getZ();
            double dy = approach.getY() + 0.5 - player.getY();
            double distance = dx * dx + dz * dz + dy * dy * 2.0;
            if (distance < bestDistance) {
                bestDistance = distance;
                bestDoor = door.toImmutable();
            }
        }
        return bestDoor;
    }

    private static BlockPos findDoorApproach(World world, BlockPos player, BlockPos door) {
        BlockPos[] approaches = {
                door.add(-1, 0, 1), door.add(DungeonDoorScanner.DOOR_WIDTH, 0, 1),
                door.add(1, 0, -1), door.add(1, 0, DungeonDoorScanner.DOOR_WIDTH)
        };
        BlockPos best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (BlockPos approach : approaches) {
            if (!DungeonPathGuide.isWalkable(world, approach)) continue;
            double dx = approach.getX() - player.getX();
            double dz = approach.getZ() - player.getZ();
            double dy = approach.getY() + 0.5 - player.getY();
            double distance = dx * dx + dz * dz + dy * dy * 2.0;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = approach.toImmutable();
            }
        }
        return best;
    }

    /**
     * Legacy Fakepixel exposes dropped keys as named armor stands. A key entity
     * disappearing from a still-loaded chunk is treated as a pickup, including
     * pickups by teammates elsewhere in the currently loaded dungeon.
     */
    private void updateGroundKeyPickups(MinecraftClient client) {
        Box scanBox = client.player.getBoundingBox().expand(SCAN_RADIUS, 16.0, SCAN_RADIUS);
        Set<UUID> visibleKeys = new HashSet<>();

        ArmorStandEntity nearestKey = null;
        double nearestKeyDistance = Double.POSITIVE_INFINITY;
        for (ArmorStandEntity stand : client.world.getEntitiesByClass(
                ArmorStandEntity.class,
                scanBox,
                entity -> !entity.isRemoved() && entity.getCustomName() != null
        )) {
            String name = stripFormatting(stand.getCustomName().getString())
                    .trim().toLowerCase(Locale.ROOT);
            KeyKind kind = name.equals("wither key") ? KeyKind.WITHER
                    : name.equals("blood key") ? KeyKind.BLOOD : null;
            if (kind == null) continue;

            UUID uuid = stand.getUuid();
            BlockPos keyPosition = stand.getBlockPos().toImmutable();
            visibleKeys.add(uuid);
            groundKeys.put(uuid, new GroundKey(kind, keyPosition));
            double dx = stand.getX() - client.player.getX();
            double dy = stand.getY() - client.player.getY();
            double dz = stand.getZ() - client.player.getZ();
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < nearestKeyDistance) {
                nearestKeyDistance = distance;
                nearestKey = stand;
            }
        }

        boolean keyGuideEnabled = ShadowMantleSettings.dungeonWitherDoorGuideEnabled
                || ShadowMantleSettings.dungeonBloodDoorGuideEnabled;
        if (keyGuideEnabled && nearestKey != null) {
            KeyKind kind = groundKeys.get(nearestKey.getUuid()).kind();
            DungeonPathGuide.setTarget(KEY_ROUTE_OWNER,
                    kind == KeyKind.WITHER ? "WITHER KEY" : "BLOOD KEY",
                    nearestKey.getBlockPos().down(), 125);
        } else {
            DungeonPathGuide.clearTarget(KEY_ROUTE_OWNER);
        }

        Iterator<Map.Entry<UUID, GroundKey>> iterator = groundKeys.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, GroundKey> entry = iterator.next();
            if (visibleKeys.contains(entry.getKey())) continue;

            GroundKey key = entry.getValue();
            if (client.world.getEntity(entry.getKey()) != null) continue;
            if (!client.world.isChunkLoaded(
                    Math.floorDiv(key.position().getX(), 16),
                    Math.floorDiv(key.position().getZ(), 16))) continue;

            // The key entity disappeared while its chunk remained loaded. This
            // also catches a teammate picking it up outside our immediate reach.
            if (key.kind() == KeyKind.WITHER && witherMessageGrace == 0) {
                witherKeys = Math.min(MAX_TRACKED_KEYS, witherKeys + 1);
                witherKeyNoticeTicks = 50;
                doorSelectionTicks = 0;
                scanTicks = 0;
            } else if (key.kind() == KeyKind.BLOOD && bloodMessageGrace == 0) {
                bloodKeys = Math.min(MAX_TRACKED_KEYS, bloodKeys + 1);
                bloodKeyNoticeTicks = 50;
                doorSelectionTicks = 0;
                scanTicks = 0;
            }
            iterator.remove();
        }
    }

    private boolean isConfirmedDoorOpen(
            MinecraftClient client, BlockPos door, DoorOpenTracker tracker) {
        if (door == null || !DungeonDoorScanner.isDoorChunksLoaded(client.world, door)) {
            tracker.reset();
            return false;
        }
        if (DungeonDoorScanner.isDoorStructure(client.world, door)) {
            tracker.reset();
            return false;
        }
        if (!door.equals(tracker.door)) {
            tracker.door = door.toImmutable();
            tracker.mismatchTicks = 0;
        }
        return ++tracker.mismatchTicks >= OPEN_CONFIRM_TICKS;
    }

    public void renderDoorHighlights(WorldRenderContext context) {
        if (!active) return;

        boolean bloodSelected = ShadowMantleSettings.dungeonBloodDoorHighlightEnabled
                && bloodKeys > 0 && selectedBloodDoor != null;
        boolean witherSelected = ShadowMantleSettings.dungeonWitherDoorHighlightEnabled
                && witherKeys > 0 && selectedWitherDoor != null;
        if (!bloodSelected && !witherSelected) return;

        DungeonWorldOverlay.render(context, lines -> {
            if (bloodSelected) {
                DungeonWorldOverlay.drawBox(lines,
                        new Box(selectedBloodDoor.getX() - 0.025,
                                selectedBloodDoor.getY() - 0.025,
                                selectedBloodDoor.getZ() - 0.025,
                                selectedBloodDoor.getX() + DungeonDoorScanner.DOOR_WIDTH + 0.025,
                                selectedBloodDoor.getY() + DungeonDoorScanner.DOOR_HEIGHT + 0.025,
                                selectedBloodDoor.getZ() + DungeonDoorScanner.DOOR_WIDTH + 0.025),
                        0xFFFF4242);
            }
            if (witherSelected) {
                DungeonWorldOverlay.drawBox(lines,
                        new Box(selectedWitherDoor.getX() - 0.025,
                                selectedWitherDoor.getY() - 0.025,
                                selectedWitherDoor.getZ() - 0.025,
                                selectedWitherDoor.getX() + DungeonDoorScanner.DOOR_WIDTH + 0.025,
                                selectedWitherDoor.getY() + DungeonDoorScanner.DOOR_HEIGHT + 0.025,
                                selectedWitherDoor.getZ() + DungeonDoorScanner.DOOR_WIDTH + 0.025),
                        0xFF36FF72);
            }
        });
    }

    public int renderHud(MinecraftClient client,
                         net.minecraft.client.gui.DrawContext context) {
        int y = 54;
        if (client == null || client.textRenderer == null) return y;
        int centerX = client.getWindow().getScaledWidth() / 2;

        if (witherKeyNoticeTicks > 0) {
            drawKeyNotice(client, context, "Wither key obtained",
                    centerX, y, 0xFFFFD27A);
            y += 42;
        }
        if (bloodKeyNoticeTicks > 0) {
            drawKeyNotice(client, context, "Blood key obtained",
                    centerX, y, 0xFFFF6969);
            y += 42;
        }
        return y;
    }

    private static void drawKeyNotice(MinecraftClient client,
                                      net.minecraft.client.gui.DrawContext context,
                                      String message, int centerX, int y, int color) {
        String title = "DUNGEON KEY ACQUIRED";
        int panelWidth = 248;
        int left = centerX - panelWidth / 2;
        int titleWidth = client.textRenderer.getWidth(title);
        int subtitleWidth = client.textRenderer.getWidth(message);
        int top = y;

        context.fill(left, top - 5, left + panelWidth, top + 33, 0xE5101218);
        context.fill(left, top - 5, left + panelWidth, top - 3, color);
        context.drawTextWithShadow(client.textRenderer, Text.literal(title),
                centerX - titleWidth / 2, top + 2, color);
        context.drawTextWithShadow(client.textRenderer, Text.literal(message),
                centerX - subtitleWidth / 2, top + 17, 0xFFFFFFFF);
    }

    private static boolean isPickupMessage(String line) {
        return line.contains("picked up") || line.contains("picked")
                || line.contains("collected") || line.contains("obtained")
                || line.contains("received") || line.contains("found");
    }

    private void leaveDungeon() {
        active = false;
        witherKeys = 0;
        bloodKeys = 0;
        witherMessageGrace = 0;
        bloodMessageGrace = 0;
        witherKeyNoticeTicks = 0;
        bloodKeyNoticeTicks = 0;
        doorSelectionTicks = 0;
        lastDoorSelectionPlayer = null;
        scanTicks = 0;
        selectedWitherDoor = null;
        selectedBloodDoor = null;
        selectedWitherApproach = null;
        selectedBloodApproach = null;
        doors.clear();
        openedWitherDoors.clear();
        openedBloodDoors.clear();
        witherDoorOpenTracker.reset();
        bloodDoorOpenTracker.reset();
        groundKeys.clear();
        currentWorld = null;
        DungeonPathGuide.clearTarget(WITHER_ROUTE_OWNER);
        DungeonPathGuide.clearTarget(BLOOD_ROUTE_OWNER);
        DungeonPathGuide.clearTarget(KEY_ROUTE_OWNER);
    }

    public void reset() {
        leaveDungeon();
    }

    private static String stripFormatting(String value) {
        return value == null ? "" : value.replaceAll("§.", "");
    }

    private enum KeyKind { WITHER, BLOOD }

    private record GroundKey(KeyKind kind, BlockPos position) {
    }

    private static final class DoorOpenTracker {
        private BlockPos door;
        private int mismatchTicks;

        private boolean isPending(BlockPos candidate) {
            return candidate != null && candidate.equals(door) && mismatchTicks > 0;
        }

        private void reset() {
            door = null;
            mismatchTicks = 0;
        }
    }
}

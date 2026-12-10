package com.keilory.shadowmantle.core.feature;

import com.keilory.shadowmantle.mixin.PlayerListHudAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.item.FilledMapItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.map.MapDecoration;
import net.minecraft.item.map.MapState;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Central dungeon-room detector.
 *
 * Room identity is derived from the Hypixel 32x32 physical grid and dimension.
 * The held dungeon map supplies authoritative room-category evidence when it
 * is available; entity/chat signals are conservative fallbacks. A room change
 * is surfaced as a one-shot event so puzzle solvers can invalidate snapshots.
 */
public final class DungeonRoomClassifier {
    private static final List<String> BOSS_NAMES = List.of(
            "bonzo", "scarf", "professor", "thorn", "livid", "sadan",
            "maxor", "storm", "goldor", "necron", "wither king", "watcher");
    private static final List<String> MINIBOSS_NAMES = List.of(
            "shadow assassin", "lost adventurer", "frozen adventurer",
            "angry archaeologist", "king midas", "diamond guy");
    private static final Pattern FLOOR_PATTERN = Pattern.compile(
            "(?i)\\b(?:Master Mode\\s*)?M([1-7])|\\bF([1-7])|\\bFloor\\s*([1-7])\\b|(\\bEntrance\\b)");
    private static final Pattern ENTRANCE_FLOOR_MESSAGE_PATTERN = Pattern.compile(
            "(?i)\\bthrough\\s+the\\s+Entrance\\b");

    private static final int MAP_SIZE = 128;
    private static final int MAP_PIXELS = MAP_SIZE * MAP_SIZE;
    private static final int ROOM_REFRESH_TICKS = 20;
    private static final int FLOOR_REFRESH_TICKS = 40;
    private static final int EXIT_GRACE_TICKS = 5;

    private String dimension = "";
    private String floor = "UNKNOWN";
    private BlockPos roomCorner;
    private String roomIdentity = "";
    private DungeonRoomContext.Type type = DungeonRoomContext.Type.UNKNOWN;
    private String label = "Unknown";
    private double confidence;
    private boolean bossChatSeen;
    private int refreshTicks;
    private int floorRefreshTicks;
    private int stableTicks;
    private int outsideTicks;
    private long revision;
    private long tick;
    private boolean roomChanged;
    private DungeonRoomContext context = DungeonRoomContext.outside(0, 0);

    public void onGameMessage(Text message) {
        if (message == null) return;
        String line = normalize(message.getString());
        if (ENTRANCE_FLOOR_MESSAGE_PATTERN.matcher(line).find()) {
            floor = "Entrance";
            floorRefreshTicks = FLOOR_REFRESH_TICKS;
            updateContext();
        }
        if (isPuzzleSignal(line) && roomCorner != null) {
            setEvidence(DungeonRoomContext.Type.PUZZLE, "Puzzle", 0.99);
            refreshTicks = 0;
            updateContext();
        }
        if (isWatcherBossMessage(line)) {
            bossChatSeen = true;
            refreshTicks = 0;
        }
    }

    /**
     * Updates the current room snapshot once per client tick before other dungeon features run.
     * A changed room is published immediately in ACQUIRING state; it becomes
     * ACTIVE after a second consistent observation.
     */
    public void tick(MinecraftClient client) {
        tick++;
        roomChanged = false;

        if (client == null || client.player == null || client.world == null) {
            leaveDungeon();
            return;
        }

        if (!DungeonMobGlow.isDungeonArea(client)) {
            outsideTicks++;
            if (context.isInRoom() && outsideTicks < EXIT_GRACE_TICKS) {
                updateContext();
                return;
            }
            leaveDungeon();
            return;
        }
        outsideTicks = 0;

        String currentDimension = client.world.getRegistryKey().getValue().toString();
        BlockPos candidateCorner = DungeonRoomTransform.physicalCorner(
                client.player.getBlockPos()).toImmutable();
        boolean physicalCellChanged = !currentDimension.equals(dimension)
                || roomCorner == null || !candidateCorner.equals(roomCorner);
        if (physicalCellChanged) {
            MapEvidence locationEvidence = findMapEvidence(client, candidateCorner, currentDimension);
            String nextIdentity = locationEvidence == null
                    ? currentDimension + ":" + candidateCorner.getX() + ":" + candidateCorner.getZ()
                    : locationEvidence.roomIdentity();
            boolean logicalRoomChanged = !currentDimension.equals(dimension)
                    || roomIdentity.isBlank() || !nextIdentity.equals(roomIdentity);

            dimension = currentDimension;
            roomCorner = candidateCorner;
            roomIdentity = nextIdentity;
            if (logicalRoomChanged) {
                stableTicks = 0;
                bossChatSeen = false;
                type = DungeonRoomContext.Type.UNKNOWN;
                label = "Unknown";
                confidence = 0.0;
                refreshTicks = 0;
                floor = detectFloor(client);
                floorRefreshTicks = FLOOR_REFRESH_TICKS;
                revision++;
                roomChanged = true;
            }
        }
        stableTicks++;

        if (--floorRefreshTicks <= 0) {
            floorRefreshTicks = FLOOR_REFRESH_TICKS;
            String detectedFloor = detectFloor(client);
            if (!"UNKNOWN".equals(detectedFloor)) floor = detectedFloor;
        }

        if (refreshTicks > 0) {
            refreshTicks--;
            updateContext();
            return;
        }
        refreshTicks = ROOM_REFRESH_TICKS;

        Box bounds = new Box(roomCorner.getX(), client.world.getBottomY(), roomCorner.getZ(),
                roomCorner.getX() + 32.0,
                client.world.getBottomY() + client.world.getHeight(),
                roomCorner.getZ() + 32.0);
        List<LivingEntity> entities = client.world.getEntitiesByClass(
                LivingEntity.class, bounds, entity -> !entity.isRemoved() && entity.isAlive());

        boolean bloodMob = false;
        boolean boss = bossChatSeen;
        boolean miniboss = false;
        boolean fairy = false;
        boolean combatMob = false;
        for (LivingEntity entity : entities) {
            String rawName = entity.getName().getString();
            String name = normalize(rawName);
            if (DungeonMobGlow.isBloodRoomMobName(rawName)) bloodMob = true;
            if (containsAny(name, BOSS_NAMES)) boss = true;
            if (containsAny(name, MINIBOSS_NAMES)) miniboss = true;
            if (name.contains("fairy")) fairy = true;
            if (entity instanceof HostileEntity) combatMob = true;
        }

        List<ArmorStandEntity> nameplates = client.world.getEntitiesByClass(
                ArmorStandEntity.class, bounds,
                stand -> !stand.isRemoved() && stand.getCustomName() != null);
        for (ArmorStandEntity stand : nameplates) {
            String name = normalize(stand.getCustomName().getString());
            if (containsAny(name, BOSS_NAMES)) boss = true;
            if (containsAny(name, MINIBOSS_NAMES)) miniboss = true;
            if (name.contains("fairy")) fairy = true;
        }

        MapEvidence mapEvidence = findMapEvidence(client, roomCorner, dimension);
        // The map may become available after the player first enters the room.
        // Upgrade the fallback physical-cell key once a reliable logical
        // multi-segment identity can be derived, and invalidate stale snapshots.
        if (mapEvidence != null && !mapEvidence.roomIdentity().equals(roomIdentity)) {
            roomIdentity = mapEvidence.roomIdentity();
            revision++;
            roomChanged = true;
        }
        if (mapEvidence != null && mapEvidence.type() != DungeonRoomContext.Type.ROOM) {
            // The map category is authoritative for fixed room types (puzzle, trap, blood, etc.).
            setEvidence(mapEvidence.type(), labelFor(mapEvidence.type()), 1.0);
        } else if (bloodMob) {
            setEvidence(DungeonRoomContext.Type.BLOOD, "Blood Room", 0.99);
        } else if (boss) {
            setEvidence(DungeonRoomContext.Type.BOSS, "Boss", 0.98);
        } else if (miniboss) {
            setEvidence(DungeonRoomContext.Type.MINIBOSS, "Mini-boss", 0.96);
        } else if (fairy) {
            setEvidence(DungeonRoomContext.Type.FAIRY, "Fairy", 0.95);
        } else if (mapEvidence != null) {
            // Generic map rooms must not erase a more specific entity/chat classification.
            setEvidence(mapEvidence.type(), labelFor(mapEvidence.type()), 0.80);
        } else if (type == DungeonRoomContext.Type.UNKNOWN) {
            String fallback = classifyEvidence(false, false, false, false,
                    false, combatMob);
            if ("Puzzle".equals(fallback)) {
                setEvidence(DungeonRoomContext.Type.PUZZLE, "Puzzle", 0.92);
            } else if ("Combat".equals(fallback)) {
                setEvidence(DungeonRoomContext.Type.ROOM, "Combat", 0.65);
            } else {
                setEvidence(DungeonRoomContext.Type.UNKNOWN, "Unclassified", 0.0);
            }
        }

        updateContext();
    }

    static boolean shouldReplaceEvidence(DungeonRoomContext.Type currentType,
                                         double currentConfidence,
                                         DungeonRoomContext.Type nextType,
                                         double nextConfidence) {
        if (nextType == null || nextType == DungeonRoomContext.Type.UNKNOWN) {
            return currentType == null || currentType == DungeonRoomContext.Type.UNKNOWN;
        }
        return currentType == null || currentType == DungeonRoomContext.Type.UNKNOWN
                || nextType == currentType || nextConfidence > currentConfidence;
    }

    private void setEvidence(DungeonRoomContext.Type nextType, String nextLabel,
                             double nextConfidence) {
        if (!shouldReplaceEvidence(type, confidence, nextType, nextConfidence)) return;
        type = nextType;
        label = nextLabel;
        confidence = nextConfidence;
    }

    private void updateContext() {
        DungeonRoomContext.Status status = roomCorner == null
                ? DungeonRoomContext.Status.OUTSIDE_DUNGEON
                : stableTicks >= 2
                ? DungeonRoomContext.Status.ACTIVE
                : DungeonRoomContext.Status.ACQUIRING;
        context = new DungeonRoomContext(status, dimension, floor, roomCorner,
                type, label, confidence, roomIdentity, revision, tick);
    }

    private void leaveDungeon() {
        outsideTicks = 0;
        if (context.isInRoom()) {
            revision++;
            roomChanged = true;
        }
        dimension = "";
        floor = "UNKNOWN";
        roomCorner = null;
        roomIdentity = "";
        type = DungeonRoomContext.Type.UNKNOWN;
        label = "Unknown";
        confidence = 0.0;
        bossChatSeen = false;
        refreshTicks = 0;
        floorRefreshTicks = 0;
        stableTicks = 0;
        context = DungeonRoomContext.outside(revision, tick);
    }

    private static MapEvidence findMapEvidence(MinecraftClient client,
                                               BlockPos physicalCorner,
                                               String dimension) {
        for (int slot = 0; slot < client.player.getInventory().size(); slot++) {
            ItemStack stack = client.player.getInventory().getStack(slot);
            if (!(stack.getItem() instanceof FilledMapItem)) continue;

            MapState map;
            try {
                map = FilledMapItem.getMapState(stack, client.world);
            } catch (RuntimeException ignored) {
                continue;
            }
            if (map == null || map.colors == null || map.colors.length < MAP_PIXELS) continue;

            MapPixel playerPixel = findPlayerPixel(map, client);
            if (playerPixel == null) continue;
            DungeonRoomMapLocator.Location location = DungeonRoomMapLocator.locate(
                    map.colors, playerPixel.x(), playerPixel.z());
            if (location == null) continue;

            DungeonRoomContext.Type roomType = typeForMapColor(location.roomColor());
            if (roomType == DungeonRoomContext.Type.UNKNOWN) continue;

            int anchorX = physicalCorner.getX() - location.offsetX() * 32;
            int anchorZ = physicalCorner.getZ() - location.offsetZ() * 32;
            String logicalRoomIdentity = dimension + ":" + anchorX + ":" + anchorZ;
            return new MapEvidence(roomType, location.roomColor(), logicalRoomIdentity);
        }
        return null;
    }

    /**
     * Selects the local player's map icon. FRAME decorations locate item frames,
     * not the player, and must never take precedence over PLAYER decorations.
     * Multiplayer maps can contain several player icons, so an icon with a
     * matching local username/display name is required when the marker is named.
     */
    private static MapPixel findPlayerPixel(MapState map, MinecraftClient client) {
        List<MapDecoration> playerMarkers = new ArrayList<>();
        List<String> markerNames = new ArrayList<>();
        for (MapDecoration decoration : map.getDecorations()) {
            String path = decoration.getAssetId().getPath().toLowerCase(Locale.ROOT);
            if (!path.equals("player") && !path.startsWith("player_")) continue;
            playerMarkers.add(decoration);
            markerNames.add(decoration.name().map(Text::getString).orElse(""));
        }

        int selected = selectLocalPlayerMarker(markerNames,
                client.player.getName().getString(),
                client.player.getDisplayName().getString());
        if (selected < 0) return null;

        MapDecoration marker = playerMarkers.get(selected);
        int x = (marker.x() >> 1) + 64;
        int z = (marker.z() >> 1) + 64;
        if (x < 0 || x >= MAP_SIZE || z < 0 || z >= MAP_SIZE) return null;
        return new MapPixel(x, z);
    }

    /**
     * Returns the unique marker matching the local player. A sole unnamed
     * marker is safe to use as a legacy fallback; a named non-match or an
     * ambiguous group of unnamed markers remains unknown.
     */
    static int selectLocalPlayerMarker(List<String> markerNames,
                                       String playerName, String displayName) {
        if (markerNames == null || markerNames.isEmpty()) return -1;
        String username = normalize(playerName);
        String renderedName = normalize(displayName);
        int match = -1;
        for (int i = 0; i < markerNames.size(); i++) {
            String markerName = normalize(markerNames.get(i));
            if (markerName.isBlank()) continue;
            if ((!username.isBlank() && markerName.equals(username))
                    || (!renderedName.isBlank() && markerName.equals(renderedName))) {
                if (match >= 0) return -1;
                match = i;
            }
        }
        if (match >= 0) return match;
        return markerNames.size() == 1 && normalize(markerNames.get(0)).isBlank() ? 0 : -1;
    }

    static DungeonRoomContext.Type typeForMapColor(int color) {
        return switch (color) {
            case 30 -> DungeonRoomContext.Type.ENTRANCE;
            case 63 -> DungeonRoomContext.Type.ROOM;
            case 66 -> DungeonRoomContext.Type.PUZZLE;
            case 62 -> DungeonRoomContext.Type.TRAP;
            case 74 -> DungeonRoomContext.Type.MINIBOSS;
            case 82 -> DungeonRoomContext.Type.FAIRY;
            case 18 -> DungeonRoomContext.Type.BLOOD;
            default -> DungeonRoomContext.Type.UNKNOWN;
        };
    }

    private static String labelFor(DungeonRoomContext.Type type) {
        return switch (type) {
            case ENTRANCE -> "Entrance";
            case ROOM -> "Room";
            case PUZZLE -> "Puzzle";
            case TRAP -> "Trap";
            case MINIBOSS -> "Mini-boss";
            case FAIRY -> "Fairy";
            case BLOOD -> "Blood Room";
            case BOSS -> "Boss";
            case UNKNOWN -> "Unclassified";
        };
    }

    private String detectFloor(MinecraftClient client) {
        PlayerListHud hud = client.inGameHud.getPlayerListHud();
        if (!(hud instanceof PlayerListHudAccessor accessor)) return "UNKNOWN";

        StringBuilder text = new StringBuilder();
        appendText(text, accessor.fakePixel$getHeader());
        appendText(text, accessor.fakePixel$getFooter());
        List<PlayerListEntry> entries = accessor.fakePixel$collectPlayerEntries();
        for (PlayerListEntry entry : entries) {
            appendText(text, hud.getPlayerName(entry));
            appendText(text, entry.getDisplayName());
        }

        Scoreboard scoreboard = client.world.getScoreboard();
        ScoreboardObjective sidebar = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (sidebar != null) {
            appendText(text, sidebar.getDisplayName());
            for (ScoreboardEntry entry : scoreboard.getScoreboardEntries(sidebar)) {
                if (entry.hidden()) continue;
                appendText(text, entry.name());
                appendText(text, entry.display());
            }
        }
        return parseFloor(text.toString());
    }

    static boolean isPuzzleSignal(String message) {
        String line = normalize(message);
        return line.contains("puzzle solved!") || line.contains("puzzle failed!");
    }

    static boolean isWatcherBossMessage(String message) {
        return normalize(message).startsWith("[boss] the watcher:");
    }

    static String parseFloor(String text) {
        Matcher matcher = FLOOR_PATTERN.matcher(text == null ? "" : text);
        if (!matcher.find()) return "UNKNOWN";
        if (matcher.group(1) != null) return "M" + matcher.group(1);
        if (matcher.group(2) != null) return "F" + matcher.group(2);
        if (matcher.group(3) != null) return "F" + matcher.group(3);
        if (matcher.group(4) != null) return "Entrance";
        return "UNKNOWN";
    }

    private static void appendText(StringBuilder target, Text value) {
        if (value != null) target.append(' ').append(value.getString().replaceAll("§.", ""));
    }

    static String classifyEvidence(boolean blood, boolean boss, boolean miniboss,
                                   boolean fairy, boolean puzzle, boolean combat) {
        if (blood) return "Blood Room";
        if (boss) return "Boss";
        if (miniboss) return "Mini-boss";
        if (fairy) return "Fairy";
        if (puzzle) return "Puzzle";
        if (combat) return "Combat";
        return "Unclassified";
    }

    private static boolean containsAny(String value, List<String> needles) {
        for (String needle : needles) {
            if (value.contains(needle)) return true;
        }
        return false;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.replaceAll("§.", "")
                .toLowerCase(Locale.ROOT).trim();
    }

    public boolean consumeRoomChanged() {
        boolean changed = roomChanged;
        roomChanged = false;
        return changed;
    }

    public DungeonRoomContext context() {
        return context;
    }

    public String label() {
        return label;
    }

    public void reset() {
        revision++;
        dimension = "";
        floor = "UNKNOWN";
        roomCorner = null;
        roomIdentity = "";
        type = DungeonRoomContext.Type.UNKNOWN;
        label = "Unknown";
        confidence = 0.0;
        bossChatSeen = false;
        refreshTicks = 0;
        floorRefreshTicks = 0;
        stableTicks = 0;
        outsideTicks = 0;
        roomChanged = false;
        context = DungeonRoomContext.outside(revision, tick);
    }

    private record MapPixel(int x, int z) {
    }

    private record MapEvidence(DungeonRoomContext.Type type, int mapColor, String roomIdentity) {
    }
}

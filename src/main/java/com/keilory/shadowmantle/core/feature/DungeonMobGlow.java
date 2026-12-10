package com.keilory.shadowmantle.core.feature;

import com.keilory.shadowmantle.config.ShadowMantleSettings;

import com.keilory.shadowmantle.mixin.PlayerListHudAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.text.Text;
import net.minecraft.world.World;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Resolves Hypixel-like dungeon nameplate armor stands to their real living entity.
 *
 * A marker armor stand is positioned directly above its real entity. Once that
 * relationship is proven, the pair receives a persistent internal Glow_Id.
 * Only starred nameplates are eligible for a glow pair.
 */
public final class DungeonMobGlow {
    private static final double ARMOR_STAND_HORIZONTAL_RADIUS = 32.0;
    private static final double ARMOR_STAND_VERTICAL_RADIUS = 16.0;
    private static final double XZ_MATCH_TOLERANCE = 0.05;
    private static final double MIN_VERTICAL_OFFSET = 0.5;
    private static final double MAX_VERTICAL_OFFSET = 3.0;
    private static final Pattern DUNGEON_AREA_MARKER = Pattern.compile(
            "(?im)^\\s*Area\\s*:\\s*Dungeon\\s*$");
    private static final Pattern DUNGEON_TAB_MARKER = Pattern.compile(
            "(?im)^\\s*Dungeon\\s*:\\s*(?:The\\s+)?Catacombs"
                    + "(?:\\s*\\(\\s*(?:F[1-7]|M[1-7])\\s*\\))?\\s*$");
    private static final String STAR_MARKER = "✮";

    /** ArmorStand UUID -> persistent Glow_Id. */
    private static final Map<UUID, Long> STAND_GLOW_IDS = new HashMap<>();
    /** LivingEntity UUID -> persistent Glow_Id. */
    private static final Map<UUID, Long> MOB_GLOW_IDS = new HashMap<>();
    /** Glow_Id -> resolved living entity UUID. */
    private static final Map<Long, UUID> GLOW_ID_TO_MOB = new HashMap<>();
    /** Glow_Id -> resolved armor stand UUID. */
    private static final Map<Long, UUID> GLOW_ID_TO_STAND = new HashMap<>();

    private static long nextGlowId = 1L;
    private static int scanCooldownTicks;
    private static RegistryKey<World> resolvedWorld;
    private static boolean dungeonAreaActive;
    private static final Set<UUID> BLOOD_ROOM_MOB_IDS = new HashSet<>();
    private static final Set<UUID> LOST_ADVENTURER_IDS = new HashSet<>();
    private static final String[] BLOOD_ROOM_MOB_NAMES = {
            "Revoker", "Psycho", "Reaper", "Cannibal", "Mute", "Ooze",
            "Putrid", "Freak", "Leech", "Tear", "Parasite", "Flamer",
            "Skull", "Mr. Dead", "Vader", "Frost", "Walker", "Wandering Soul",
            "Bonzo", "Scarf", "Livid"
    };
    /** Real, connected party players currently loaded in this dungeon instance. */
    private static final Set<UUID> DUNGEON_ALLY_IDS = new HashSet<>();

    private DungeonMobGlow() {
    }

    /**
     * Resolves starred marker stands only while the tab identifies a Catacombs dungeon.
     * Once a stand/entity pair is found, that pair is frozen and is never
     * replaced by a different nearby entity during subsequent client ticks.
     */
    public static void update(MinecraftClient client) {
        if (!ShadowMantleSettings.dungeonMobsEnabled
                && !ShadowMantleSettings.dungeonBloodRoomMobHighlightEnabled
                && !ShadowMantleSettings.dungeonAllyHighlightEnabled) {
            clear();
            dungeonAreaActive = false;
            return;
        }
        if (client == null || client.world == null || client.player == null) {
            clear();
            dungeonAreaActive = false;
            return;
        }

        RegistryKey<World> world = client.world.getRegistryKey();
        if (!world.equals(resolvedWorld)) {
            clear();
            resolvedWorld = world;
            scanCooldownTicks = 0;
        }
        if (scanCooldownTicks > 0) {
            scanCooldownTicks--;
            return;
        }
        scanCooldownTicks = 4;

        boolean inDungeon = isDungeonArea(client);
        if (!inDungeon) {
            if (dungeonAreaActive) clear();
            dungeonAreaActive = false;
            scanCooldownTicks = 4;
            return;
        }
        dungeonAreaActive = true;

        List<ArmorStandEntity> namedNpcMarkers = client.world.getEntitiesByClass(
                ArmorStandEntity.class,
                client.player.getBoundingBox().expand(ARMOR_STAND_HORIZONTAL_RADIUS,
                        ARMOR_STAND_VERTICAL_RADIUS, ARMOR_STAND_HORIZONTAL_RADIUS),
                stand -> !stand.isRemoved() && stand.getCustomName() != null
        );
        List<ArmorStandEntity> stands = namedNpcMarkers.stream()
                .filter(stand -> stand.isMarker() && containsStarMarker(stand.getCustomName()))
                .toList();

        List<LivingEntity> entities = client.world.getEntitiesByClass(
                LivingEntity.class,
                client.player.getBoundingBox().expand(ARMOR_STAND_HORIZONTAL_RADIUS, ARMOR_STAND_VERTICAL_RADIUS, ARMOR_STAND_HORIZONTAL_RADIUS),
                entity -> !entity.isRemoved()
                        && !(entity instanceof ArmorStandEntity)
                        && (entity instanceof HostileEntity || entity instanceof PlayerEntity)
        );

        DUNGEON_ALLY_IDS.clear();
        LOST_ADVENTURER_IDS.clear();
        for (LivingEntity entity : entities) {
            if (entity instanceof PlayerEntity player
                    && isLostAdventurerName(player.getName().getString())) {
                LOST_ADVENTURER_IDS.add(player.getUuid());
            }
        }
        if (ShadowMantleSettings.dungeonAllyHighlightEnabled
                && client.getNetworkHandler() != null) {
            Map<UUID, PlayerListEntry> connectedPlayers = new HashMap<>();
            for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
                connectedPlayers.put(entry.getProfile().id(), entry);
            }

            // Dungeon NPCs are often PlayerEntity instances too. Their marker
            // armor stands and lack of real player armor distinguish them from
            // actual party members. Do not identify allies by entity type alone.
            for (LivingEntity entity : entities) {
                if (!(entity instanceof PlayerEntity player)
                        || player == client.player
                        || !player.isAlive()
                        || player.isSpectator()
                        || MOB_GLOW_IDS.containsKey(player.getUuid())
                        || BLOOD_ROOM_MOB_IDS.contains(player.getUuid())
                        || LOST_ADVENTURER_IDS.contains(player.getUuid())
                        || isDungeonNpcPlayerName(player.getName().getString())) {
                    continue;
                }

                PlayerListEntry entry = connectedPlayers.get(player.getUuid());
                if (entry == null || !hasRealPlayerArmor(player)) {
                    continue;
                }

                boolean hasNpcNameplate = namedNpcMarkers.stream()
                        .anyMatch(stand -> isValidMatch(stand, player));
                if (!hasNpcNameplate) {
                    DUNGEON_ALLY_IDS.add(player.getUuid());
                }
            }
        }

        Set<UUID> claimedEntities = new HashSet<>(MOB_GLOW_IDS.keySet());
        Set<UUID> claimedStands = new HashSet<>(STAND_GLOW_IDS.keySet());

        for (ArmorStandEntity stand : stands) {
            UUID standUuid = stand.getUuid();
            if (claimedStands.contains(standUuid)) continue;

            LivingEntity best = null;
            double bestVerticalDistance = Double.MAX_VALUE;

            for (LivingEntity entity : entities) {
                if (claimedEntities.contains(entity.getUuid())) continue;
                if (!isValidMatch(stand, entity)) continue;

                double verticalOffset = stand.getY() - entity.getY();
                if (verticalOffset < bestVerticalDistance) {
                    bestVerticalDistance = verticalOffset;
                    best = entity;
                }
            }

            if (best != null) {
                createGlowPair(stand, best);
                claimedStands.add(standUuid);
                claimedEntities.add(best.getUuid());
            }
        }
    }

    public static boolean isDungeonArea(MinecraftClient client) {
        PlayerListHud playerListHud = client.inGameHud.getPlayerListHud();
        if (!(playerListHud instanceof PlayerListHudAccessor accessor)) return false;

        String header = textString(accessor.fakePixel$getHeader());
        String footer = textString(accessor.fakePixel$getFooter());
        if (containsDungeonMarker(header) || containsDungeonMarker(footer)) return true;

        List<PlayerListEntry> entries = accessor.fakePixel$collectPlayerEntries();
        for (PlayerListEntry entry : entries) {
            String renderedName = textString(playerListHud.getPlayerName(entry));
            String displayName = textString(entry.getDisplayName());
            if (containsDungeonMarker(renderedName) || containsDungeonMarker(displayName)) return true;
        }

        return false;
    }

    static boolean containsDungeonMarker(String value) {
        if (value == null || value.isBlank()) return false;
        String normalized = value.replaceAll("§.", "").replace((char) 160, ' ');
        return DUNGEON_AREA_MARKER.matcher(normalized).find()
                || DUNGEON_TAB_MARKER.matcher(normalized).find();
    }

    private static boolean containsStarMarker(Text text) {
        return containsStarMarker(textString(text));
    }

    private static boolean containsStarMarker(String value) {
        return value.replaceAll("§.", "").contains(STAR_MARKER);
    }

    private static String textString(Text text) {
        return text == null ? "" : text.getString();
    }

    /**
     * Remote player inventories are not replicated to other clients, but their
     * equipped armor is. Requiring several armor slots avoids mistaking
     * dungeon PlayerEntity NPCs that only carry a weapon for party members.
     */
    private static boolean hasRealPlayerArmor(PlayerEntity player) {
        int armorPieces = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{
                EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!player.getEquippedStack(slot).isEmpty()) armorPieces++;
        }
        return armorPieces >= 3;
    }

    private static boolean isValidMatch(ArmorStandEntity stand, LivingEntity entity) {
        double dx = Math.abs(entity.getX() - stand.getX());
        double dz = Math.abs(entity.getZ() - stand.getZ());
        double verticalOffset = stand.getY() - entity.getY();

        return dx <= XZ_MATCH_TOLERANCE
                && dz <= XZ_MATCH_TOLERANCE
                && verticalOffset >= MIN_VERTICAL_OFFSET
                && verticalOffset <= MAX_VERTICAL_OFFSET;
    }

    private static void createGlowPair(ArmorStandEntity stand, LivingEntity entity) {
        long glowId = nextGlowId++;
        UUID standUuid = stand.getUuid();
        UUID entityUuid = entity.getUuid();

        STAND_GLOW_IDS.put(standUuid, glowId);
        MOB_GLOW_IDS.put(entityUuid, glowId);
        GLOW_ID_TO_STAND.put(glowId, standUuid);
        GLOW_ID_TO_MOB.put(glowId, entityUuid);
    }

    private static void clear() {
        scanCooldownTicks = 0;
        STAND_GLOW_IDS.clear();
        MOB_GLOW_IDS.clear();
        GLOW_ID_TO_MOB.clear();
        GLOW_ID_TO_STAND.clear();
        BLOOD_ROOM_MOB_IDS.clear();
        LOST_ADVENTURER_IDS.clear();
        DUNGEON_ALLY_IDS.clear();
    }

    /** Returns whether an entity is paired with a starred dungeon nameplate. */
    public static boolean isStarred(LivingEntity entity) {
        return dungeonAreaActive
                && entity != null
                && !(entity instanceof ArmorStandEntity)
                && MOB_GLOW_IDS.containsKey(entity.getUuid());
    }

    /** Replaces the set of hostile entities currently belonging to the Blood Room encounter. */
    public static void setBloodRoomMobs(Collection<? extends LivingEntity> entities) {
        BLOOD_ROOM_MOB_IDS.clear();
        if (entities == null) return;
        for (LivingEntity entity : entities) {
            if (entity != null && !entity.isRemoved() && entity.isAlive()) {
                BLOOD_ROOM_MOB_IDS.add(entity.getUuid());
            }
        }
    }

    public static void clearBloodRoomMobs() {
        BLOOD_ROOM_MOB_IDS.clear();
    }

    /** Exact legacy Watcher-wave NPC names used by Skytils to identify invisible Blood Room players. */
    public static boolean isBloodRoomMobName(String value) {
        String normalized = normalizeEntityName(value);
        for (String name : BLOOD_ROOM_MOB_NAMES) {
            if (normalized.equals(name.toLowerCase(Locale.ROOT))) return true;
        }
        return false;
    }

    private static boolean isLostAdventurerName(String value) {
        return normalizeEntityName(value).contains("lost adventurer");
    }

    private static boolean isDungeonNpcPlayerName(String value) {
        String normalized = normalizeEntityName(value);
        return normalized.contains("lost adventurer")
                || normalized.contains("frozen adventurer")
                || normalized.contains("shadow assassin")
                || isBloodRoomMobName(normalized);
    }

    private static String normalizeEntityName(String value) {
        return value == null ? "" : value.replaceAll("§.", "")
                .trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private static boolean isLostAdventurer(LivingEntity entity) {
        return entity != null && dungeonAreaActive
                && LOST_ADVENTURER_IDS.contains(entity.getUuid());
    }

    private static boolean isBloodRoomMob(LivingEntity entity) {
        return entity != null && dungeonAreaActive
                && BLOOD_ROOM_MOB_IDS.contains(entity.getUuid());
    }

    private static boolean isDungeonAlly(LivingEntity entity) {
        return entity instanceof PlayerEntity
                && dungeonAreaActive
                && ShadowMantleSettings.dungeonAllyHighlightEnabled
                && DUNGEON_ALLY_IDS.contains(entity.getUuid());
    }

    public static boolean shouldGlow(LivingEntity entity) {
        if (entity == null) return false;
        if (isLostAdventurer(entity)) return ShadowMantleSettings.dungeonMobsEnabled;
        if (isDungeonAlly(entity)) return true;
        // Blood Room fake players use the dedicated room-box overlay, not vanilla
        // entity Glow. This avoids the global outline pass obscuring them.
        if (isBloodRoomMob(entity)) return false;
        return ShadowMantleSettings.dungeonMobsEnabled && isStarred(entity);
    }

    public static long getGlowId(LivingEntity entity) {
        if (entity == null) return -1L;
        return MOB_GLOW_IDS.getOrDefault(entity.getUuid(), -1L);
    }

    public static int getGlowColor(LivingEntity entity) {
        if (isLostAdventurer(entity)) return 0x00C084FF;
        if (isDungeonAlly(entity)) return ShadowMantleSettings.dungeonAllyGlowColor & 0x00FFFFFF;
        if (isBloodRoomMob(entity)) return 0x00FF3F35;
        return ShadowMantleSettings.mobGlowColor & 0x00FFFFFF;
    }
}

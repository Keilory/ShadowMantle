package com.keilory.shadowmantle.core.feature;

import net.minecraft.util.math.BlockPos;

/**
 * Immutable snapshot of the room the client currently occupies.
 *
 * The room key identifies the logical room, including multi-segment rooms, while
 * physicalCorner remains the 32x32 segment the player currently occupies. Floor
 * and category are metadata and may arrive later without changing room identity.
 */
public record DungeonRoomContext(
        Status status,
        String dimension,
        String floor,
        BlockPos physicalCorner,
        Type type,
        String label,
        double confidence,
        String roomIdentity,
        long revision,
        long observedTick
) {
    public DungeonRoomContext(Status status, String dimension, String floor,
                              BlockPos physicalCorner, Type type, String label,
                              double confidence, long revision, long observedTick) {
        this(status, dimension, floor, physicalCorner, type, label, confidence,
                "", revision, observedTick);
    }

    public enum Status {
        OUTSIDE_DUNGEON,
        ACQUIRING,
        ACTIVE
    }

    public enum Type {
        UNKNOWN,
        ENTRANCE,
        ROOM,
        PUZZLE,
        TRAP,
        MINIBOSS,
        FAIRY,
        BLOOD,
        BOSS
    }

    public DungeonRoomContext {
        status = status == null ? Status.OUTSIDE_DUNGEON : status;
        dimension = dimension == null ? "" : dimension;
        floor = floor == null ? "UNKNOWN" : floor;
        physicalCorner = physicalCorner == null ? null : physicalCorner.toImmutable();
        type = type == null ? Type.UNKNOWN : type;
        label = label == null ? "Unknown" : label;
        roomIdentity = roomIdentity == null ? "" : roomIdentity;
        confidence = Math.max(0.0, Math.min(1.0, confidence));
    }

    public static DungeonRoomContext outside(long revision, long observedTick) {
        return new DungeonRoomContext(Status.OUTSIDE_DUNGEON, "", "UNKNOWN",
                null, Type.UNKNOWN, "Unknown", 0.0, "", revision, observedTick);
    }

    /** Stable across late floor/category detection; changes at room transitions. */
    public String roomKey() {
        if (!roomIdentity.isBlank()) return roomIdentity;
        if (physicalCorner == null || dimension.isBlank()) return "";
        return dimension + ":" + physicalCorner.getX() + ":" + physicalCorner.getZ();
    }

    public boolean isInRoom() {
        return status != Status.OUTSIDE_DUNGEON && physicalCorner != null;
    }

    public boolean isReady() {
        return status == Status.ACTIVE && isInRoom();
    }


}
package com.keilory.shadowmantle.core.feature;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DungeonRoomContextTest {
    @Test
    void roomKeyUsesDimensionAndPhysicalGridCellButNotLateFloorMetadata() {
        DungeonRoomContext beforeFloor = new DungeonRoomContext(
                DungeonRoomContext.Status.ACTIVE, "minecraft:overworld", "UNKNOWN",
                new BlockPos(320, 0, -128), DungeonRoomContext.Type.ROOM,
                "Room", 0.9, 4, 20);
        DungeonRoomContext afterFloor = new DungeonRoomContext(
                DungeonRoomContext.Status.ACTIVE, "minecraft:overworld", "F7",
                new BlockPos(320, 0, -128), DungeonRoomContext.Type.ROOM,
                "Room", 0.9, 4, 40);

        assertEquals("minecraft:overworld:320:-128", beforeFloor.roomKey());
        assertEquals(beforeFloor.roomKey(), afterFloor.roomKey());
    }

    @Test
    void differentDimensionOrRoomCellProducesDifferentIdentity() {
        DungeonRoomContext first = new DungeonRoomContext(
                DungeonRoomContext.Status.ACTIVE, "minecraft:overworld", "F7",
                new BlockPos(320, 0, -128), DungeonRoomContext.Type.PUZZLE,
                "Puzzle", 0.99, 4, 20);
        DungeonRoomContext otherDimension = new DungeonRoomContext(
                DungeonRoomContext.Status.ACTIVE, "minecraft:the_nether", "F7",
                new BlockPos(320, 0, -128), DungeonRoomContext.Type.PUZZLE,
                "Puzzle", 0.99, 5, 21);
        DungeonRoomContext otherRoom = new DungeonRoomContext(
                DungeonRoomContext.Status.ACTIVE, "minecraft:overworld", "F7",
                new BlockPos(352, 0, -128), DungeonRoomContext.Type.PUZZLE,
                "Puzzle", 0.99, 5, 21);

        assertFalse(first.roomKey().equals(otherDimension.roomKey()));
        assertFalse(first.roomKey().equals(otherRoom.roomKey()));
    }

    @Test
    void outsideSnapshotHasNoRoomKey() {
        DungeonRoomContext outside = DungeonRoomContext.outside(8, 100);

        assertEquals(DungeonRoomContext.Status.OUTSIDE_DUNGEON, outside.status());
        assertEquals("", outside.roomKey());
        assertFalse(outside.isInRoom());
    }

    @Test
    void logicalIdentityStaysStableAcrossPhysicalSegments() {
        DungeonRoomContext firstSegment = new DungeonRoomContext(
                DungeonRoomContext.Status.ACTIVE, "minecraft:overworld", "F7",
                new BlockPos(320, 0, -128), DungeonRoomContext.Type.ROOM,
                "Room", 0.9, "minecraft:overworld:320:-128", 4, 20);
        DungeonRoomContext secondSegment = new DungeonRoomContext(
                DungeonRoomContext.Status.ACTIVE, "minecraft:overworld", "F7",
                new BlockPos(352, 0, -128), DungeonRoomContext.Type.ROOM,
                "Room", 0.9, "minecraft:overworld:320:-128", 4, 21);

        assertEquals(firstSegment.roomKey(), secondSegment.roomKey());
        assertEquals(new BlockPos(352, 0, -128), secondSegment.physicalCorner());
    }

    @Test
    void onlyActiveStableRoomsAreReadyForFeatures() {
        DungeonRoomContext acquiring = new DungeonRoomContext(
                DungeonRoomContext.Status.ACQUIRING, "minecraft:overworld", "F7",
                new BlockPos(0, 0, 0), DungeonRoomContext.Type.UNKNOWN,
                "Unknown", 0.0, "minecraft:overworld:0:0", 1, 1);
        DungeonRoomContext active = new DungeonRoomContext(
                DungeonRoomContext.Status.ACTIVE, "minecraft:overworld", "F7",
                new BlockPos(0, 0, 0), DungeonRoomContext.Type.ROOM,
                "Room", 0.9, "minecraft:overworld:0:0", 1, 2);

        assertTrue(acquiring.isInRoom());
        assertFalse(acquiring.isReady());
        assertTrue(active.isReady());
    }

    @Test
    void confidenceIsClampedToUnitInterval() {
        DungeonRoomContext context = new DungeonRoomContext(
                DungeonRoomContext.Status.ACTIVE, "minecraft:overworld", "F7",
                new BlockPos(0, 0, 0), DungeonRoomContext.Type.ROOM,
                "Room", 1.5, 1, 1);

        assertEquals(1.0, context.confidence());
        assertTrue(context.isInRoom());
    }

}

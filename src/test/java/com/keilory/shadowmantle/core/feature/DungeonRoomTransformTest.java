package com.keilory.shadowmantle.core.feature;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DungeonRoomTransformTest {
    @Test
    void allRoomFacingsRoundTripRelativeCoordinates() {
        BlockPos roomNorthWest = new BlockPos(320, 0, -128);
        BlockPos[] samples = {
                new BlockPos(15, 69, 12),
                new BlockPos(4, 65, 6),
                new BlockPos(23, 78, 25),
                new BlockPos(10, 61, 20)
        };

        for (DungeonRoomTransform.Facing facing : DungeonRoomTransform.facings()) {
            for (BlockPos relative : samples) {
                BlockPos world = DungeonRoomTransform.toWorld(roomNorthWest, facing, relative);
                assertEquals(relative,
                        DungeonRoomTransform.toRelative(roomNorthWest, facing, world),
                        () -> "Failed round trip for " + facing + " at " + relative);
            }
        }
    }

    @Test
    void infersRoomOriginFromAnyKnownLandmarkInEveryRotation() {
        BlockPos corner = new BlockPos(-192, 0, 448);
        BlockPos[] landmarks = {
                new BlockPos(20, 61, 10),
                new BlockPos(20, 61, 15),
                new BlockPos(20, 61, 20),
                new BlockPos(10, 61, 20),
                new BlockPos(10, 61, 15),
                new BlockPos(10, 61, 10),
                new BlockPos(15, 60, 5)
        };

        for (DungeonRoomTransform.Facing facing : DungeonRoomTransform.facings()) {
            for (BlockPos relative : landmarks) {
                BlockPos actual = DungeonRoomTransform.toWorld(corner, facing, relative);
                assertEquals(corner,
                        DungeonRoomTransform.inferCorner(actual, facing, relative),
                        () -> "Failed origin inference for " + facing + " at " + relative);
            }
        }
    }

    @Test
    void usesTheCorrectPhysicalCornerOffsetForEachRotation() {
        BlockPos corner = new BlockPos(320, 0, -128);
        BlockPos relative = new BlockPos(15, 69, 12);

        assertEquals(new BlockPos(335, 69, -116),
                DungeonRoomTransform.toWorld(corner, DungeonRoomTransform.Facing.NORTH_WEST, relative));
        assertEquals(new BlockPos(338, 69, -113),
                DungeonRoomTransform.toWorld(corner, DungeonRoomTransform.Facing.NORTH_EAST, relative));
        assertEquals(new BlockPos(332, 69, -113),
                DungeonRoomTransform.toWorld(corner, DungeonRoomTransform.Facing.SOUTH_WEST, relative));
        assertEquals(new BlockPos(335, 69, -110),
                DungeonRoomTransform.toWorld(corner, DungeonRoomTransform.Facing.SOUTH_EAST, relative));
    }
}

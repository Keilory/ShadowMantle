package com.keilory.shadowmantle.core.feature;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Converts the canonical 32x32 Hypixel dungeon-room coordinates to world
 * coordinates. The physical room grid is aligned to multiples of 32 with the
 * historical eight-block dungeon offset; each room can use one of four turns.
 */
public final class DungeonRoomTransform {
    private DungeonRoomTransform() {
    }

    public enum Facing {
        NORTH_WEST,
        NORTH_EAST,
        SOUTH_WEST,
        SOUTH_EAST
    }

    public static BlockPos physicalCorner(BlockPos position) {
        int shiftedX = (int) (position.getX() + 8.5);
        int shiftedZ = (int) (position.getZ() + 8.5);
        int x = shiftedX - Math.floorMod(shiftedX, 32) - 8;
        int z = shiftedZ - Math.floorMod(shiftedZ, 32) - 8;
        return new BlockPos(x, 0, z);
    }

    public static BlockPos toWorld(BlockPos corner, Facing facing, BlockPos relative) {
        int x = relative.getX();
        int y = relative.getY();
        int z = relative.getZ();
        return switch (facing) {
            case NORTH_WEST -> new BlockPos(corner.getX() + x, y, corner.getZ() + z);
            case NORTH_EAST -> new BlockPos(corner.getX() + 30 - z, y, corner.getZ() + x);
            case SOUTH_WEST -> new BlockPos(corner.getX() + z, y, corner.getZ() + 30 - x);
            case SOUTH_EAST -> new BlockPos(corner.getX() + 30 - x, y, corner.getZ() + 30 - z);
        };
    }

    /** Infers the room origin from one known room-relative landmark. */
    public static BlockPos inferCorner(BlockPos worldPos, Facing facing, BlockPos relative) {
        int x = worldPos.getX();
        int z = worldPos.getZ();
        int rx = relative.getX();
        int rz = relative.getZ();
        return switch (facing) {
            case NORTH_WEST -> new BlockPos(x - rx, 0, z - rz);
            case NORTH_EAST -> new BlockPos(x - 30 + rz, 0, z - rx);
            case SOUTH_WEST -> new BlockPos(x - rz, 0, z - 30 + rx);
            case SOUTH_EAST -> new BlockPos(x - 30 + rx, 0, z - 30 + rz);
        };
    }

    public static BlockPos toRelative(BlockPos corner, Facing facing, BlockPos worldPos) {
        int x = worldPos.getX();
        int y = worldPos.getY();
        int z = worldPos.getZ();
        return switch (facing) {
            case NORTH_WEST -> new BlockPos(x - corner.getX(), y, z - corner.getZ());
            case NORTH_EAST -> new BlockPos(z - corner.getZ(), y, corner.getX() + 30 - x);
            case SOUTH_WEST -> new BlockPos(corner.getZ() + 30 - z, y, x - corner.getX());
            case SOUTH_EAST -> new BlockPos(corner.getX() + 30 - x, y, corner.getZ() + 30 - z);
        };
    }

    public static boolean isLoaded(World world, BlockPos pos) {
        return world != null && world.isChunkLoaded(
                Math.floorDiv(pos.getX(), 16), Math.floorDiv(pos.getZ(), 16));
    }

    public static Facing[] facings() {
        return Facing.values();
    }
}

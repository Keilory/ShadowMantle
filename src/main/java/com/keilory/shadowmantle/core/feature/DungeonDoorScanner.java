package com.keilory.shadowmantle.core.feature;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.LinkedHashSet;
import java.util.Set;

/** Discovers legacy dungeon door structures in already loaded world chunks. */
final class DungeonDoorScanner {
    static final int DOOR_WIDTH = 3;
    static final int DOOR_HEIGHT = 4;
    private static final int DOOR_BASE_Y = 69;

    private DungeonDoorScanner() {
    }

    static Set<BlockPos> findDoors(World world, PlayerEntity player, int radius) {
        Set<BlockPos> found = new LinkedHashSet<>();
        int centerX = player.getBlockX();
        int centerZ = player.getBlockZ();

        for (int x = centerX - radius; x <= centerX + radius; x++) {
            for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                if (!world.isChunkLoaded(Math.floorDiv(x, 16), Math.floorDiv(z, 16))) {
                    continue;
                }
                if (!isDoorMaterial(world.getBlockState(
                        new BlockPos(x, DOOR_BASE_Y, z)).getBlock())) {
                    continue;
                }

                for (int offsetX = -2; offsetX <= 0; offsetX++) {
                    for (int offsetZ = -2; offsetZ <= 0; offsetZ++) {
                        BlockPos base = new BlockPos(x + offsetX, DOOR_BASE_Y, z + offsetZ);
                        if (!found.contains(base) && isDoorStructure(world, base)) {
                            found.add(base);
                        }
                    }
                }
            }
        }
        return found;
    }

    static boolean isDoorChunksLoaded(World world, BlockPos base) {
        for (int dx = 0; dx < DOOR_WIDTH; dx++) {
            for (int dz = 0; dz < DOOR_WIDTH; dz++) {
                if (!world.isChunkLoaded(
                        Math.floorDiv(base.getX() + dx, 16),
                        Math.floorDiv(base.getZ() + dz, 16))) return false;
            }
        }
        return true;
    }

    static boolean isDoorStructure(World world, BlockPos base) {
        for (int dx = 0; dx < DOOR_WIDTH; dx++) {
            for (int dy = 0; dy < DOOR_HEIGHT; dy++) {
                for (int dz = 0; dz < DOOR_WIDTH; dz++) {
                    BlockPos check = base.add(dx, dy, dz);
                    if (!world.isChunkLoaded(
                            Math.floorDiv(check.getX(), 16), Math.floorDiv(check.getZ(), 16))) {
                        return false;
                    }
                    if (!isDoorMaterial(world.getBlockState(check).getBlock())) return false;
                }
            }
        }
        return true;
    }

    private static boolean isDoorMaterial(Block block) {
        return block == Blocks.COAL_BLOCK || block == Blocks.RED_TERRACOTTA;
    }
}

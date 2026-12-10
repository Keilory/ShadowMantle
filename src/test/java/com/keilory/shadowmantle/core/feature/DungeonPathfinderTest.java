package com.keilory.shadowmantle.core.feature;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DungeonPathfinderTest {
    @Test
    void heuristicAccountsForHorizontalAndVerticalDistance() {
        assertEquals(7.8, DungeonPathfinder.heuristic(
                new BlockPos(0, 0, 0), new BlockPos(5, 2, 2)), 1.0e-9);
    }

    @Test
    void multipleGoalHeuristicUsesTheClosestGoalEstimate() {
        assertEquals(0.0, DungeonPathfinder.heuristic(
                new BlockPos(0, 0, 0),
                List.of(new BlockPos(10, 0, 0), new BlockPos(1, 0, 0))), 1.0e-9);
    }

    @Test
    void routeSearchStaysWithinItsConfiguredHorizontalRadius() {
        BlockPos start = new BlockPos(0, 64, 0);

        assertTrue(DungeonPathfinder.withinRouteRadius(new BlockPos(64, 64, -64), start));
        assertFalse(DungeonPathfinder.withinRouteRadius(new BlockPos(65, 64, 0), start));
        assertFalse(DungeonPathfinder.withinRouteRadius(new BlockPos(0, 64, -65), start));
    }

    @Test
    void destinationToleranceRemainsOneBlockOnEachAxis() {
        BlockPos destination = new BlockPos(10, 70, 10);

        assertTrue(DungeonPathfinder.isAtDestination(
                new BlockPos(9, 69, 11), destination));
        assertFalse(DungeonPathfinder.isAtDestination(
                new BlockPos(8, 70, 10), destination));
    }
}

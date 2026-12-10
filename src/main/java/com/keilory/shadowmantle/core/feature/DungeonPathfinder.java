package com.keilory.shadowmantle.core.feature;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** Stateless A* path search, walkability and sprint-jump collision calculations. */
final class DungeonPathfinder {
    private static final int ROUTE_RADIUS = 64;
    private static final int MAX_SEARCH_NODES = 2200;
    private static final int MAX_SPRINT_JUMP_DISTANCE = 4;
    private static final double SPRINT_JUMP_APEX = 1.05;
    private static final int[][] DIRECTIONS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[] VERTICAL_STEPS = {0, 1, -1};

    private DungeonPathfinder() {
    }

    static List<BlockPos> findRoute(
            World world, BlockPos start, BlockPos destination, boolean requireExactDestination) {
        PriorityQueue<SearchNode> open = new PriorityQueue<>(
                Comparator.comparingDouble(SearchNode::estimatedTotal));
        Map<BlockPos, Double> bestCost = new HashMap<>();
        Map<BlockPos, BlockPos> previous = new HashMap<>();
        Set<BlockPos> closed = new HashSet<>();

        bestCost.put(start, 0.0);
        open.add(new SearchNode(start, heuristic(start, destination), 0.0));

        BlockPos reached = null;
        int visited = 0;

        while (!open.isEmpty() && visited < MAX_SEARCH_NODES) {
            SearchNode current = open.poll();
            BlockPos position = current.position();
            if (!closed.add(position)) continue;
            visited++;

            if (requireExactDestination
                    ? position.equals(destination)
                    : isAtDestination(position, destination)) {
                reached = position;
                break;
            }

            for (int[] direction : DIRECTIONS) {
                for (int vertical : VERTICAL_STEPS) {
                    BlockPos next = position.add(direction[0], vertical, direction[1]);
                    if (!withinRouteRadius(next, start) || closed.contains(next)
                            || !isWalkable(world, next)) {
                        continue;
                    }

                    double nextCost = current.cost() + 1.0 + Math.abs(vertical) * 0.45;
                    if (nextCost >= bestCost.getOrDefault(next, Double.POSITIVE_INFINITY)) continue;

                    bestCost.put(next, nextCost);
                    previous.put(next, position);
                    open.add(new SearchNode(next, nextCost + heuristic(next, destination), nextCost));
                }
            }

            // Sprint-jump edges let A* cross one-to-three empty floor blocks.
            // A vanilla sprint-jump can cover about four blocks horizontally.
            for (BlockPos next : getJumpLandings(world, position, start)) {
                if (closed.contains(next)) continue;
                double jumpDistance = Math.abs(next.getX() - position.getX())
                        + Math.abs(next.getZ() - position.getZ());
                double nextCost = current.cost() + jumpDistance + 0.25
                        + Math.abs(next.getY() - position.getY()) * 0.45;
                if (nextCost >= bestCost.getOrDefault(next, Double.POSITIVE_INFINITY)) continue;

                bestCost.put(next, nextCost);
                previous.put(next, position);
                open.add(new SearchNode(next, nextCost + heuristic(next, destination), nextCost));
            }
        }

        if (reached == null) return List.of();

        List<BlockPos> result = new ArrayList<>();
        BlockPos cursor = reached;
        result.add(cursor);
        while (!cursor.equals(start)) {
            cursor = previous.get(cursor);
            if (cursor == null) return List.of();
            result.add(cursor);
        }
        Collections.reverse(result);
        return List.copyOf(result);
    }

    /**
     * Finds the nearest reachable destination by walkable path cost, not straight-line distance.
     * All goals are searched together so the selected door is the closest one the player can
     * actually reach without walking through solid blocks.
     */
    static BlockPos findNearestReachableDestination(
            World world, BlockPos start, java.util.Collection<BlockPos> destinations) {
        if (world == null || start == null || destinations == null || destinations.isEmpty()) {
            return null;
        }

        List<BlockPos> goals = destinations.stream()
                .filter(position -> position != null)
                .map(BlockPos::toImmutable)
                .distinct()
                .toList();
        if (goals.isEmpty()) return null;

        PriorityQueue<SearchNode> open = new PriorityQueue<>(
                Comparator.comparingDouble(SearchNode::estimatedTotal));
        Map<BlockPos, Double> bestCost = new HashMap<>();
        Set<BlockPos> closed = new HashSet<>();

        bestCost.put(start, 0.0);
        open.add(new SearchNode(start, heuristic(start, goals), 0.0));

        int visited = 0;

        while (!open.isEmpty() && visited < MAX_SEARCH_NODES) {
            SearchNode current = open.poll();
            BlockPos position = current.position();
            if (!closed.add(position)) continue;
            visited++;

            for (BlockPos goal : goals) {
                if (isAtDestination(position, goal)) return goal;
            }

            for (int[] direction : DIRECTIONS) {
                for (int vertical : VERTICAL_STEPS) {
                    BlockPos next = position.add(direction[0], vertical, direction[1]);
                    if (!withinRouteRadius(next, start) || closed.contains(next)
                            || !isWalkable(world, next)) {
                        continue;
                    }

                    double nextCost = current.cost() + 1.0 + Math.abs(vertical) * 0.45;
                    if (nextCost >= bestCost.getOrDefault(next, Double.POSITIVE_INFINITY)) continue;

                    bestCost.put(next, nextCost);
                    open.add(new SearchNode(next,
                            nextCost + heuristic(next, goals), nextCost));
                }
            }

            for (BlockPos next : getJumpLandings(world, position, start)) {
                if (closed.contains(next)) continue;
                double jumpDistance = Math.abs(next.getX() - position.getX())
                        + Math.abs(next.getZ() - position.getZ());
                double nextCost = current.cost() + jumpDistance + 0.25
                        + Math.abs(next.getY() - position.getY()) * 0.45;
                if (nextCost >= bestCost.getOrDefault(next, Double.POSITIVE_INFINITY)) continue;

                bestCost.put(next, nextCost);
                open.add(new SearchNode(next, nextCost + heuristic(next, goals), nextCost));
            }
        }

        return null;
    }

    static boolean withinRouteRadius(BlockPos position, BlockPos start) {
        return Math.abs(position.getX() - start.getX()) <= ROUTE_RADIUS
                && Math.abs(position.getZ() - start.getZ()) <= ROUTE_RADIUS;
    }

    private static List<BlockPos> getJumpLandings(World world, BlockPos from, BlockPos start) {
        List<BlockPos> result = new ArrayList<>();

        for (int[] direction : DIRECTIONS) {
            boolean adjacentStepExists = false;
            for (int vertical : VERTICAL_STEPS) {
                BlockPos adjacent = from.add(direction[0], vertical, direction[1]);
                if (withinRouteRadius(adjacent, start) && isWalkable(world, adjacent)) {
                    adjacentStepExists = true;
                    break;
                }
            }
            // Only create jump edges when the next tile in this direction is
            // actually a gap; normal walking/climbing remains the preferred edge.
            if (adjacentStepExists) continue;

            for (int distance = 2; distance <= MAX_SPRINT_JUMP_DISTANCE; distance++) {
                for (int vertical : VERTICAL_STEPS) {
                    BlockPos landing = from.add(
                            direction[0] * distance, vertical, direction[1] * distance);
                    if (!withinRouteRadius(landing, start)
                            || !isWalkable(world, landing)
                            || !isSprintJumpArcClear(world, from, landing,
                            direction[0], direction[1], distance)) {
                        continue;
                    }
                    result.add(landing);
                }
            }
        }
        return result;
    }

    /**
     * Checks the player's approximate 0.6 x 1.8 block collision volume along a
     * parabolic sprint-jump arc. Floor support is deliberately not required
     * between take-off and landing, which is what makes gaps traversable.
     */
    private static boolean isSprintJumpArcClear(
            World world, BlockPos from, BlockPos landing,
            int directionX, int directionZ, int distance) {
        double verticalDelta = landing.getY() - from.getY();

        for (int step = 1; step < distance; step++) {
            double progress = step / (double) distance;
            double centerX = from.getX() + 0.5 + directionX * distance * progress;
            double centerZ = from.getZ() + 0.5 + directionZ * distance * progress;
            double footY = from.getY() + verticalDelta * progress
                    + SPRINT_JUMP_APEX * 4.0 * progress * (1.0 - progress);

            int minX = (int) Math.floor(centerX - 0.30);
            int maxX = (int) Math.floor(centerX + 0.30);
            int minZ = (int) Math.floor(centerZ - 0.30);
            int maxZ = (int) Math.floor(centerZ + 0.30);
            int minY = (int) Math.floor(footY + 0.001);
            int maxY = (int) Math.floor(footY + 1.799);

            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    for (int y = minY; y <= maxY; y++) {
                        BlockPos occupied = new BlockPos(x, y, z);
                        if (!isChunkLoaded(world, occupied)) return false;
                        BlockState state = world.getBlockState(occupied);
                        if (!state.getCollisionShape(world, occupied).isEmpty()
                                || !world.getFluidState(occupied).isEmpty()) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    static double heuristic(BlockPos from, List<BlockPos> destinations) {
        double best = Double.POSITIVE_INFINITY;
        for (BlockPos destination : destinations) {
            best = Math.min(best, heuristic(from, destination));
        }
        return best;
    }

    static boolean isWalkable(World world, BlockPos feet) {
        BlockPos head = feet.up();
        BlockPos floor = feet.down();
        if (!isChunkLoaded(world, feet) || !isChunkLoaded(world, head)
                || !isChunkLoaded(world, floor)) return false;

        BlockState feetState = world.getBlockState(feet);
        BlockState headState = world.getBlockState(head);
        BlockState floorState = world.getBlockState(floor);

        return feetState.getCollisionShape(world, feet).isEmpty()
                && headState.getCollisionShape(world, head).isEmpty()
                && !floorState.getCollisionShape(world, floor).isEmpty()
                && world.getFluidState(feet).isEmpty()
                && world.getFluidState(head).isEmpty();
    }

    private static boolean isChunkLoaded(World world, BlockPos position) {
        return world.isChunkLoaded(Math.floorDiv(position.getX(), 16),
                Math.floorDiv(position.getZ(), 16));
    }

    static boolean isAtDestination(BlockPos position, BlockPos destination) {
        // A two-block tolerance can incorrectly finish the search on the near
        // side of a gap before the sprint-jump edge is ever considered.
        return Math.abs(position.getX() - destination.getX()) <= 1
                && Math.abs(position.getZ() - destination.getZ()) <= 1
                && Math.abs(position.getY() - destination.getY()) <= 1;
    }

    static double heuristic(BlockPos from, BlockPos to) {
        int horizontal = Math.max(0,
                Math.abs(from.getX() - to.getX()) + Math.abs(from.getZ() - to.getZ()) - 2);
        return horizontal + Math.abs(from.getY() - to.getY()) * 1.4;
    }

    private record SearchNode(BlockPos position, double estimatedTotal, double cost) {
    }

}

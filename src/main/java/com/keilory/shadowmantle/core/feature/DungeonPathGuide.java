package com.keilory.shadowmantle.core.feature;

import com.keilory.shadowmantle.config.ShadowMantleSettings;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared target selector and walkable/sprint-jump route renderer for dungeon guides.
 * Route calculation is client-side and never moves the player or interacts.
 */
public final class DungeonPathGuide {
    private static final int MIN_ROUTE_REFRESH_TICKS = 5;
    private static final double MAX_ROUTE_DEVIATION_SQUARED = 2.25;

    private static final Map<String, Target> TARGETS = new HashMap<>();
    private static long sequence;
    private static List<BlockPos> route = List.of();
    private static BlockPos lastDestination;
    private static String lastOwner;
    private static int refreshTicks;

    private DungeonPathGuide() {
    }

    public static void setTarget(String owner, String label, BlockPos position, int priority) {
        if (owner == null || position == null) return;
        BlockPos immutable = new BlockPos(position.getX(), position.getY(), position.getZ());
        TARGETS.put(owner, new Target(owner, label == null ? "Dungeon target" : label,
                immutable, priority, ++sequence));
    }

    public static void clearTarget(String owner) {
        if (owner != null && TARGETS.remove(owner) != null) invalidateRoute();
    }

    public static Target activeTarget() {
        return TARGETS.values().stream()
                .max((first, second) -> {
                    int priorityOrder = Integer.compare(first.priority(), second.priority());
                    return priorityOrder != 0 ? priorityOrder
                            : Long.compare(first.sequence(), second.sequence());
                })
                .orElse(null);
    }

    public static void tick(MinecraftClient client) {
        Target target = activeTarget();
        if (target == null || client == null || client.player == null || client.world == null) {
            invalidateRoute();
            return;
        }

        BlockPos playerPosition = client.player.getBlockPos().toImmutable();
        boolean targetChanged = !target.owner().equals(lastOwner)
                || !target.position().equals(lastDestination);
        boolean retainDoorRoute = "wither_door".equals(target.owner())
                || "blood_door".equals(target.owner());

        if (refreshTicks > 0) refreshTicks--;

        double routeDistance = route.isEmpty() ? Double.POSITIVE_INFINITY
                : client.player.isOnGround()
                && !retainDoorRoute
                ? trimRouteToPlayer(client.world, playerPosition)
                : distanceToRouteSquared(playerPosition);

        // Keep the existing path while the player follows it. Only start a new
        // A* search when the player leaves the route, the target changes, or no
        // route exists. The cooldown caps expensive searches to at most once
        // every few ticks instead of running one on every movement update.
        boolean playerOffRoute = !route.isEmpty() && client.player.isOnGround()
                && routeDistance > MAX_ROUTE_DEVIATION_SQUARED;
        boolean routeNeedsRefresh = targetChanged || route.isEmpty() || playerOffRoute;
        if (routeNeedsRefresh && refreshTicks == 0) {
            List<BlockPos> refreshedRoute = DungeonPathfinder.findRoute(
                    client.world, playerPosition, target.position(), retainDoorRoute);
            // Do not discard an already visible door route if a re-plan happens
            // while the player is standing inside the destination tolerance.
            if (!retainDoorRoute || refreshedRoute.size() > 1 || route.size() < 2) {
                route = refreshedRoute;
            }
            lastDestination = target.position();
            lastOwner = target.owner();
            refreshTicks = Math.max(MIN_ROUTE_REFRESH_TICKS,
                    Math.min(12, ShadowMantleSettings.dungeonPathRefreshInterval));
        }
    }

    /**
     * Drops route nodes already passed by the player and keeps the visible line
     * attached to the player's current tile. Returns the distance to the
     * closest remaining route node, squared.
     */
    private static double trimRouteToPlayer(World world, BlockPos playerPosition) {
        if (route.isEmpty()) return Double.POSITIVE_INFINITY;

        int closestIndex = 0;
        double closestDistance = routeDistanceSquared(playerPosition, route.get(0));
        for (int i = 1; i < route.size(); i++) {
            double distance = routeDistanceSquared(playerPosition, route.get(i));
            if (distance < closestDistance) {
                closestDistance = distance;
                closestIndex = i;
            }
        }

        if (closestDistance <= MAX_ROUTE_DEVIATION_SQUARED) {
            List<BlockPos> remaining = new ArrayList<>(route.subList(closestIndex, route.size()));
            BlockPos first = remaining.get(0);
            if (!first.equals(playerPosition)
                    && playerPosition.getManhattanDistance(first) <= 1
                    && isWalkable(world, playerPosition)) {
                remaining.add(0, playerPosition);
            }
            if (closestIndex > 0 || remaining.size() != route.size()
                    || !remaining.get(0).equals(route.get(0))) {
                route = List.copyOf(remaining);
            }
        }
        return closestDistance;
    }

    private static double distanceToRouteSquared(BlockPos playerPosition) {
        double closestDistance = Double.POSITIVE_INFINITY;
        for (BlockPos node : route) {
            closestDistance = Math.min(closestDistance,
                    routeDistanceSquared(playerPosition, node));
        }
        return closestDistance;
    }

    private static double routeDistanceSquared(BlockPos first, BlockPos second) {
        double dx = first.getX() - second.getX();
        double dz = first.getZ() - second.getZ();
        double dy = (first.getY() - second.getY()) * 1.5;
        return dx * dx + dz * dz + dy * dy;
    }

    public static BlockPos findNearestReachableDestination(
            World world, BlockPos start, java.util.Collection<BlockPos> destinations) {
        return DungeonPathfinder.findNearestReachableDestination(world, start, destinations);
    }

    public static boolean isWalkable(World world, BlockPos feet) {
        return DungeonPathfinder.isWalkable(world, feet);
    }

    public static void renderWorld(WorldRenderContext context) {
        if (route.size() < 2) return;
        List<BlockPos> visibleRoute = route;

        int pathColor = ShadowMantleSettings.dungeonPathLineColor;
        int jumpColor = ShadowMantleSettings.dungeonPathJumpColor;
        int blockColor = ShadowMantleSettings.dungeonPathBlockColor;
        double lineWidth = ShadowMantleSettings.dungeonPathLineWidth;

        DungeonWorldOverlay.render(context, lines -> {
            // Outline the walkable tiles so the route is readable even where
            // the connecting line blends into the floor texture.
            for (BlockPos position : visibleRoute) {
                int tileFill = (blockColor & 0x00FFFFFF) | 0x55000000;
                lines.flatQuad(position.getX() + 0.045, position.getY() + 0.025,
                        position.getZ() + 0.045, position.getX() + 0.955,
                        position.getZ() + 0.955, tileFill);
            }

            for (int i = 1; i < visibleRoute.size(); i++) {
                BlockPos previous = visibleRoute.get(i - 1);
                BlockPos next = visibleRoute.get(i);
                double x1 = previous.getX() + 0.5;
                double z1 = previous.getZ() + 0.5;
                double x2 = next.getX() + 0.5;
                double z2 = next.getZ() + 0.5;
                double y1 = previous.getY() + 0.11;
                double y2 = next.getY() + 0.11;
                int horizontalDistance = Math.abs(next.getX() - previous.getX())
                        + Math.abs(next.getZ() - previous.getZ());

                if (horizontalDistance > 1) {
                    // Draw an elevated arc for a sprint jump instead of a
                    // misleading straight segment through the gap.
                    final int segments = Math.max(6, horizontalDistance * 3);
                    double lastX = x1;
                    double lastY = y1;
                    double lastZ = z1;
                    for (int segment = 1; segment <= segments; segment++) {
                        double progress = segment / (double) segments;
                        double arc = 0.55 * 4.0 * progress * (1.0 - progress);
                        double currentX = x1 + (x2 - x1) * progress;
                        double currentY = y1 + (y2 - y1) * progress + arc;
                        double currentZ = z1 + (z2 - z1) * progress;
                        lines.thickLine(lastX, lastY, lastZ,
                                currentX, currentY, currentZ, jumpColor, lineWidth);
                        lastX = currentX;
                        lastY = currentY;
                        lastZ = currentZ;
                    }
                } else {
                    lines.thickLine(x1, y1, z1, x2, y2, z2, pathColor, lineWidth);
                }
            }
        });
    }

    private static void invalidateRoute() {
        route = List.of();
        lastDestination = null;
        lastOwner = null;
        refreshTicks = 0;
    }

    public static void clearAll() {
        TARGETS.clear();
        invalidateRoute();
    }

    public record Target(String owner, String label, BlockPos position,
                         int priority, long sequence) {
    }
}

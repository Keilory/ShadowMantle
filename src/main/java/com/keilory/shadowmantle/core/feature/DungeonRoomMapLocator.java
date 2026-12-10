package com.keilory.shadowmantle.core.feature;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

/**
 * Locates the logical map room containing the local player.
 *
 * Hypixel dungeon maps render room cells with a fixed gap and a common room
 * size. The entrance is used as the map-grid anchor; adjacent segments are
 * grouped by their shared room-type color. This makes a 1x2 / L-shaped room
 * retain one identity while the player crosses its physical 32x32 segments.
 */
final class DungeonRoomMapLocator {
    private static final int MAP_SIZE = 128;
    private static final int ENTRANCE_COLOR = 30;
    private static final int MIN_ROOM_SIZE = 6;
    private static final int MAX_SEARCH_STEPS = 512;

    private DungeonRoomMapLocator() {
    }

    static Location locate(byte[] colors, int playerX, int playerZ) {
        if (colors == null || colors.length < MAP_SIZE * MAP_SIZE
                || !inside(playerX, playerZ)) {
            return null;
        }

        // Search the bounded 128x128 map directly. A fixed 10-pixel BFS step can
        // skip a small entrance tile when the player marker has a different pixel phase.
        Point entrance = findAnyEntrance(colors);
        if (entrance == null) return null;

        int roomSize = measureEntrance(colors, entrance);
        if (roomSize < MIN_ROOM_SIZE) return null;
        int stride = roomSize + 4;

        int roomX = playerX + 2 - Math.floorMod(playerX + 2 - entrance.x(), stride);
        int roomZ = playerZ + 2 - Math.floorMod(playerZ + 2 - entrance.z(), stride);
        if (!inside(roomX, roomZ)) return null;

        int roomColor = colorAt(colors, roomX, roomZ);
        if (roomColor < 0 || !isRoomColor(roomColor)) return null;

        Set<Point> segments = findSegments(colors, roomX, roomZ, roomColor, roomSize, stride);
        if (segments.isEmpty()) return null;

        int minX = segments.stream().mapToInt(Point::x).min().orElse(roomX);
        int minZ = segments.stream().mapToInt(Point::z).min().orElse(roomZ);
        return new Location(roomX, roomZ, minX, minZ, stride, roomColor,
                segments.size());
    }

    static int countRooms(byte[] colors) {
        if (colors == null || colors.length < MAP_SIZE * MAP_SIZE) return 0;

        Point entrance = findAnyEntrance(colors);
        if (entrance == null) return 0;

        int roomSize = measureEntrance(colors, entrance);
        if (roomSize < MIN_ROOM_SIZE) return 0;
        int stride = roomSize + 4;

        Set<Point> countedSegments = new HashSet<>();
        int rooms = 0;
        int firstX = Math.floorMod(entrance.x(), stride);
        int firstZ = Math.floorMod(entrance.z(), stride);
        for (int z = firstZ; z < MAP_SIZE; z += stride) {
            for (int x = firstX; x < MAP_SIZE; x += stride) {
                int color = colorAt(colors, x, z);
                Point segment = new Point(x, z);
                if (!isRoomColor(color) || countedSegments.contains(segment)) continue;

                Set<Point> connected = findSegments(
                        colors, x, z, color, roomSize, stride);
                if (connected.isEmpty()) continue;
                countedSegments.addAll(connected);
                rooms++;
            }
        }
        return rooms;
    }

    private static Point findAnyEntrance(byte[] colors) {
        for (int z = 0; z < MAP_SIZE; z++) {
            for (int x = 0; x < MAP_SIZE; x++) {
                if (colorAt(colors, x, z) != ENTRANCE_COLOR) continue;
                Point anchor = entranceAnchor(colors, new Point(x, z));
                if (anchor != null && measureEntrance(colors, anchor) >= MIN_ROOM_SIZE) {
                    return anchor;
                }
            }
        }
        return null;
    }

    private static Point findEntrance(byte[] colors, int startX, int startZ) {
        Queue<Point> pending = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        pending.add(new Point(startX, startZ));
        visited.add(key(startX, startZ));

        int[][] steps = {{-10, 0}, {0, -10}, {10, 0}, {0, 10}};
        int examined = 0;
        while (!pending.isEmpty() && examined++ < MAX_SEARCH_STEPS) {
            Point current = pending.remove();
            if (colorAt(colors, current.x(), current.z()) == ENTRANCE_COLOR) {
                Point anchor = entranceAnchor(colors, current);
                if (anchor != null && measureEntrance(colors, anchor) >= MIN_ROOM_SIZE) {
                    return anchor;
                }
            }

            for (int[] step : steps) {
                int x = current.x() + step[0];
                int z = current.z() + step[1];
                long key = key(x, z);
                if (inside(x, z) && visited.add(key)) pending.add(new Point(x, z));
            }
        }
        return null;
    }

    private static Point entranceAnchor(byte[] colors, Point point) {
        int x = point.x();
        int z = point.z();
        while (x > 0 && colorAt(colors, x - 1, z) == ENTRANCE_COLOR) x--;
        while (z > 0 && colorAt(colors, x, z - 1) == ENTRANCE_COLOR) z--;
        return inside(x, z) && colorAt(colors, x, z) == ENTRANCE_COLOR
                ? new Point(x, z) : null;
    }

    private static int measureEntrance(byte[] colors, Point entrance) {
        int size = 0;
        while (entrance.x() + size < MAP_SIZE
                && colorAt(colors, entrance.x() + size, entrance.z()) == ENTRANCE_COLOR) {
            size++;
        }
        return size;
    }

    private static Set<Point> findSegments(byte[] colors, int startX, int startZ,
                                           int roomColor, int roomSize, int stride) {
        Set<Point> segments = new HashSet<>();
        Queue<Point> pending = new ArrayDeque<>();
        Point start = new Point(startX, startZ);
        segments.add(start);
        pending.add(start);

        while (!pending.isEmpty()) {
            Point current = pending.remove();
            addNeighbor(colors, pending, segments, current.x() - stride, current.z(),
                    current.x() - 1, current.z(), roomColor);
            addNeighbor(colors, pending, segments, current.x() + stride, current.z(),
                    current.x() + roomSize, current.z(), roomColor);
            addNeighbor(colors, pending, segments, current.x(), current.z() - stride,
                    current.x(), current.z() - 1, roomColor);
            addNeighbor(colors, pending, segments, current.x(), current.z() + stride,
                    current.x(), current.z() + roomSize, roomColor);
        }
        return segments;
    }

    private static void addNeighbor(byte[] colors, Queue<Point> pending,
                                    Set<Point> segments, int roomX, int roomZ,
                                    int sampleX, int sampleZ, int roomColor) {
        if (!inside(roomX, roomZ) || !inside(sampleX, sampleZ)
                || colorAt(colors, sampleX, sampleZ) != roomColor) {
            return;
        }
        Point candidate = new Point(roomX, roomZ);
        if (segments.add(candidate)) pending.add(candidate);
    }

    private static boolean isRoomColor(int color) {
        return switch (color) {
            case 30, 63, 66, 62, 74, 82, 18 -> true;
            default -> false;
        };
    }

    private static int colorAt(byte[] colors, int x, int z) {
        return inside(x, z) ? Byte.toUnsignedInt(colors[z * MAP_SIZE + x]) : -1;
    }

    private static boolean inside(int x, int z) {
        return x >= 0 && x < MAP_SIZE && z >= 0 && z < MAP_SIZE;
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    record Location(int roomX, int roomZ, int minRoomX, int minRoomZ,
                    int stride, int roomColor, int segmentCount) {
        int offsetX() {
            return (roomX - minRoomX) / stride;
        }

        int offsetZ() {
            return (roomZ - minRoomZ) / stride;
        }
    }

    private record Point(int x, int z) {
    }
}

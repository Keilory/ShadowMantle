package com.keilory.shadowmantle.core.minimap;

/** One map decoration from the server-provided map, with its semantic player role. */
public record MinimapMarker(String assetPath, String name, int x, int z,
                            int rotation, Type type) {
    public enum Type {
        DECORATION,
        TEAMMATE,
        LOCAL_PLAYER
    }

    /** Compatibility constructor for snapshots that only distinguish player markers. */
    public MinimapMarker(String assetPath, String name, int x, int z,
                         int rotation, boolean player) {
        this(assetPath, name, x, z, rotation,
                player ? Type.TEAMMATE : Type.DECORATION);
    }

    public MinimapMarker {
        assetPath = assetPath == null ? "" : assetPath;
        name = name == null ? "" : name;
        type = type == null ? Type.DECORATION : type;
        rotation = Math.floorMod(rotation, 16);
    }

    public boolean player() {
        return type != Type.DECORATION;
    }

    public boolean localPlayer() {
        return type == Type.LOCAL_PLAYER;
    }

    public double mapPixelX() {
        return MinimapTransform.mapPixelX(x);
    }

    public double mapPixelZ() {
        return MinimapTransform.mapPixelZ(z);
    }
}

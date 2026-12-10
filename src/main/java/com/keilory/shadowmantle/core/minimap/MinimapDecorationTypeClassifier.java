package com.keilory.shadowmantle.core.minimap;

/** Maps Minecraft map decoration types to Hypixel dungeon-map player roles. */
final class MinimapDecorationTypeClassifier {
    private MinimapDecorationTypeClassifier() {
    }

    static MinimapMarker.Type classify(boolean hypixelDungeonMap,
                                       boolean frame,
                                       boolean blueMarker,
                                       boolean player) {
        // Hypixel uses FRAME for the local player and BLUE_MARKER for teammates.
        if (hypixelDungeonMap && frame) return MinimapMarker.Type.LOCAL_PLAYER;
        if (blueMarker || player) return MinimapMarker.Type.TEAMMATE;
        return MinimapMarker.Type.DECORATION;
    }
}

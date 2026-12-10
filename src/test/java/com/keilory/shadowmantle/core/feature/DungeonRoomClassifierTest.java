package com.keilory.shadowmantle.core.feature;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DungeonRoomClassifierTest {
    @Test
    void prioritizesSpecificRoomEvidenceOverGenericCombat() {
        assertEquals("Blood Room", DungeonRoomClassifier.classifyEvidence(
                true, true, true, true, true, true));
        assertEquals("Boss", DungeonRoomClassifier.classifyEvidence(
                false, true, true, true, true, true));
        assertEquals("Mini-boss", DungeonRoomClassifier.classifyEvidence(
                false, false, true, true, true, true));
        assertEquals("Fairy", DungeonRoomClassifier.classifyEvidence(
                false, false, false, true, true, true));
        assertEquals("Puzzle", DungeonRoomClassifier.classifyEvidence(
                false, false, false, false, true, true));
        assertEquals("Combat", DungeonRoomClassifier.classifyEvidence(
                false, false, false, false, false, true));
        assertEquals("Unclassified", DungeonRoomClassifier.classifyEvidence(
                false, false, false, false, false, false));
    }

    @Test
    void mapsHypixelRoomMapColorsToRoomCategories() {
        assertEquals(DungeonRoomContext.Type.ENTRANCE,
                DungeonRoomClassifier.typeForMapColor(30));
        assertEquals(DungeonRoomContext.Type.ROOM,
                DungeonRoomClassifier.typeForMapColor(63));
        assertEquals(DungeonRoomContext.Type.PUZZLE,
                DungeonRoomClassifier.typeForMapColor(66));
        assertEquals(DungeonRoomContext.Type.TRAP,
                DungeonRoomClassifier.typeForMapColor(62));
        assertEquals(DungeonRoomContext.Type.MINIBOSS,
                DungeonRoomClassifier.typeForMapColor(74));
        assertEquals(DungeonRoomContext.Type.FAIRY,
                DungeonRoomClassifier.typeForMapColor(82));
        assertEquals(DungeonRoomContext.Type.BLOOD,
                DungeonRoomClassifier.typeForMapColor(18));
        assertEquals(DungeonRoomContext.Type.UNKNOWN,
                DungeonRoomClassifier.typeForMapColor(0));
        assertEquals(DungeonRoomContext.Type.UNKNOWN,
                DungeonRoomClassifier.typeForMapColor(85));
    }

    @Test
    void selectsTheLocalPlayersNamedMapMarkerInMultiplayerDungeons() {
        assertEquals(1, DungeonRoomClassifier.selectLocalPlayerMarker(
                java.util.List.of("PartyMate", "Keilory", "OtherPlayer"),
                "Keilory", "Keilory"));
        assertEquals(0, DungeonRoomClassifier.selectLocalPlayerMarker(
                java.util.List.of("Keilory"), "Keilory", "Keilory"));
    }

    @Test
    void refusesAmbiguousOrForeignMapMarkersInsteadOfClassifyingAnotherPlayersRoom() {
        assertEquals(-1, DungeonRoomClassifier.selectLocalPlayerMarker(
                java.util.List.of("PartyMate", "OtherPlayer"), "Keilory", "Keilory"));
        assertEquals(-1, DungeonRoomClassifier.selectLocalPlayerMarker(
                java.util.List.of("Keilory", "Keilory"), "Keilory", "Keilory"));
        assertEquals(-1, DungeonRoomClassifier.selectLocalPlayerMarker(
                java.util.List.of("", ""), "Keilory", "Keilory"));
        assertEquals(0, DungeonRoomClassifier.selectLocalPlayerMarker(
                java.util.List.of(""), "Keilory", "Keilory"));
    }

    @Test
    void parsesFloorFromTabOrSidebarText() {
        assertEquals("F1", DungeonRoomClassifier.parseFloor("Dungeon: The Catacombs (F1)"));
        assertEquals("M7", DungeonRoomClassifier.parseFloor("Master Mode M7"));
        assertEquals("Entrance", DungeonRoomClassifier.parseFloor("Dungeon: Entrance"));
        assertEquals("UNKNOWN", DungeonRoomClassifier.parseFloor("Area: Dungeon"));
    }

    @Test
    void doesNotDowngradeResolvedRoomEvidenceWhenTransientSignalsDisappear() {
        assertFalse(DungeonRoomClassifier.shouldReplaceEvidence(
                DungeonRoomContext.Type.ROOM, 0.65,
                DungeonRoomContext.Type.UNKNOWN, 0.0));
        assertFalse(DungeonRoomClassifier.shouldReplaceEvidence(
                DungeonRoomContext.Type.BOSS, 0.98,
                DungeonRoomContext.Type.ROOM, 0.80));
        assertTrue(DungeonRoomClassifier.shouldReplaceEvidence(
                DungeonRoomContext.Type.ROOM, 0.65,
                DungeonRoomContext.Type.PUZZLE, 1.0));
    }

    @Test
    void recognizesPuzzleCompletionAndWatcherBossDialogueAsStrongSignals() {
        assertTrue(DungeonRoomClassifier.isPuzzleSignal("PUZZLE SOLVED! Player completed Tic Tac Toe!"));
        assertTrue(DungeonRoomClassifier.isPuzzleSignal("PUZZLE FAILED!"));
        assertFalse(DungeonRoomClassifier.isPuzzleSignal("Puzzle room discovered"));
        assertTrue(DungeonRoomClassifier.isWatcherBossMessage("[BOSS] The Watcher: Go, fight!"));
        assertFalse(DungeonRoomClassifier.isWatcherBossMessage("[BOSS] Bonzo: Sike"));
    }

    @Test
    void recognizesHypixelCatacombsTabFormat() {
        assertTrue(DungeonMobGlow.containsDungeonMarker(
                "§b§lDungeon: §r§7The Catacombs (F7)"));
        assertTrue(DungeonMobGlow.containsDungeonMarker(
                "§b§lDungeon: §r§7The Catacombs (M4)"));
        assertTrue(DungeonMobGlow.containsDungeonMarker("Area: Dungeon"));
        assertTrue(DungeonMobGlow.containsDungeonMarker("Dungeon: The Catacombs"));
        assertTrue(DungeonMobGlow.containsDungeonMarker("Dungeon: The Catacombs (F1)"));
        assertFalse(DungeonMobGlow.containsDungeonMarker("Area: Dungeon Hub"));
        assertFalse(DungeonMobGlow.containsDungeonMarker("Dungeon: The Rift"));
        assertFalse(DungeonMobGlow.containsDungeonMarker("The Catacombs"));
    }
}

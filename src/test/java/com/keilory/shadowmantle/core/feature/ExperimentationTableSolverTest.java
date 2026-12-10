package com.keilory.shadowmantle.core.feature;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExperimentationTableSolverTest {
    @Test
    void memoryGamePhasesAreReadFromTheControlItem() {
        for (ExperimentationTableRules.Game game : List.of(
                ExperimentationTableRules.Game.CHRONOMATRON,
                ExperimentationTableRules.Game.ULTRASEQUENCER)) {
            assertEquals(ExperimentationTableRules.Phase.REVEAL,
                    ExperimentationTableRules.phaseFromControl(game, "glowstone"));
            assertEquals(ExperimentationTableRules.Phase.ANSWER,
                    ExperimentationTableRules.phaseFromControl(game, "clock"));
        }
    }

    @Test
    void titlesResolveToTheExpectedMiniGame() {
        assertEquals(ExperimentationTableRules.Game.CHRONOMATRON,
                ExperimentationTableRules.gameFromTitle("§aChronomatron"));
        assertEquals(ExperimentationTableRules.Game.ULTRASEQUENCER,
                ExperimentationTableRules.gameFromTitle("Ultrasequencer"));
        assertEquals(ExperimentationTableRules.Game.SUPERPAIRS,
                ExperimentationTableRules.gameFromTitle("Superpairs"));
        assertEquals(ExperimentationTableRules.Game.NONE,
                ExperimentationTableRules.gameFromTitle("Experimentation Table Stats"));
    }

    @Test
    void annotationColorIsTheRgbInverseOfTheSlotColor() {
        assertEquals(0xFFFFFF, ExperimentationTableRules.inverseRgb(0x000000));
        assertEquals(0x000000, ExperimentationTableRules.inverseRgb(0xFFFFFF));
        assertEquals(0x00FFFF, ExperimentationTableRules.inverseRgb(0xFF0000));
    }

    @Test
    void chronomatronRevealMarkersIncludeColoredTerracottaButNotGlass() {
        assertTrue(ExperimentationTableRules.isRevealMarker("red_terracotta"));
        assertTrue(ExperimentationTableRules.isRevealMarker("stained_hardened_clay"));
        assertFalse(ExperimentationTableRules.isRevealMarker("red_stained_glass_pane"));
        assertFalse(ExperimentationTableRules.isRevealMarker("red_dye"));
    }

    @Test
    void chronomatronFindsColorTokensInItemAndDisplayNames() {
        assertEquals("lime", ExperimentationTableRules.chronomatronColor(
                "lime_terracotta", "Lime Terracotta"));
        assertEquals("light_blue", ExperimentationTableRules.chronomatronColor(
                "stained_clay", "Light Blue Stained Clay"));
        assertEquals("red", ExperimentationTableRules.chronomatronColor(
                "red_stained_glass_pane", "Red Stained Glass Pane"));
        assertNull(ExperimentationTableRules.chronomatronColor("stone", "Stone"));
    }

    @Test
    void duplicateHighlightedTilesProduceOneChronomatronEvent() {
        List<ExperimentationTableRules.SlotView> board = List.of(
                new ExperimentationTableRules.SlotView(10, "red_wool", "Red Wool", 1, true),
                new ExperimentationTableRules.SlotView(11, "red_wool", "Red Wool", 1, true),
                new ExperimentationTableRules.SlotView(12, "blue_wool", "Blue Wool", 1, false)
        );
        assertEquals(java.util.Set.of("red"),
                ExperimentationTableRules.activeChronomatronColors(board));
    }

    @Test
    void chronomatronLabelsEveryTileWithThePositionsOfItsColor() {
        assertEquals(Map.of(10, "1,3", 11, "1,3", 12, "2"),
                ExperimentationTableRules.chronomatronLabels(
                        List.of("red", "blue", "red"),
                        Map.of(10, "red", 11, "red", 12, "blue")));
    }

    @Test
    void chronomatronPlaybackUsesOneStableTileForEachColor() {
        Map<Integer, String> board = Map.of(
                10, "red", 11, "red", 12, "red", 20, "blue", 21, "blue");
        assertEquals(List.of(10, 20),
                ExperimentationTableRules.chronomatronClickOrder(
                        List.of("red", "blue"), board));
        assertEquals(List.of(10, 20, 10),
                ExperimentationTableRules.chronomatronClickOrder(
                        List.of("red", "blue", "red"), board));
    }

    @Test
    void ultrasequencerReadsNumericLabelsBeforeFallingBackToStackQuantities() {
        assertEquals(4, ExperimentationTableRules.sequenceNumber("minecraft:red_dye", "4", 1));
        assertEquals(2, ExperimentationTableRules.sequenceNumber("minecraft:lime_dye", "Lime Dye", 2));
        assertEquals(5, ExperimentationTableRules.sequenceNumber("minecraft:stone", "5", 1));
        assertNull(ExperimentationTableRules.sequenceNumber("minecraft:stone", "Stone", 5));
        assertNull(ExperimentationTableRules.sequenceNumber("minecraft:red_dye", "Red Dye", 40));
    }

    @Test
    void ultrasequencerPrefersCompleteLabelsAndUsesCompleteQuantityBoardAsFallback() {
        List<ExperimentationTableRules.SlotView> named = List.of(
                new ExperimentationTableRules.SlotView(11, "red_dye", "1", 3, false),
                new ExperimentationTableRules.SlotView(15, "blue_dye", "2", 1, false),
                new ExperimentationTableRules.SlotView(20, "green_dye", "3", 2, false)
        );
        assertEquals(Map.of(1, 11, 2, 15, 3, 20),
                ExperimentationTableRules.readUltrasequencer(named));

        List<ExperimentationTableRules.SlotView> counted = List.of(
                new ExperimentationTableRules.SlotView(11, "red_dye", "Red Dye", 1, false),
                new ExperimentationTableRules.SlotView(15, "blue_dye", "Blue Dye", 2, false),
                new ExperimentationTableRules.SlotView(20, "green_dye", "Green Dye", 3, false)
        );
        assertEquals(Map.of(1, 11, 2, 15, 3, 20),
                ExperimentationTableRules.readUltrasequencer(counted));
    }

    @Test
    void incompleteOrAmbiguousUltrasequencerBoardsAreRejected() {
        Map<Integer, Integer> missingNumber = Map.of(1, 11, 3, 15);
        Map<Integer, Integer> repeatedSlot = Map.of(1, 11, 2, 11);
        List<ExperimentationTableRules.SlotView> duplicateLabels = List.of(
                new ExperimentationTableRules.SlotView(11, "red_dye", "1", 1, false),
                new ExperimentationTableRules.SlotView(15, "blue_dye", "1", 1, false)
        );

        assertFalse(ExperimentationTableRules.isCompleteUltrasequence(missingNumber));
        assertFalse(ExperimentationTableRules.isCompleteUltrasequence(repeatedSlot));
        assertTrue(ExperimentationTableRules.ultrasequencerLabels(missingNumber).isEmpty());
        assertTrue(ExperimentationTableRules.ultrasequencerClickOrder(missingNumber).isEmpty());
        assertTrue(ExperimentationTableRules.readUltrasequencer(duplicateLabels).isEmpty());
    }

    @Test
    void ultrasequencerOverlayAndPlaybackFollowAscendingNumbers() {
        Map<Integer, Integer> board = Map.of(3, 20, 1, 11, 2, 15);
        assertEquals(Map.of(11, "1", 15, "2", 20, "3"),
                ExperimentationTableRules.ultrasequencerLabels(board));
        assertEquals(List.of(11, 15, 20),
                ExperimentationTableRules.ultrasequencerClickOrder(board));
    }

    @Test
    void superpairsAssignsTheSameLabelToMatchingCards() {
        Map<Integer, String> cards = Map.of(
                9, "minecraft:diamond|diamond",
                14, "minecraft:emerald|emerald",
                22, "minecraft:diamond|diamond");
        assertEquals(Map.of(9, "1", 14, "2", 22, "1"),
                ExperimentationTableRules.superpairsLabels(cards));
    }

    @Test
    void superpairsIgnoresCardBacksAndControlItems() {
        assertNull(ExperimentationTableRules.superpairsFingerprint(
                "black_stained_glass", "Black Stained Glass"));
        assertNull(ExperimentationTableRules.superpairsFingerprint("clock", "Clock"));
        assertNull(ExperimentationTableRules.superpairsFingerprint("black_dye", "Black Dye"));
    }
}

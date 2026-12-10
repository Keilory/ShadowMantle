package com.keilory.shadowmantle.bazaar;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScreenClassifierTest {
    @Test
    void recognizesRomanNumeralCatacombsFloors() {
        assertEquals(DungeonChestScreenType.SELECTION, ScreenClassifier.classify("The Catacombs - Floor I"));
        assertEquals(DungeonChestScreenType.SELECTION, ScreenClassifier.classify("The Catacombs - Floor VII"));
    }

    @Test
    void preservesNumericCatacombsFloorFormat() {
        assertEquals(DungeonChestScreenType.SELECTION, ScreenClassifier.classify("The Catacombs - Floor 7"));
    }

    @Test
    void normalizesCaseWhitespaceFormattingAndNbsp() {
        assertEquals(DungeonChestScreenType.SELECTION,
                ScreenClassifier.classify("  tHe   cAtAcOmBs\u00A0-   fLoOr   vIi  "));
        assertEquals(DungeonChestScreenType.SELECTION,
                ScreenClassifier.classify("§6The Catacombs §f- Floor §eI"));
    }

    @Test
    void recognizesCroesusAndRewardChestTitles() {
        assertEquals(DungeonChestScreenType.CROESUS, ScreenClassifier.classify("Croesus"));
        assertEquals(DungeonChestScreenType.CROESUS, ScreenClassifier.classify("§6CROESUS"));
        assertEquals(DungeonChestScreenType.OTHER, ScreenClassifier.classify("Wood"));
        assertEquals(DungeonChestScreenType.OTHER, ScreenClassifier.classify("§bDiamond Chest"));
        assertEquals(DungeonChestScreenType.REWARD, ScreenClassifier.classify("Wood", true));
        assertEquals(DungeonChestScreenType.REWARD, ScreenClassifier.classify("§bDiamond Chest", true));
    }

    @Test
    void classifiesUnrelatedTitlesAsOther() {
        assertEquals(DungeonChestScreenType.OTHER, ScreenClassifier.classify("Dungeon Hub"));
        assertEquals(DungeonChestScreenType.OTHER, ScreenClassifier.classify("The Catacombs"));
        assertEquals(DungeonChestScreenType.OTHER, ScreenClassifier.classify("Bazaar"));
        assertEquals(DungeonChestScreenType.OTHER, ScreenClassifier.classify("Diamond"));
        assertEquals(DungeonChestScreenType.OTHER, ScreenClassifier.classify("Diamond Chest", false));
    }
}

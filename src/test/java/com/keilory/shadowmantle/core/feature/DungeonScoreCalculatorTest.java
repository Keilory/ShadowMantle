package com.keilory.shadowmantle.core.feature;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DungeonScoreCalculatorTest {
    @Test
    void matchesNefScoreComponentsForAF7Run() {
        DungeonScoreCalculator.Estimate estimate = DungeonScoreCalculator.estimate(
                new DungeonScoreCalculator.Inputs(
                        "F7", 1, 1, false, 90.0, 100.0,
                        6, true, 1380, false));

        assertEquals(84, estimate.skillMinimum());
        assertEquals(54, estimate.roomsMinimum());
        assertEquals(40, estimate.secretsMinimum());
        assertEquals(74, estimate.speedMinimum());
        assertEquals(15, estimate.bonusMinimum());
        assertEquals(267, estimate.minimum());
        assertEquals("A", estimate.minimumRank());
        assertTrue(estimate.isExact());
    }

    @Test
    void spiritPetRemovesOneDeathFromThePenaltyCounter() {
        DungeonScoreCalculator.Estimate withoutSpirit = DungeonScoreCalculator.estimate(
                new DungeonScoreCalculator.Inputs("F1", 1, 0, false,
                        100.0, 0.0, 0, false, 100, false));
        DungeonScoreCalculator.Estimate withSpirit = DungeonScoreCalculator.estimate(
                new DungeonScoreCalculator.Inputs("F1", 1, 0, true,
                        100.0, 0.0, 0, false, 100, false));

        assertEquals(98, withoutSpirit.skillMinimum());
        assertEquals(100, withSpirit.skillMinimum());
    }

    @Test
    void appliesFourteenPointPenaltyForEachFailedPuzzle() {
        DungeonScoreCalculator.Estimate estimate = DungeonScoreCalculator.estimate(
                new DungeonScoreCalculator.Inputs("F1", 0, 2, false,
                        0.0, 0.0, 0, false, 0, false));

        assertEquals(72, estimate.skillMinimum());
    }

    @Test
    void bloodDoorAddsNinePercentagePointsToRoomClearBeforeScoring() {
        DungeonScoreCalculator.Estimate closed = DungeonScoreCalculator.estimate(
                new DungeonScoreCalculator.Inputs("F7", 0, 0, false,
                        90.0, 0.0, 0, false, 0, false));
        DungeonScoreCalculator.Estimate open = DungeonScoreCalculator.estimate(
                new DungeonScoreCalculator.Inputs("F7", 0, 0, false,
                        90.0, 0.0, 0, false, 0, true));

        assertEquals(54, closed.roomsMinimum());
        assertEquals(59, open.roomsMinimum());
    }

    @Test
    void capsCryptsAtFiveAndAddsTenForPaul() {
        DungeonScoreCalculator.Estimate estimate = DungeonScoreCalculator.estimate(
                new DungeonScoreCalculator.Inputs("F1", 0, 0, false,
                        100.0, 100.0, 9, true, 0, false));

        assertEquals(15, estimate.bonusMinimum());
        assertEquals(315, estimate.minimum());
        assertEquals("S+", estimate.minimumRank());
    }

    @Test
    void usesNefSecretRequirementsForNormalAndMasterFloors() {
        assertEquals(40, scoreForSecrets("E0", 20.0));
        assertEquals(40, scoreForSecrets("F0", 20.0));
        assertEquals(40, scoreForSecrets("F1", 30.0));
        assertEquals(40, scoreForSecrets("F2", 40.0));
        assertEquals(40, scoreForSecrets("F3", 50.0));
        assertEquals(40, scoreForSecrets("F4", 60.0));
        assertEquals(40, scoreForSecrets("F5", 70.0));
        assertEquals(40, scoreForSecrets("F6", 85.0));
        assertEquals(40, scoreForSecrets("F7", 100.0));
        assertEquals(40, scoreForSecrets("M1", 30.0));
        assertEquals(40, scoreForSecrets("M7", 100.0));
    }

    @Test
    void followsNefFloorSpecificSpeedAdjustments() {
        assertEquals(100, DungeonScoreCalculator.speedScore("F1", 600));
        assertEquals(90, DungeonScoreCalculator.speedScore("F1", 720));
        assertEquals(100, DungeonScoreCalculator.speedScore("F4", 720));
        assertEquals(100, DungeonScoreCalculator.speedScore("F7", 840));
        assertEquals(90, DungeonScoreCalculator.speedScore("F7", 960));
        assertEquals(100, DungeonScoreCalculator.speedScore("M1", 480));
        assertEquals(90, DungeonScoreCalculator.speedScore("M1", 600));
        assertEquals(100, DungeonScoreCalculator.speedScore("M6", 600));
        assertEquals(100, DungeonScoreCalculator.speedScore("M7", 840));
        assertEquals(100, DungeonScoreCalculator.speedScore("Entrance", 600));
        assertEquals(100, DungeonScoreCalculator.speedScore("F1", -1));
    }

    @Test
    void treatsUnknownInputsLikeNefDefaultsInsteadOfInventingRanges() {
        DungeonScoreCalculator.Estimate estimate = DungeonScoreCalculator.estimate(
                new DungeonScoreCalculator.Inputs("F1", null, null, null,
                        null, null, null, null, null, null));

        assertEquals(100, estimate.skillMinimum());
        assertEquals(0, estimate.roomsMinimum());
        assertEquals(0, estimate.secretsMinimum());
        assertEquals(100, estimate.speedMinimum());
        assertEquals(0, estimate.bonusMinimum());
        assertEquals(200, estimate.minimum());
        assertEquals(200, estimate.maximum());
        assertTrue(estimate.isExact());
    }

    @Test
    void computesTheNefSPlusSecretTarget() {
        DungeonScoreCalculator.SecretTarget f1 = DungeonScoreCalculator.requiredSecretsForSPlus(
                new DungeonScoreCalculator.Inputs("F1", 0, 0, false,
                        100.0, 0.0, 0, false, 0, false));
        DungeonScoreCalculator.SecretTarget f7 = DungeonScoreCalculator.requiredSecretsForSPlus(
                new DungeonScoreCalculator.Inputs("F7", 0, 0, false,
                        100.0, 0.0, 0, false, 0, false));

        assertEquals("30%", f1.display());
        assertEquals("100%", f7.display());
    }

    @Test
    void marksSPlusUnreachableWhenMoreThanFortySecretPointsAreNeeded() {
        DungeonScoreCalculator.SecretTarget target = DungeonScoreCalculator.requiredSecretsForSPlus(
                new DungeonScoreCalculator.Inputs("F7", 30, 0, false,
                        100.0, 0.0, 0, false, 0, false));

        assertFalse(target.reachable());
        assertEquals("unreachable", target.display());
    }

    @Test
    void usesNefRankThresholds() {
        assertEquals("D", DungeonScoreCalculator.rankFor(99));
        assertEquals("C", DungeonScoreCalculator.rankFor(100));
        assertEquals("B", DungeonScoreCalculator.rankFor(160));
        assertEquals("A", DungeonScoreCalculator.rankFor(230));
        assertEquals("S", DungeonScoreCalculator.rankFor(270));
        assertEquals("S+", DungeonScoreCalculator.rankFor(300));
    }

    private static int scoreForSecrets(String floor, double percent) {
        return DungeonScoreCalculator.estimate(new DungeonScoreCalculator.Inputs(
                floor, 0, 0, false, 0.0, percent,
                0, false, 0, false)).secretsMinimum();
    }
}

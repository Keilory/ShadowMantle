package com.keilory.shadowmantle.core.feature;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DungeonScoreTrackerTest {
    @Test
    void derivesHudRankFromDisplayedScore() {
        assertEquals("D", DungeonScoreTracker.displayRankForScore(99));
        assertEquals("C", DungeonScoreTracker.displayRankForScore(100));
        assertEquals("B", DungeonScoreTracker.displayRankForScore(160));
        assertEquals("A", DungeonScoreTracker.displayRankForScore(230));
        assertEquals("S", DungeonScoreTracker.displayRankForScore(270));
        assertEquals("S+", DungeonScoreTracker.displayRankForScore(300));
    }

    @Test
    void formatsCompactScoreAndRankForTheMinimapFooter() {
        assertEquals("300  ·  S+", DungeonScoreTracker.compactScoreText(300, "S+"));
        assertEquals("267  ·  A", DungeonScoreTracker.compactScoreText(267, "A"));
    }

    @Test
    void parsesFakePixelTeamScoreGradeFromParentheses() {
        assertEquals("A", DungeonScoreTracker.rankFromTeamScoreResult("Team Score: 267 (A)"));
        assertEquals("B", DungeonScoreTracker.rankFromTeamScoreResult("Team Score: 217 (B)"));
        assertNull(DungeonScoreTracker.rankFromTeamScoreResult("Player Rank: S"));
    }

    @Test
    void doesNotInferNormalCompletionFromMissingResultData() {
        assertEquals("", DungeonScoreTracker.completedNormallyValue(null, null));
        assertEquals("true", DungeonScoreTracker.completedNormallyValue(267, null));
        assertEquals("true", DungeonScoreTracker.completedNormallyValue(null, "A"));
    }

    @Test
    void parsesServerIdWithoutMistakingTheServerInfoHeadingForAValue() {
        assertEquals("sbdung-5", DungeonScoreTracker.serverFromTab(
                "Server Info | Server Info | Area: Dungeon | Server: sbdung-5"));
        assertNull(DungeonScoreTracker.serverFromTab(
                "Server Info | Server Info | Area: Dungeon"));
    }

    @Test
    void recognizesEntranceFromWatcherTransitionMessage() {
        assertEquals("E", DungeonScoreTracker.floorFromMessage(
                "[BOSS] The Watcher: Congratulations, you made it through the Entrance."));
        assertNull(DungeonScoreTracker.floorFromMessage(
                "[BOSS] The Watcher: You have proven yourself. You may pass."));
    }

    @Test
    void prefersThePartyWideDeathCounterInsideParentheses() {
        assertEquals(3, DungeonScoreTracker.partyDeathsFromTab("Deaths: 1 (3)"));
        assertNull(DungeonScoreTracker.partyDeathsFromTab("Deaths: 2"));
        assertNull(DungeonScoreTracker.partyDeathsFromTab("No dungeon counters"));
    }

    @Test
    void readsPaulMayorFromTablistAndClearsTheBonusForOtherMayors() {
        assertTrue(DungeonScoreTracker.paulBonusFromTab("Current Mayor: Paul"));
        assertTrue(DungeonScoreTracker.paulBonusFromTab("Winner: Paul"));
        assertFalse(DungeonScoreTracker.paulBonusFromTab("Current Mayor: Diana"));
        assertNull(DungeonScoreTracker.paulBonusFromTab("No mayor data"));
    }

    @Test
    void treatsCryptProgressFractionsAsZeroCompletedCrypts() {
        assertEquals(3, DungeonScoreTracker.cryptCountFromTab("Crypts: 3"));
        assertEquals(0, DungeonScoreTracker.cryptCountFromTab("Crypts: 3/5"));
        assertNull(DungeonScoreTracker.cryptCountFromTab("No crypt counter"));
    }

    @Test
    void recognizesDungeonChatEventsUsedByTheScoreCalculator() {
        assertTrue(DungeonScoreTracker.isPuzzleFailureMessage("PUZZLE FAIL!"));
        assertFalse(DungeonScoreTracker.isPuzzleFailureMessage("Puzzle Failed!"));
        assertTrue(DungeonScoreTracker.isSpiritPetPenaltyMessage(
                "Your Spirit Pet reduced your death score penalty to 1!"));
        assertTrue(DungeonScoreTracker.isSpiritPetPenaltyMessage(
                "[NEF] I died with Spirit Pet, so my kill doesn't count"));
        assertTrue(DungeonScoreTracker.isBloodDoorOpenedMessage(
                "The BLOOD DOOR has been opened!"));
    }
}

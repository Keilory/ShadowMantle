package com.keilory.shadowmantle.core.feature;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DungeonRunHistoryRecorderTest {
    @Test
    void filtersChatEventsByDungeonTelemetryKeywords() {
        assertTrue(DungeonRunHistoryRecorder.isRelevantChat("You found a secret!"));
        assertTrue(DungeonRunHistoryRecorder.isRelevantChat("[BOSS] The Watcher has arrived"));
        assertFalse(DungeonRunHistoryRecorder.isRelevantChat("Hello party"));
        assertFalse(DungeonRunHistoryRecorder.isRelevantChat(null));
    }

    @Test
    void extractsOnlyRecognizedTabMetricsAsHistoryEvidence() {
        assertEquals(
                "Area: Dungeon | Deaths: 1 (3) | Server: sbdung-5",
                DungeonRunHistoryRecorder.collectHistoryEvidence(
                        "Area: Dungeon\nChat line\nDeaths: 1 (3)\nServer: sbdung-5\nOther"));
    }

    @Test
    void returnsEmptyEvidenceForMissingTabText() {
        assertEquals("", DungeonRunHistoryRecorder.collectHistoryEvidence(null));
        assertEquals("", DungeonRunHistoryRecorder.collectHistoryEvidence("  "));
    }
}

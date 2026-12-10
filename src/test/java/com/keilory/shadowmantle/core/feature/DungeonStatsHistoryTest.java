package com.keilory.shadowmantle.core.feature;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DungeonStatsHistoryTest {
    @Test
    void labelsInternalRoomContributionSeparatelyFromServerExploration() {
        String header = DungeonStatsHistory.snapshotHeader();

        assertTrue(header.contains(",rooms_min,rooms_max,"));
        assertFalse(header.contains("exploration_min"));
        assertFalse(header.contains("exploration_max"));
    }

    @Test
    void labelsPartyDeathsInBothHistoryHeaders() {
        assertTrue(DungeonStatsHistory.runsHeader().contains(",party_deaths,"));
        assertTrue(DungeonStatsHistory.snapshotHeader().contains(",party_deaths,"));
    }

    @Test
    void recognizesLegacyRunHeaderForSafeMigration() {
        String legacy = DungeonStatsHistory.runsHeader().replace("party_deaths", "deaths");

        assertTrue(DungeonStatsHistory.isLegacyRunsHeader(legacy));
        assertTrue(DungeonStatsHistory.isLegacyRunsHeader("\uFEFF" + legacy));
        assertFalse(DungeonStatsHistory.isLegacyRunsHeader(DungeonStatsHistory.runsHeader()));
    }

    @Test
    void recognizesLegacySnapshotHeadersForSafeMigration() {
        String legacyCurrent = DungeonStatsHistory.snapshotHeader()
                .replace("party_deaths", "deaths");
        String legacyExploration = legacyCurrent
                .replace("rooms_min", "exploration_min")
                .replace("rooms_max", "exploration_max");

        assertTrue(DungeonStatsHistory.isLegacySnapshotHeader(legacyCurrent));
        assertTrue(DungeonStatsHistory.isLegacySnapshotHeader(legacyExploration));
        assertTrue(DungeonStatsHistory.isLegacySnapshotHeader("\uFEFF" + legacyExploration));
        assertFalse(DungeonStatsHistory.isLegacySnapshotHeader(DungeonStatsHistory.snapshotHeader()));
    }
}

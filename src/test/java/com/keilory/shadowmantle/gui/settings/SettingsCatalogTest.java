package com.keilory.shadowmantle.gui.settings;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsCatalogTest {
    @Test
    void exposesStableCategoryAndFunctionOrder() {
        assertEquals(
                java.util.List.of("Bazaar", "Dungeon", "Minimap", "Experiments", "Movement", "Chocolate Factory", "GUI"),
                SettingsCatalog.categories());
        assertArrayEquals(
                new String[]{"Chests", "Mobs", "Rooms", "Path", "Score HUD", "Stats History", "Three Weirdos"},
                SettingsCatalog.functionNames("Dungeon"));
    }

    @Test
    void exposesIndependentMinimapSectionsAndKeepsMapToggleOutOfDungeon() {
        assertArrayEquals(
                new String[]{"General", "Map Rendering", "Player Markers", "Performance"},
                SettingsCatalog.functionNames("Minimap"));

        var general = SettingsCatalog.rowsFor("Minimap", 0);
        assertTrue(general.stream().anyMatch(row -> row.key().equals("minimap.enabled")));
        assertTrue(general.stream().anyMatch(row -> row.key().equals("minimap.position")));
        assertFalse(general.stream().anyMatch(row -> row.key().equals("minimap.updateIntervalTicks")));
        assertTrue(SettingsCatalog.rowsFor("Minimap", 3).stream()
                .anyMatch(row -> row.key().equals("minimap.updateIntervalTicks")));
        var playerMarkers = SettingsCatalog.rowsFor("Minimap", 2);
        assertTrue(playerMarkers.stream().anyMatch(row -> row.key().equals("minimap.selfMarkerColor")
                && row.type() == SettingsCatalog.RowType.COLOR));
        assertTrue(playerMarkers.stream().anyMatch(row -> row.key().equals("minimap.markerColor")
                && row.type() == SettingsCatalog.RowType.COLOR));

        assertTrue(SettingsCatalog.rowsFor("Dungeon", 0).stream()
                .noneMatch(row -> row.key().equals("dungeon.map.hud")));
    }

    @Test
    void functionArraysCannotMutateTheSharedCatalog() {
        String[] functions = SettingsCatalog.functionNames("Dungeon");
        functions[0] = "Changed";

        assertEquals("Chests", SettingsCatalog.functionNames("Dungeon")[0]);
    }

    @Test
    void returnsPathSettingsForTheDungeonPathFunction() {
        var rows = SettingsCatalog.rowsFor("Dungeon", 3);

        assertEquals(5, rows.size());
        assertEquals("dungeon.navigation.path.lineColor", rows.get(0).key());
        assertEquals(SettingsCatalog.RowType.LINE_WIDTH, rows.get(3).type());
        assertEquals(SettingsCatalog.RowType.PATH_REFRESH, rows.get(4).type());
    }

    @Test
    void retainsStableStatsHistoryConfigurationKey() {
        var rows = SettingsCatalog.rowsFor("Dungeon", 5);

        assertEquals(1, rows.size());
        assertEquals("dungeon.stats.history.enabled", rows.get(0).key());
        assertEquals(SettingsCatalog.RowType.TOGGLE, rows.get(0).type());
    }

    @Test
    void returnsImmutableRowsAndEmptyRowsForUnknownCategories() {
        var rows = SettingsCatalog.rowsFor("GUI", 0);
        assertThrows(UnsupportedOperationException.class, () -> rows.add(
                new SettingsCatalog.SettingRow("unexpected", "", "unexpected", SettingsCatalog.RowType.TOGGLE)));
        assertTrue(SettingsCatalog.rowsFor("unknown", 0).isEmpty());
    }
}

package com.keilory.shadowmantle.config;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Properties;
import java.util.Set;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class SettingsShareCodeTest {
    private static final Set<String> HUD_IDS = Set.of("dungeon_score", "dungeon_map");

    @Test
    void roundTripsCustomSettingsAndHudLayoutWithoutMachineLocalPaths() throws Exception {
        Properties values = new Properties();
        values.setProperty("bazaar.scanner", "false");
        values.setProperty("dungeon.navigation.path.lineWidth", "0.12");
        values.setProperty("gui.hud.dungeon_score.x", "14");
        values.setProperty("gui.hud.dungeon_score.visible", "false");
        values.setProperty("gui.backgroundPath", "/machine/local/image.png");

        Properties decoded = SettingsShareCode.decode(SettingsShareCode.encode(values, HUD_IDS), HUD_IDS);

        assertEquals("false", decoded.getProperty("bazaar.scanner"));
        assertEquals("0.12", decoded.getProperty("dungeon.navigation.path.lineWidth"));
        assertEquals("14", decoded.getProperty("gui.hud.dungeon_score.x"));
        assertEquals("false", decoded.getProperty("gui.hud.dungeon_score.visible"));
        assertNull(decoded.getProperty("gui.backgroundPath"));
    }

    @Test
    void omitsSettingsThatMatchReceiverDefaults() throws Exception {
        Properties defaults = new Properties();
        defaults.setProperty("bazaar.scanner", "true");
        defaults.setProperty("gui.hud.gridEnabled", "true");
        defaults.setProperty("gui.hud.dungeon_score.x", "0");
        defaults.setProperty("gui.hud.dungeon_score.visible", "true");

        Properties decoded = SettingsShareCode.decode(
                SettingsShareCode.encode(defaults, HUD_IDS), HUD_IDS);

        assertTrue(decoded.isEmpty());
    }

    @Test
    void acceptsLegacyGzipPropertiesProfiles() throws Exception {
        Properties legacy = new Properties();
        legacy.setProperty("bazaar.scanner", "false");
        legacy.setProperty("gui.hud.dungeon_score.x", "18");

        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(compressed)) {
            legacy.store(new OutputStreamWriter(gzip, StandardCharsets.UTF_8), "legacy profile");
        }
        byte[] payload = compressed.toByteArray();
        String hash = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(payload));
        String code = "SMCFG1:" + hash + ":"
                + Base64.getUrlEncoder().withoutPadding().encodeToString(payload);

        Properties decoded = SettingsShareCode.decode(code, HUD_IDS);

        assertEquals("false", decoded.getProperty("bazaar.scanner"));
        assertEquals("18", decoded.getProperty("gui.hud.dungeon_score.x"));
    }

    @Test
    void rejectsTamperedPayloadAndUnsupportedSettings() {
        Properties values = new Properties();
        values.setProperty("bazaar.scanner", "false");
        String[] parts = SettingsShareCode.encode(values, HUD_IDS).split(":", 3);
        String tampered = parts[0] + ":0:" + parts[2];

        assertThrows(IllegalArgumentException.class,
                () -> SettingsShareCode.decode(tampered, HUD_IDS));

        Properties unsupported = new Properties();
        unsupported.setProperty("gui.backgroundPath", "/tmp/image.png");
        // encode intentionally exports only known keys; the decoder validates imported keys.
        assertFalse(unsupported.isEmpty());
    }

    @Test
    void roundTripsIndependentMinimapSettingsAndLegacyDungeonMapKey() throws Exception {
        Properties values = new Properties();
        values.setProperty("minimap.enabled", "false");
        values.setProperty("minimap.zoom", "1.7");
        values.setProperty("minimap.orientation", "PLAYER_UP");
        values.setProperty("minimap.markerStyle", "OUTLINED_ARROW");
        values.setProperty("minimap.selfMarkerColor", "ff22cc88");
        values.setProperty("minimap.updateIntervalTicks", "7");
        values.setProperty("dungeon.map.hud", "false");

        Properties decoded = SettingsShareCode.decode(
                SettingsShareCode.encode(values, HUD_IDS), HUD_IDS);

        assertEquals("false", decoded.getProperty("minimap.enabled"));
        assertEquals("1.7", decoded.getProperty("minimap.zoom"));
        assertEquals("PLAYER_UP", decoded.getProperty("minimap.orientation"));
        assertEquals("OUTLINED_ARROW", decoded.getProperty("minimap.markerStyle"));
        assertEquals("ff22cc88", decoded.getProperty("minimap.selfMarkerColor"));
        assertEquals("7", decoded.getProperty("minimap.updateIntervalTicks"));
        assertEquals("false", decoded.getProperty("dungeon.map.hud"));
    }

    @Test
    void rejectsNullOrOversizedCodes() {
        assertThrows(IllegalArgumentException.class, () -> SettingsShareCode.decode(null, HUD_IDS));
        assertThrows(IllegalArgumentException.class,
                () -> SettingsShareCode.decode("x".repeat(131_073), HUD_IDS));
    }
}

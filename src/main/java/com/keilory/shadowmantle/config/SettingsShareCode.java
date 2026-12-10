package com.keilory.shadowmantle.config;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;

/** Owns portable settings profile formats without depending on Minecraft or file persistence. */
final class SettingsShareCode {
    private static final String SHARE_CODE_PREFIX = "SM2";
    private static final String LEGACY_SHARE_CODE_PREFIX = "SMCFG1";
    private static final int MAX_SHARE_CODE_LENGTH = 131_072;
    private static final int MAX_COMPRESSED_CONFIG_BYTES = 64 * 1024;
    private static final int MAX_UNCOMPRESSED_CONFIG_BYTES = 128 * 1024;

    private static final Set<String> SHAREABLE_KEYS = Set.of(
            "bazaar.scanner", "bazaar.tooltips", "bazaar.swapOrder",
            "chocolateFactory.upgradeDelayTicks",
            "bazaar.sellColor", "bazaar.buyColor",
            "dungeon.chests.enabled", "dungeon.chests.bestColor", "dungeon.chests.worstColor",
            "dungeon.mobs.enabled", "dungeon.mobs.color",
            "dungeon.allies.highlight", "dungeon.allies.color",
            "dungeon.chests.attackToOpen",
            "player.autoSprint", "experimentation.solver.enabled",
            "experimentation.chronomatron.enabled", "experimentation.ultrasequencer.enabled",
            "experimentation.superpairs.enabled", "experimentation.autoSolve.enabled",
            "experimentation.autoSolve.delayTicks",
            "dungeon.navigation.witherDoor.guide", "dungeon.navigation.witherDoor.highlight",
            "dungeon.navigation.bloodDoor.guide", "dungeon.navigation.bloodDoor.highlight",
            "dungeon.bloodRoom.mobHighlight", "dungeon.bloodRoom.notification",
            "dungeon.map.hud", "minimap.enabled", "minimap.size", "minimap.zoom",
            "minimap.transparency", "minimap.shape", "minimap.orientation",
            "minimap.showTerrain", "minimap.showPlayers", "minimap.showSelf",
            "minimap.updateIntervalTicks", "minimap.markerStyle", "minimap.markerSize",
            "minimap.markerColor", "minimap.selfMarkerColor", "minimap.markerOpacity", "minimap.outlineColor",
            "minimap.outlineWidth", "dungeon.score.hud.transparency",
            "dungeon.score.hud.underMap",
            "dungeon.navigation.path.lineColor", "dungeon.navigation.path.jumpColor",
            "dungeon.navigation.path.blockColor", "dungeon.navigation.path.lineWidth",
            "dungeon.threeWeirdos.chestColor", "dungeon.navigation.path.refreshInterval",
            "gui.fontScale", "gui.hud.gridEnabled",
            "gui.hud.referenceWidth", "gui.hud.referenceHeight"
    );

    private SettingsShareCode() {
    }

    static String encode(Properties values, Set<String> hudElementIds) {
        List<String> keys = shareableKeys(hudElementIds);
        List<String> presentKeys = new ArrayList<>();
        boolean hasHudOffset = hasHudOffset(values, hudElementIds);
        for (String key : keys) {
            if (!values.containsKey(key)) continue;
            String value = values.getProperty(key);
            if (("gui.hud.referenceWidth".equals(key)
                    || "gui.hud.referenceHeight".equals(key)) && !hasHudOffset) continue;
            if (isDefaultShareableValue(key, value)) continue;
            presentKeys.add(key);
        }

        try {
            ByteArrayOutputStream rawBuffer = new ByteArrayOutputStream();
            try (DataOutputStream output = new DataOutputStream(rawBuffer)) {
                output.writeByte(1);
                output.writeShort(presentKeys.size());
                for (String key : presentKeys) {
                    output.writeInt(stableKeyId(key));
                    output.writeUTF(values.getProperty(key));
                }
            }

            ByteArrayOutputStream compressedBuffer = new ByteArrayOutputStream();
            Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
            try (DeflaterOutputStream compressed = new DeflaterOutputStream(
                    compressedBuffer, deflater)) {
                compressed.write(rawBuffer.toByteArray());
            } finally {
                deflater.end();
            }

            byte[] compressed = compressedBuffer.toByteArray();
            CRC32 checksum = new CRC32();
            checksum.update(compressed);
            String checksumText = Long.toString(checksum.getValue(), 36);
            String payload = Base64.getUrlEncoder().withoutPadding().encodeToString(compressed);
            return SHARE_CODE_PREFIX + ":" + checksumText + ":" + payload;
        } catch (IOException error) {
            throw new IllegalStateException("Could not create the configuration code.", error);
        }
    }

    static Properties decode(String shareCode, Set<String> hudElementIds) throws IOException {
        if (shareCode == null || shareCode.isBlank()
                || shareCode.length() > MAX_SHARE_CODE_LENGTH) {
            throw new IllegalArgumentException("The configuration code is empty or too large.");
        }

        String[] parts = shareCode.trim().split(":", 3);
        if (parts.length != 3) {
            throw new IllegalArgumentException("Unknown configuration code format.");
        }

        boolean legacy = LEGACY_SHARE_CODE_PREFIX.equals(parts[0]);
        if (!legacy && !SHARE_CODE_PREFIX.equals(parts[0])) {
            throw new IllegalArgumentException("Unknown configuration code format.");
        }

        byte[] compressed;
        try {
            compressed = Base64.getUrlDecoder().decode(parts[2]);
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("The configuration code is not valid Base64.", error);
        }
        if (compressed.length == 0 || compressed.length > MAX_COMPRESSED_CONFIG_BYTES) {
            throw new IllegalArgumentException("The configuration payload has an invalid size.");
        }

        Properties imported = new Properties();
        if (legacy) {
            if (!sha256(compressed).equalsIgnoreCase(parts[1])) {
                throw new IllegalArgumentException("The configuration hash does not match.");
            }
            byte[] raw;
            try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
                raw = gzip.readNBytes(MAX_UNCOMPRESSED_CONFIG_BYTES + 1);
            }
            if (raw.length > MAX_UNCOMPRESSED_CONFIG_BYTES) {
                throw new IllegalArgumentException("The decompressed configuration is too large.");
            }
            try (Reader reader = new StringReader(new String(raw, StandardCharsets.UTF_8))) {
                imported.load(reader);
            }
        } else {
            long expectedChecksum;
            try {
                expectedChecksum = Long.parseLong(parts[1], 36);
            } catch (NumberFormatException error) {
                throw new IllegalArgumentException("The configuration checksum is invalid.", error);
            }
            CRC32 checksum = new CRC32();
            checksum.update(compressed);
            if (expectedChecksum != checksum.getValue()) {
                throw new IllegalArgumentException("The configuration checksum does not match.");
            }

            byte[] raw;
            try (InflaterInputStream inflater = new InflaterInputStream(
                    new ByteArrayInputStream(compressed))) {
                raw = inflater.readNBytes(MAX_UNCOMPRESSED_CONFIG_BYTES + 1);
            }
            if (raw.length > MAX_UNCOMPRESSED_CONFIG_BYTES) {
                throw new IllegalArgumentException("The decompressed configuration is too large.");
            }

            Map<Integer, String> knownKeys = shareableKeyIds(hudElementIds);
            try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(raw))) {
                int formatVersion = input.readUnsignedByte();
                if (formatVersion != 1) {
                    throw new IllegalArgumentException("Unsupported compact profile version.");
                }
                int count = input.readUnsignedShort();
                if (count > knownKeys.size()) {
                    throw new IllegalArgumentException("The profile contains too many settings.");
                }
                for (int i = 0; i < count; i++) {
                    int keyId = input.readInt();
                    String key = knownKeys.get(keyId);
                    if (key == null) {
                        throw new IllegalArgumentException(
                                "The profile contains an unsupported setting identifier.");
                    }
                    if (imported.containsKey(key)) {
                        throw new IllegalArgumentException("The profile contains a duplicate setting.");
                    }
                    imported.setProperty(key, input.readUTF());
                }
                if (input.available() != 0) {
                    throw new IllegalArgumentException("The profile contains trailing data.");
                }
            } catch (EOFException error) {
                throw new IllegalArgumentException("The profile data is incomplete.", error);
            }
        }

        if (imported.isEmpty() && legacy) {
            throw new IllegalArgumentException("The configuration code contains no settings.");
        }
        for (String key : imported.stringPropertyNames()) {
            if ("gui.dungeonMap.position".equals(key)
                    || key.startsWith("dungeon.puzzles.")
                    || key.startsWith("dungeon.rooms.survey.")
                    || key.startsWith("dungeon.rooms.geometry.")
                    || key.startsWith("gui.hud.puzzle_")) continue;
            if (!isShareableKey(key, hudElementIds) || "gui.backgroundPath".equals(key)) {
                throw new IllegalArgumentException("Unsupported configuration setting: " + key);
            }
        }
        imported.remove("gui.dungeonMap.position");
        return imported;
    }

    private static boolean hasHudOffset(Properties values, Set<String> hudElementIds) {
        for (String id : hudElementIds) {
            String prefix = "gui.hud." + id + ".";
            if (!"0".equals(values.getProperty(prefix + "x", "0"))
                    || !"0".equals(values.getProperty(prefix + "y", "0"))) return true;
        }
        return false;
    }

    private static boolean isDefaultHudProfileValue(String key, String value) {
        if (value == null) return false;
        if ("gui.hud.gridEnabled".equals(key)) return "true".equalsIgnoreCase(value);
        if (!key.startsWith("gui.hud.")) return false;
        int separator = key.lastIndexOf('.');
        if (separator <= "gui.hud.".length()) return false;
        String property = key.substring(separator + 1);
        return (("x".equals(property) || "y".equals(property)
                || "rotation".equals(property)) && "0".equals(value))
                || ("visible".equals(property) && "true".equalsIgnoreCase(value));
    }

    private static boolean isDefaultShareableValue(String key, String value) {
        if (value == null || isDefaultHudProfileValue(key, value)) return true;
        String defaultValue = switch (key) {
            case "bazaar.scanner", "bazaar.tooltips", "dungeon.chests.enabled",
                    "dungeon.chests.attackToOpen", "player.autoSprint", "dungeon.mobs.enabled",
                    "dungeon.allies.highlight", "experimentation.solver.enabled",
                    "experimentation.chronomatron.enabled", "experimentation.ultrasequencer.enabled",
                    "experimentation.superpairs.enabled", "dungeon.navigation.witherDoor.guide",
                    "dungeon.navigation.witherDoor.highlight", "dungeon.navigation.bloodDoor.guide",
                    "dungeon.navigation.bloodDoor.highlight", "dungeon.bloodRoom.mobHighlight",
                    "dungeon.bloodRoom.notification", "dungeon.map.hud",
                    "minimap.enabled", "minimap.showTerrain", "minimap.showPlayers",
                    "minimap.showSelf" -> "true";
            case "minimap.size" -> "136";
            case "minimap.zoom" -> "1.0";
            case "minimap.transparency" -> "0";
            case "minimap.shape" -> "SQUARE";
            case "minimap.orientation" -> "NORTH_UP";
            case "minimap.updateIntervalTicks" -> "1";
            case "minimap.markerStyle" -> "ARROW";
            case "minimap.markerSize" -> "8";
            case "minimap.markerColor" -> "ff55ddfb";
            case "minimap.selfMarkerColor" -> "ffff55ff";
            case "minimap.markerOpacity" -> "100";
            case "minimap.outlineColor" -> "ff101216";
            case "minimap.outlineWidth" -> "1";
            case "dungeon.score.hud.transparency" -> "15";
            case "bazaar.swapOrder", "experimentation.autoSolve.enabled" -> "false";
            case "chocolateFactory.upgradeDelayTicks", "experimentation.autoSolve.delayTicks" -> "4";
            case "dungeon.navigation.path.refreshInterval" -> "5";
            case "bazaar.sellColor", "dungeon.chests.worstColor" -> "ffff5555";
            case "bazaar.buyColor", "dungeon.chests.bestColor", "dungeon.mobs.color" -> "ff55ff55";
            case "dungeon.allies.color" -> "ff38bdf8";
            case "dungeon.navigation.path.lineColor" -> "ffffc64a";
            case "dungeon.navigation.path.jumpColor" -> "ff55ddfb";
            case "dungeon.navigation.path.blockColor" -> "ff65e6a3";
            case "dungeon.threeWeirdos.chestColor" -> "ff55ff55";
            case "dungeon.navigation.path.lineWidth" -> "0.075";
            case "gui.fontScale" -> "1.0";
            default -> null;
        };
        return defaultValue != null && defaultValue.equals(value);
    }

    private static List<String> shareableKeys(Set<String> hudElementIds) {
        TreeSet<String> keys = new TreeSet<>(SHAREABLE_KEYS);
        for (String id : hudElementIds) {
            String prefix = "gui.hud." + id + ".";
            keys.add(prefix + "x");
            keys.add(prefix + "y");
            keys.add(prefix + "rotation");
            keys.add(prefix + "visible");
        }
        return new ArrayList<>(keys);
    }

    private static Map<Integer, String> shareableKeyIds(Set<String> hudElementIds) {
        Map<Integer, String> keys = new HashMap<>();
        for (String key : shareableKeys(hudElementIds)) {
            String previous = keys.put(stableKeyId(key), key);
            if (previous != null && !previous.equals(key)) {
                throw new IllegalStateException("Share-code key identifier collision.");
            }
        }
        return keys;
    }

    /** FNV-1a 32-bit fingerprint; stable across releases when the key is unchanged. */
    private static int stableKeyId(String key) {
        int hash = 0x811C9DC5;
        for (byte value : key.getBytes(StandardCharsets.UTF_8)) {
            hash ^= Byte.toUnsignedInt(value);
            hash *= 0x01000193;
        }
        return hash;
    }

    private static boolean isShareableKey(String key, Set<String> hudElementIds) {
        if (SHAREABLE_KEYS.contains(key)) return true;
        if ("gui.hud.referenceWidth".equals(key) || "gui.hud.referenceHeight".equals(key)) return true;
        if (!key.startsWith("gui.hud.")) return false;
        String suffix = key.substring("gui.hud.".length());
        int separator = suffix.lastIndexOf('.');
        if (separator <= 0) return false;
        String elementId = suffix.substring(0, separator);
        String property = suffix.substring(separator + 1);
        return hudElementIds.contains(elementId)
                && ("x".equals(property) || "y".equals(property)
                || "rotation".equals(property) || "visible".equals(property));
    }

    private static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable.", impossible);
        }
    }
}

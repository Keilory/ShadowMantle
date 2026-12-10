package com.keilory.shadowmantle.gui.animation;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.Locale;

/** Persists GUI-only accessibility and performance preferences separately from mod settings. */
public final class SettingsUiPreferences {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("shadowmantle").resolve("ui-preferences.properties");
    private static final Properties VALUES = new Properties();

    private static boolean loaded;
    private static Quality quality = Quality.BALANCED;
    private static boolean reduceMotion;

    private SettingsUiPreferences() {}

    public enum Quality {
        MAXIMUM("Maximum"),
        BALANCED("Balanced"),
        MINIMAL("Minimal"),
        OFF("Off"),
        AUTO("Auto");

        private final String label;

        Quality(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public static void load() {
        if (loaded) return;
        loaded = true;
        if (Files.isRegularFile(FILE)) {
            try (Reader reader = Files.newBufferedReader(FILE)) {
                VALUES.load(reader);
            } catch (IOException error) {
                System.err.println("[ShadowMantle] Failed to load GUI preferences: " + error.getMessage());
            }
        }

        try {
            quality = Quality.valueOf(VALUES.getProperty("animationQuality", "BALANCED").trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            quality = Quality.BALANCED;
        }
        reduceMotion = Boolean.parseBoolean(VALUES.getProperty("reduceMotion", "false"));
    }

    public static Quality quality() {
        load();
        return quality;
    }

    public static boolean reduceMotion() {
        load();
        return reduceMotion;
    }

    public static void cycleQuality(int direction) {
        load();
        Quality[] values = Quality.values();
        int next = Math.floorMod(quality.ordinal() + Integer.signum(direction), values.length);
        quality = values[next];
        save();
    }

    public static void setReduceMotion(boolean enabled) {
        load();
        if (reduceMotion == enabled) return;
        reduceMotion = enabled;
        save();
    }

    private static void save() {
        VALUES.setProperty("animationQuality", quality.name());
        VALUES.setProperty("reduceMotion", Boolean.toString(reduceMotion));
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(FILE)) {
                VALUES.store(writer, "ShadowMantle GUI preferences");
            }
        } catch (IOException error) {
            System.err.println("[ShadowMantle] Failed to save GUI preferences: " + error.getMessage());
        }
    }
}

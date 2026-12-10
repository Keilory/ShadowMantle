package com.keilory.shadowmantle.account;

import com.keilory.shadowmantle.mixin.MinecraftClientSessionAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.session.Session;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

public final class NicknameManager {
    private static final Pattern VALID_NICKNAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final String FILE_NAME = "nickname.txt";

    private NicknameManager() {}

    public static String currentNickname(MinecraftClient client) {
        return client.getSession().getUsername();
    }

    public static void loadAndApply(MinecraftClient client) {
        Path file = configFile(client);
        if (!Files.isRegularFile(file)) return;
        try {
            String nickname = Files.readString(file, StandardCharsets.UTF_8).trim();
            if (isValid(nickname)) apply(client, nickname);
        } catch (IOException error) {
            System.err.println("[ShadowMantle] Could not read saved nickname: " + error.getMessage());
        }
    }

    public static boolean isValid(String nickname) {
        return nickname != null && VALID_NICKNAME.matcher(nickname).matches();
    }

    public static void saveAndApply(MinecraftClient client, String nickname) throws IOException {
        if (!isValid(nickname)) throw new IllegalArgumentException("Nickname must be 1-16 characters: A-Z, 0-9 or _");
        Path file = configFile(client);
        Files.createDirectories(file.getParent());
        Files.writeString(file, nickname, StandardCharsets.UTF_8);
        apply(client, nickname);
    }

    private static Path configFile(MinecraftClient client) {
        return client.runDirectory.toPath().resolve("config").resolve("shadowmantle").resolve(FILE_NAME);
    }

    private static void apply(MinecraftClient client, String nickname) {
        UUID offlineUuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + nickname).getBytes(StandardCharsets.UTF_8));
        Session session = new Session(nickname, offlineUuid, "", Optional.empty(), Optional.empty());
        ((MinecraftClientSessionAccessor) client).shadowmantle$setSession(session);
    }
}

package com.keilory.shadowmantle.command;

import com.keilory.shadowmantle.mixin.PlayerListHudAccessor;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Client-side utility commands for collecting diagnostic information. */
public final class ShadowMantleCommands {
    private ShadowMantleCommands() {
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("sm")
                        .then(ClientCommandManager.literal("tabcopy")
                                .executes(context -> {
                                    MinecraftClient client = context.getSource().getClient();
                                    if (client == null || client.inGameHud == null) {
                                        context.getSource().sendFeedback(
                                                Text.literal("ShadowMantle: player tab is not available."));
                                        return 0;
                                    }

                                    PlayerListHud hud = client.inGameHud.getPlayerListHud();
                                    if (!(hud instanceof PlayerListHudAccessor accessor)) {
                                        context.getSource().sendFeedback(
                                                Text.literal("ShadowMantle: could not access the player tab."));
                                        return 0;
                                    }

                                    List<String> lines = new ArrayList<>();
                                    append(lines, accessor.fakePixel$getHeader());

                                    List<PlayerListEntry> entries = accessor.fakePixel$collectPlayerEntries();
                                    for (PlayerListEntry entry : entries) {
                                        append(lines, hud.getPlayerName(entry));
                                    }

                                    append(lines, accessor.fakePixel$getFooter());
                                    String tabText = String.join("\n", lines).strip();
                                    if (tabText.isEmpty()) {
                                        context.getSource().sendFeedback(
                                                Text.literal("ShadowMantle: the player tab is empty; nothing copied."));
                                        return 0;
                                    }

                                    try {
                                        client.keyboard.setClipboard(tabText);
                                    } catch (RuntimeException error) {
                                        context.getSource().sendFeedback(
                                                Text.literal("ShadowMantle: failed to copy the player tab: "
                                                        + error.getMessage()));
                                        return 0;
                                    }

                                    context.getSource().sendFeedback(Text.literal(
                                            "ShadowMantle: copied the full player tab ("
                                                    + entries.size() + " players) to clipboard."));
                                    return 1;
                                }))));
    }

    private static void append(List<String> lines, Text text) {
        if (text == null) return;
        String value = text.getString().replace('\u00a0', ' ').strip();
        if (!value.isEmpty()) lines.add(value);
    }
}

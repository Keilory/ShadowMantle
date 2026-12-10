package com.keilory.shadowmantle.core.feature;

import com.keilory.shadowmantle.core.EventBus;
import com.keilory.shadowmantle.core.Feature;
import com.keilory.shadowmantle.core.FeatureIds;
import com.keilory.shadowmantle.core.ShadowMantleCore;
import com.keilory.shadowmantle.config.ShadowMantleSettings;
import com.keilory.shadowmantle.core.event.ClientTickEvent;
import com.keilory.shadowmantle.core.event.GameMessageEvent;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.block.ChestBlock;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.sound.SoundEvents;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Captures Three Weirdos dialogue and highlights the reward chest beside the correct NPC. */
public final class ThreeWeirdosFeature implements Feature {
    private static final Pattern CHAT_LINE =
            Pattern.compile("^(.{1,40}?):\\s*(.+)$");
    private static final int DIALOGUE_TIMEOUT_TICKS = 20 * 20;
    private static final double ROOM_LEAVE_DISTANCE = 32.0;

    private static ThreeWeirdosFeature instance;

    private final Map<String, String> dialogue = new LinkedHashMap<>();
    private final List<EventBus.Subscription> subscriptions = new ArrayList<>();

    private String answerName;
    private BlockPos answerChest;
    private Vec3d roomOrigin;
    private long tick;
    private long lastMessageTick;

    @Override
    public String id() {
        return FeatureIds.THREE_WEIRDOS_SOLVER;
    }

    @Override
    public void initialize(ShadowMantleCore core) {
        instance = this;
        subscriptions.add(core.events().subscribe(
                GameMessageEvent.class, event -> onGameMessage(event.message())));
        subscriptions.add(core.events().subscribe(
                ClientTickEvent.class, event -> onClientTick(event.client())));

        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            ThreeWeirdosFeature active = instance;
            if (active != null) active.renderChestHighlight(context);
        });
    }

    private void onGameMessage(Text message) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (message == null || client.player == null || client.world == null
                || !DungeonRoomDetectionFeature.isInDungeon()) {
            return;
        }

        String line = stripFormatting(message.getString()).trim();
        Matcher matcher = CHAT_LINE.matcher(line);
        if (!matcher.matches()) return;

        String speaker = matcher.group(1).replaceFirst("(?i)^\\[NPC\\]\\s*", "").trim();
        String statement = matcher.group(2).trim();
        if (speaker.isBlank() || !ThreeWeirdosSolver.looksLikePuzzleStatement(statement)) {
            return;
        }

        if (!dialogue.isEmpty() && answerName == null
                && tick - lastMessageTick > DIALOGUE_TIMEOUT_TICKS) {
            clearDialogue();
        }
        if (answerName != null) return;

        String existingKey = findSpeakerKey(speaker);
        if (existingKey == null && dialogue.size() >= 3) {
            clearDialogue();
        }

        String key = existingKey == null ? speaker : existingKey;
        dialogue.put(key, statement);
        lastMessageTick = tick;
        if (roomOrigin == null) roomOrigin = new Vec3d(client.player.getX(), client.player.getY(), client.player.getZ());

        if (dialogue.size() == 3) {
            Optional<String> answer = ThreeWeirdosSolver.solve(dialogue);
            answer.ifPresent(this::setAnswer);
        }
    }

    private void setAnswer(String npcName) {
        answerName = npcName;
        answerChest = null;
        resolveAnswerChest();
    }

    private void onClientTick(MinecraftClient client) {
        tick++;
        if (client == null || client.player == null || client.world == null
                || !DungeonRoomDetectionFeature.isInDungeon()) {
            clearDialogue();
            return;
        }

        if (roomOrigin != null
                && new Vec3d(client.player.getX(), client.player.getY(), client.player.getZ()).squaredDistanceTo(roomOrigin)
                > ROOM_LEAVE_DISTANCE * ROOM_LEAVE_DISTANCE) {
            clearDialogue();
            return;
        }

        if (answerName == null && !dialogue.isEmpty()
                && tick - lastMessageTick > DIALOGUE_TIMEOUT_TICKS) {
            clearDialogue();
        }
        if (answerName != null && answerChest == null && tick % 5 == 0) {
            resolveAnswerChest();
        }
    }

    private void resolveAnswerChest() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (answerName == null || client.player == null || client.world == null) return;

        String expectedName = normalizeName(answerName);
        Box searchBox = client.player.getBoundingBox().expand(24.0, 12.0, 24.0);
        List<Entity> npcs = client.world.getEntitiesByClass(
                Entity.class,
                searchBox,
                entity -> !entity.isRemoved()
                        && (normalizeName(entity.getDisplayName().getString()).equals(expectedName)
                        || normalizeName(entity.getName().getString()).equals(expectedName))
        );
        if (npcs.isEmpty()) return;

        BlockPos nearestChest = null;
        double nearestDistance = Double.MAX_VALUE;

        // Some NPCs can have multiple matching display entities. Evaluate each
        // match and keep the closest nearby chest instead of relying on entity order.
        for (Entity npc : npcs) {
            BlockPos origin = npc.getBlockPos();
            for (int y = -3; y <= 3; y++) {
                for (int x = -5; x <= 5; x++) {
                    for (int z = -5; z <= 5; z++) {
                        BlockPos candidate = origin.add(x, y, z);
                        if (!(client.world.getBlockState(candidate).getBlock() instanceof ChestBlock)) {
                            continue;
                        }

                        double dx = npc.getX() - (candidate.getX() + 0.5);
                        double dy = npc.getY() - (candidate.getY() + 0.5);
                        double dz = npc.getZ() - (candidate.getZ() + 0.5);
                        double horizontalDistance = dx * dx + dz * dz;
                        if (horizontalDistance > 25.0 || Math.abs(dy) > 3.5) continue;

                        double distance = horizontalDistance + dy * dy * 1.5;
                        if (distance < nearestDistance) {
                            nearestDistance = distance;
                            nearestChest = candidate.toImmutable();
                        }
                    }
                }
            }
        }

        answerChest = nearestChest;
        if (answerChest != null) {
            client.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 0.9F, 1.25F);
        }
    }

    private void renderChestHighlight(WorldRenderContext context) {
        if (answerChest == null || answerName == null
                || !DungeonRoomDetectionFeature.isInDungeon()) {
            return;
        }

        Box chestBounds = new Box(answerChest).expand(0.035);
        int color = ShadowMantleSettings.threeWeirdosChestColor;
        DungeonWorldOverlay.render(context, lines ->
                DungeonWorldOverlay.drawBox(lines, chestBounds, color));
    }

    private String findSpeakerKey(String speaker) {
        String normalized = normalizeName(speaker);
        for (String existing : dialogue.keySet()) {
            if (normalizeName(existing).equals(normalized)) return existing;
        }
        return null;
    }

    private void clearDialogue() {
        dialogue.clear();
        answerName = null;
        answerChest = null;
        roomOrigin = null;
        lastMessageTick = 0;
    }

    private static String stripFormatting(String value) {
        return value == null ? "" : value.replaceAll("(?i)§[0-9A-FK-OR]", "");
    }

    private static String normalizeName(String value) {
        return stripFormatting(value)
                .replaceFirst("(?i)^\\[NPC\\]\\s*", "")
                .trim()
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }

    @Override
    public void shutdown() {
        for (EventBus.Subscription subscription : subscriptions) {
            subscription.unsubscribe();
        }
        subscriptions.clear();
        clearDialogue();
        if (instance == this) instance = null;
    }
}

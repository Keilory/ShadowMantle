package com.keilory.shadowmantle.core.feature;

import com.keilory.shadowmantle.config.ShadowMantleSettings;
import com.keilory.shadowmantle.core.EventBus;
import com.keilory.shadowmantle.core.Feature;
import com.keilory.shadowmantle.core.FeatureIds;
import com.keilory.shadowmantle.core.ShadowMantleCore;
import com.keilory.shadowmantle.core.event.ClientTickEvent;
import com.keilory.shadowmantle.core.event.ScreenRenderEvent;
import com.keilory.shadowmantle.mixin.HandledScreenAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.DyeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Coordinates inventory sampling, memory-game state transitions, HUD annotations
 * and optional sequence playback for the three Experimentation Table games.
 */
public final class ExperimentationTableSolver implements Feature {
    private static final int CONTROL_SLOT = 49;
    private static final int CHRONOMATRON_FIRST_SLOT = 10;
    private static final int CHRONOMATRON_LAST_SLOT = 43;
    private static final int BOARD_FIRST_SLOT = 9;
    private static final int BOARD_LAST_SLOT = 44;

    private static ExperimentationTableSolver instance;

    private final List<EventBus.Subscription> subscriptions = new ArrayList<>();
    private final ExperimentationSequencePlayer player = new ExperimentationSequencePlayer();

    private HandledScreen<?> activeScreen;
    private ScreenHandler activeHandler;
    private ExperimentationTableRules.Game game = ExperimentationTableRules.Game.NONE;
    private ExperimentationTableRules.Phase phase = ExperimentationTableRules.Phase.UNKNOWN;

    private final List<String> confirmedChronomatron = new ArrayList<>();
    private final List<String> observedChronomatron = new ArrayList<>();
    private boolean colorPulseInProgress;

    private Map<Integer, Integer> ultrasequencerBoard = Map.of();
    private final Map<Integer, String> discoveredPairs = new LinkedHashMap<>();
    private Map<Integer, String> annotations = Map.of();
    private long tickNumber;

    @Override
    public String id() {
        return FeatureIds.EXPERIMENTATION_SOLVERS;
    }

    @Override
    public void initialize(ShadowMantleCore core) {
        instance = this;
        subscriptions.add(core.events().subscribe(
                ClientTickEvent.class, event -> onClientTick(event.client())));
        subscriptions.add(core.events().subscribe(
                ScreenRenderEvent.class, event -> {
                    if (event.screen() instanceof HandledScreen<?> handled) {
                        renderAnnotations(handled, event.context());
                    }
                }));
    }

    private void onClientTick(MinecraftClient client) {
        tickNumber++;
        if (!ShadowMantleSettings.experimentationSolverEnabled
                || client == null
                || !(client.currentScreen instanceof HandledScreen<?> screen)) {
            clearSession();
            return;
        }

        ExperimentationTableRules.Game screenGame =
                ExperimentationTableRules.gameFromTitle(screen.getTitle().getString());
        if (!isEnabled(screenGame)) {
            clearSession();
            return;
        }

        ScreenHandler handler = screen.getScreenHandler();
        if (screen != activeScreen || handler != activeHandler || screenGame != game) {
            startSession(screen, handler, screenGame);
        }

        if (game == ExperimentationTableRules.Game.SUPERPAIRS) {
            observeSuperpairs(handler);
            return;
        }
        if (handler.slots.size() <= CONTROL_SLOT) return;

        String controlItem = itemPath(handler.slots.get(CONTROL_SLOT).getStack());
        ExperimentationTableRules.Phase observedPhase =
                ExperimentationTableRules.phaseFromControl(game, controlItem);
        if (observedPhase == ExperimentationTableRules.Phase.UNKNOWN) return;

        if (observedPhase != phase) {
            if (observedPhase == ExperimentationTableRules.Phase.REVEAL) {
                openRevealWindow();
            } else {
                closeRevealWindow(handler);
            }
            phase = observedPhase;
        }

        if (phase == ExperimentationTableRules.Phase.REVEAL) {
            sampleReveal(handler);
            return;
        }

        if (phase == ExperimentationTableRules.Phase.ANSWER) {
            retryUltrasequencerRead(handler);
            runPreparedSolution(client, handler);
        }
    }

    private void startSession(HandledScreen<?> screen, ScreenHandler handler,
                              ExperimentationTableRules.Game nextGame) {
        clearGameData();
        activeScreen = screen;
        activeHandler = handler;
        game = nextGame;
    }

    private void openRevealWindow() {
        observedChronomatron.clear();
        colorPulseInProgress = false;
        ultrasequencerBoard = Map.of();
        annotations = Map.of();
        player.reset(tickNumber);
    }

    private void sampleReveal(ScreenHandler handler) {
        List<ExperimentationTableRules.SlotView> board = snapshotBoard(handler);
        if (game == ExperimentationTableRules.Game.CHRONOMATRON) {
            sampleChronomatron(board);
        } else if (game == ExperimentationTableRules.Game.ULTRASEQUENCER) {
            readUltrasequencer(board);
        }
    }

    private void sampleChronomatron(List<ExperimentationTableRules.SlotView> board) {
        Set<String> litColors = ExperimentationTableRules.activeChronomatronColors(board);
        if (litColors.isEmpty()) {
            colorPulseInProgress = false;
            return;
        }
        if (litColors.size() != 1 || colorPulseInProgress) return;

        if (observedChronomatron.size() < 64) {
            observedChronomatron.add(litColors.iterator().next());
        }
        colorPulseInProgress = true;
    }

    private void closeRevealWindow(ScreenHandler handler) {
        if (game == ExperimentationTableRules.Game.CHRONOMATRON) {
            if (!observedChronomatron.isEmpty()) {
                confirmedChronomatron.clear();
                confirmedChronomatron.addAll(observedChronomatron);
            }
            annotations = ExperimentationTableRules.chronomatronLabels(
                    confirmedChronomatron,
                    ExperimentationTableRules.chronomatronSlotColors(snapshotBoard(handler)));
        } else if (game == ExperimentationTableRules.Game.ULTRASEQUENCER) {
            readUltrasequencer(snapshotBoard(handler));
            annotations = ExperimentationTableRules.ultrasequencerLabels(ultrasequencerBoard);
        }

        player.reset(tickNumber);
    }

    private void retryUltrasequencerRead(ScreenHandler handler) {
        if (game != ExperimentationTableRules.Game.ULTRASEQUENCER
                || ExperimentationTableRules.isCompleteUltrasequence(ultrasequencerBoard)) {
            return;
        }

        readUltrasequencer(snapshotBoard(handler));
        if (ExperimentationTableRules.isCompleteUltrasequence(ultrasequencerBoard)) {
            annotations = ExperimentationTableRules.ultrasequencerLabels(ultrasequencerBoard);
        }
    }

    private void readUltrasequencer(List<ExperimentationTableRules.SlotView> board) {
        Map<Integer, Integer> decoded = ExperimentationTableRules.readUltrasequencer(board);
        if (!decoded.isEmpty()) ultrasequencerBoard = decoded;
    }

    private void runPreparedSolution(MinecraftClient client, ScreenHandler handler) {
        if (!ShadowMantleSettings.experimentationAutoSolveEnabled) {
            player.pause();
            return;
        }

        if (!player.isPrepared()) {
            if (game == ExperimentationTableRules.Game.ULTRASEQUENCER
                    && !ExperimentationTableRules.isCompleteUltrasequence(ultrasequencerBoard)) {
                return;
            }

            List<Integer> plan = switch (game) {
                case CHRONOMATRON -> ExperimentationTableRules.chronomatronClickOrder(
                        confirmedChronomatron,
                        ExperimentationTableRules.chronomatronSlotColors(snapshotBoard(handler)));
                case ULTRASEQUENCER ->
                        ExperimentationTableRules.ultrasequencerClickOrder(ultrasequencerBoard);
                default -> List.of();
            };
            player.prepare(plan, tickNumber);
        }

        player.tick(client, handler, tickNumber,
                ShadowMantleSettings.experimentationAutoSolveDelayTicks);
    }

    private void observeSuperpairs(ScreenHandler handler) {
        boolean boardChanged = false;
        for (ExperimentationTableRules.SlotView slot : snapshotBoard(handler)) {
            if (slot.id() < BOARD_FIRST_SLOT || slot.id() > BOARD_LAST_SLOT) continue;
            String card = ExperimentationTableRules.superpairsFingerprint(
                    slot.itemPath(), slot.displayName());
            if (card == null) continue;

            String previous = discoveredPairs.put(slot.id(), card);
            boardChanged |= !card.equals(previous);
        }
        if (boardChanged) {
            annotations = ExperimentationTableRules.superpairsLabels(discoveredPairs);
        }
    }

    private static List<ExperimentationTableRules.SlotView> snapshotBoard(ScreenHandler handler) {
        List<ExperimentationTableRules.SlotView> snapshot = new ArrayList<>();
        for (Slot slot : handler.slots) {
            ItemStack stack = slot.getStack();
            snapshot.add(new ExperimentationTableRules.SlotView(
                    slot.id,
                    stack.isEmpty() ? "" : itemPath(stack),
                    stack.isEmpty() ? "" : stack.getName().getString(),
                    stack.isEmpty() ? 0 : stack.getCount(),
                    !stack.isEmpty() && stack.hasGlint()
            ));
        }
        return snapshot;
    }

    private static String itemPath(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        return Registries.ITEM.getId(stack.getItem()).getPath();
    }

    private static boolean isEnabled(ExperimentationTableRules.Game candidate) {
        if (!ShadowMantleSettings.experimentationSolverEnabled) return false;
        return switch (candidate) {
            case CHRONOMATRON -> ShadowMantleSettings.experimentationChronomatronEnabled;
            case ULTRASEQUENCER -> ShadowMantleSettings.experimentationUltrasequencerEnabled;
            case SUPERPAIRS -> ShadowMantleSettings.experimentationSuperpairsEnabled;
            case NONE -> false;
        };
    }

    public static void renderAnnotations(HandledScreen<?> screen, DrawContext context) {
        ExperimentationTableSolver solver = instance;
        if (solver == null || !isEnabled(solver.game)
                || solver.activeScreen != screen
                || (solver.game != ExperimentationTableRules.Game.SUPERPAIRS
                && solver.phase != ExperimentationTableRules.Phase.ANSWER)
                || solver.annotations.isEmpty()) {
            return;
        }

        for (Slot slot : screen.getScreenHandler().slots) {
            String label = solver.annotations.get(slot.id);
            if (label == null || label.isEmpty() || !slot.hasStack()) continue;
            drawSlotLabel(screen, context, slot, label);
        }
    }

    private static void drawSlotLabel(HandledScreen<?> screen, DrawContext context,
                                      Slot slot, String label) {
        MinecraftClient client = MinecraftClient.getInstance();
        int left = ((HandledScreenAccessor) screen).fakePixel$getX() + slot.x;
        int top = ((HandledScreenAccessor) screen).fakePixel$getY() + slot.y;
        int width = client.textRenderer.getWidth(label);
        int x = left + Math.max(1, (16 - width) / 2);
        int y = top + 4;

        context.drawTextWithShadow(client.textRenderer, Text.literal(label),
                x, y, contrastingColor(slot.getStack()));
    }

    private static int contrastingColor(ItemStack stack) {
        int background = -1;
        if (stack.getItem() instanceof DyeItem dye) {
            background = dye.getColor().getEntityColor();
        } else {
            String path = itemPath(stack);
            for (DyeColor dye : DyeColor.values()) {
                String name = dye.name().toLowerCase(Locale.ROOT);
                if (path.startsWith(name + "_")
                        || path.equals(name + "_wool")
                        || path.equals(name + "_stained_glass")
                        || path.equals(name + "_stained_glass_pane")
                        || path.equals(name + "_terracotta")
                        || path.equals(name + "_concrete")) {
                    background = dye.getEntityColor();
                    break;
                }
            }
        }
        if (background == -1) return 0xFFFFFFFF;
        return 0xFF000000 | ExperimentationTableRules.inverseRgb(background);
    }

    private void clearGameData() {
        phase = ExperimentationTableRules.Phase.UNKNOWN;
        confirmedChronomatron.clear();
        observedChronomatron.clear();
        colorPulseInProgress = false;
        ultrasequencerBoard = Map.of();
        discoveredPairs.clear();
        annotations = Map.of();
        player.reset(tickNumber);
    }

    private void clearSession() {
        clearGameData();
        activeScreen = null;
        activeHandler = null;
        game = ExperimentationTableRules.Game.NONE;
    }

    @Override
    public void shutdown() {
        for (EventBus.Subscription subscription : subscriptions) {
            subscription.unsubscribe();
        }
        subscriptions.clear();
        clearSession();
        if (instance == this) instance = null;
    }
}

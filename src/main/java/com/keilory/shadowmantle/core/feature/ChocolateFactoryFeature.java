package com.keilory.shadowmantle.core.feature;

import com.keilory.shadowmantle.chocolatefactory.ChocolateFactoryRabbitParser;
import com.keilory.shadowmantle.chocolatefactory.ChocolateFactoryRabbitParser.Rabbit;
import com.keilory.shadowmantle.config.ShadowMantleSettings;
import com.keilory.shadowmantle.core.EventBus;
import com.keilory.shadowmantle.core.Feature;
import com.keilory.shadowmantle.core.FeatureIds;
import com.keilory.shadowmantle.core.ShadowMantleCore;
import com.keilory.shadowmantle.core.event.ClientTickEvent;
import com.keilory.shadowmantle.core.event.GameMessageEvent;
import com.keilory.shadowmantle.core.event.ScreenClosedEvent;
import com.keilory.shadowmantle.core.event.ScreenOpenedEvent;
import com.keilory.shadowmantle.core.event.SlotChangedEvent;
import com.keilory.shadowmantle.mixin.HandledScreenAccessor;
import com.keilory.shadowmantle.mixin.ScreenAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class ChocolateFactoryFeature implements Feature {
    private static final int RETRY_TIMEOUT_TICKS = 24;
    private static final int REFRESH_INTERVAL_TICKS = 10;
    private static ChocolateFactoryFeature instance;

    private final List<EventBus.Subscription> subscriptions = new ArrayList<>();
    private final Set<Integer> blockedSlots = new java.util.HashSet<>();

    private HandledScreen<?> visibleScreen;
    private ButtonWidget autoButton;
    private List<Rabbit> rabbits = List.of();
    private int bestSlotId = -1;

    private boolean autoRunning;
    private HandledScreen<?> autoScreen;
    private int pendingSlotId = -1;
    private int pendingLevel = -1;
    private long pendingSinceTick;
    private long nextActionTick;
    private boolean rejectionMessageSeen;
    private int successfulUpgrades;
    private long tick;
    private long lastRefreshTick;

    // Scroll-wheel promotions are queued and acknowledged one level at a time.
    private HandledScreen<?> wheelScreen;
    private int wheelSlotId = -1;
    private int queuedWheelPromotions;
    private boolean wheelClickPending;
    private int wheelPendingLevel = -1;
    private long wheelPendingSinceTick;
    private long nextWheelActionTick;
    private boolean wheelRejectionMessageSeen;

    @Override
    public String id() {
        return FeatureIds.CHOCOLATE_FACTORY;
    }

    @Override
    public void initialize(ShadowMantleCore core) {
        instance = this;
        subscriptions.add(core.events().subscribe(ScreenOpenedEvent.class, event -> onScreenOpened(event.screen())));
        subscriptions.add(core.events().subscribe(ScreenClosedEvent.class, event -> onScreenClosed(event.screen())));
        subscriptions.add(core.events().subscribe(SlotChangedEvent.class, event -> onSlotChanged(event.handler())));
        subscriptions.add(core.events().subscribe(ClientTickEvent.class, event -> onClientTick(event.client())));
        subscriptions.add(core.events().subscribe(GameMessageEvent.class, this::onGameMessage));
    }

    private void onScreenOpened(HandledScreen<?> screen) {
        if (!ChocolateFactoryRabbitParser.isChocolateFactoryScreen(screen)) return;
        visibleScreen = screen;
        addAutoButton(screen);
        refresh(screen);
    }

    private void onScreenClosed(HandledScreen<?> screen) {
        if (screen == autoScreen) stopAutomation("меню закрыто", false);
        if (screen == wheelScreen) clearWheelPromotions();
        if (screen == visibleScreen) clearVisibleState();
    }

    private void addAutoButton(HandledScreen<?> screen) {
        if (visibleScreen == screen && autoButton != null) return;

        int guiX = ((HandledScreenAccessor) screen).fakePixel$getX();
        int guiY = ((HandledScreenAccessor) screen).fakePixel$getY();
        int buttonWidth = 32;
        int buttonX = Math.min(guiX + 180, Math.max(4, screen.width - buttonWidth - 4));
        int buttonY = guiY + 18;

        autoButton = ButtonWidget.builder(Text.literal("🐇"), button -> toggleAutomation(screen))
                .dimensions(buttonX, buttonY, buttonWidth, 20)
                .build();
        ((ScreenAccessor) screen).fakePixel$addDrawableChild(autoButton);
    }

    private void toggleAutomation(HandledScreen<?> screen) {
        if (autoRunning && autoScreen == screen) {
            stopAutomation("остановлена пользователем", true);
            return;
        }

        refresh(screen);
        Rabbit best = bestAvailableRabbit();
        if (best == null) {
            notifyPlayer("Не найдены кролики с числовым Level и Cost в описании.");
            return;
        }

        autoRunning = true;
        autoScreen = screen;
        pendingSlotId = -1;
        pendingLevel = -1;
        pendingSinceTick = 0;
        nextActionTick = tick;
        rejectionMessageSeen = false;
        successfulUpgrades = 0;
        blockedSlots.clear();
        updateButtonState();

        notifyPlayer("Автопрокачка запущена. Самое дешёвое улучшение: " + best.name()
                + " · Level " + best.level() + " · Cost " + formatCost(best.cost()) + ".");
    }

    private void onSlotChanged(net.minecraft.screen.ScreenHandler handler) {
        if (visibleScreen != null && visibleScreen.getScreenHandler() == handler) {
            refresh(visibleScreen);
        }
    }

    private void onClientTick(MinecraftClient client) {
        tick++;

        if (autoRunning) {
            if (client.currentScreen != autoScreen
                    || !(client.currentScreen instanceof HandledScreen<?> screen)
                    || !ChocolateFactoryRabbitParser.isChocolateFactoryScreen(screen)) {
                stopAutomation("меню Chocolate Factory закрыто", true);
                clearVisibleState();
                return;
            }
            advanceAutomation(client, screen);
            return;
        }

        if (wheelScreen != null) {
            if (client.currentScreen != wheelScreen
                    || !(client.currentScreen instanceof HandledScreen<?> screen)
                    || !ChocolateFactoryRabbitParser.isChocolateFactoryScreen(screen)) {
                clearWheelPromotions();
            } else {
                advanceWheelPromotions(client, screen);
                return;
            }
        }

        if (visibleScreen != null && client.currentScreen != visibleScreen) {
            clearVisibleState();
        }

        if (client.currentScreen instanceof HandledScreen<?> screen
                && ChocolateFactoryRabbitParser.isChocolateFactoryScreen(screen)) {
            if (visibleScreen != screen) {
                visibleScreen = screen;
                addAutoButton(screen);
                refresh(screen);
            } else if (tick - lastRefreshTick >= REFRESH_INTERVAL_TICKS) {
                refresh(screen);
            }
        }
    }

    private void advanceAutomation(MinecraftClient client, HandledScreen<?> screen) {
        refreshIfDue(screen);

        if (pendingSlotId >= 0) {
            Rabbit updated = rabbitAt(pendingSlotId);
            if (updated != null && updated.level() > pendingLevel) {
                successfulUpgrades++;
                pendingSlotId = -1;
                pendingLevel = -1;
                rejectionMessageSeen = false;
                blockedSlots.clear();
                nextActionTick = tick + upgradeDelayTicks();
                notifyPlayer(updated.name() + " достиг Level " + updated.level() + ".");
            } else if (rejectionMessageSeen || tick - pendingSinceTick >= RETRY_TIMEOUT_TICKS) {
                blockedSlots.add(pendingSlotId);
                pendingSlotId = -1;
                pendingLevel = -1;
                rejectionMessageSeen = false;
                nextActionTick = tick + upgradeDelayTicks();
            }
            return;
        }

        if (tick < nextActionTick) return;

        Rabbit best = bestAvailableRabbit();
        if (best == null) {
            String reason = successfulUpgrades == 0
                    ? "ни один кролик не повысил уровень; возможно, недостаточно шоколада или достигнут лимит"
                    : "дальнейшие нажатия больше не повышают уровни кроликов";
            stopAutomation(reason, true);
            return;
        }

        if (client.interactionManager == null || client.player == null) {
            stopAutomation("нет активного игрового соединения", true);
            return;
        }

        client.interactionManager.clickSlot(
                screen.getScreenHandler().syncId,
                best.slotId(),
                0,
                SlotActionType.PICKUP,
                client.player
        );
        pendingSlotId = best.slotId();
        pendingLevel = best.level();
        pendingSinceTick = tick;
        rejectionMessageSeen = false;
    }

    private void onGameMessage(GameMessageEvent event) {
        if ((!autoRunning || pendingSlotId < 0) && !wheelClickPending) return;
        String message = normalize(event.message().getString()).toLowerCase(Locale.ROOT);
        boolean rejection = message.contains("not enough")
                || message.contains("insufficient")
                || message.contains("can't afford")
                || message.contains("cannot afford")
                || message.contains("max level")
                || message.contains("maximum level")
                || message.contains("already max")
                || message.contains("cannot upgrade")
                || message.contains("can't upgrade");
        boolean relevant = message.contains("chocolate")
                || message.contains("rabbit")
                || message.contains("employee")
                || message.contains("level");
        if (rejection && relevant) {
            if (autoRunning && pendingSlotId >= 0) rejectionMessageSeen = true;
            if (wheelClickPending) wheelRejectionMessageSeen = true;
        }
    }

    private void refreshIfDue(HandledScreen<?> screen) {
        if (tick - lastRefreshTick >= REFRESH_INTERVAL_TICKS) refresh(screen);
    }

    private void refresh(HandledScreen<?> screen) {
        rabbits = ChocolateFactoryRabbitParser.parse(screen);
        Rabbit best = ChocolateFactoryRabbitParser.bestRabbit(rabbits, Set.of());
        bestSlotId = best == null ? -1 : best.slotId();
        lastRefreshTick = tick;
    }

    private int upgradeDelayTicks() {
        return Math.max(1, Math.min(40, ShadowMantleSettings.chocolateFactoryUpgradeDelayTicks));
    }

    private void advanceWheelPromotions(MinecraftClient client, HandledScreen<?> screen) {
        refreshIfDue(screen);

        if (wheelClickPending) {
            Rabbit updated = rabbitAt(wheelSlotId);
            if (updated != null && updated.level() > wheelPendingLevel) {
                wheelClickPending = false;
                wheelPendingLevel = -1;
                wheelRejectionMessageSeen = false;
                nextWheelActionTick = tick + upgradeDelayTicks();
                if (queuedWheelPromotions == 0) clearWheelPromotions();
            } else if (wheelRejectionMessageSeen || tick - wheelPendingSinceTick >= RETRY_TIMEOUT_TICKS) {
                int failedSlot = wheelSlotId;
                clearWheelPromotions();
                notifyPlayer("Прокрутка остановлена: кролик в слоте " + failedSlot
                        + " не повысил уровень.");
            }
            return;
        }

        if (queuedWheelPromotions <= 0) {
            clearWheelPromotions();
            return;
        }
        if (tick < nextWheelActionTick) return;

        Rabbit rabbit = rabbitAt(wheelSlotId);
        if (rabbit == null || !rabbit.hasUpgradeCost()) {
            clearWheelPromotions();
            return;
        }
        if (client.interactionManager == null || client.player == null) {
            clearWheelPromotions();
            return;
        }

        // One wheel step is one ordinary left-click promotion. Wait for the
        // server to publish the incremented level before sending the next one.
        client.interactionManager.clickSlot(
                screen.getScreenHandler().syncId,
                wheelSlotId,
                0,
                SlotActionType.PICKUP,
                client.player
        );
        queuedWheelPromotions--;
        wheelClickPending = true;
        wheelPendingLevel = rabbit.level();
        wheelPendingSinceTick = tick;
        wheelRejectionMessageSeen = false;
    }

    private void clearWheelPromotions() {
        wheelScreen = null;
        wheelSlotId = -1;
        queuedWheelPromotions = 0;
        wheelClickPending = false;
        wheelPendingLevel = -1;
        wheelPendingSinceTick = 0;
        nextWheelActionTick = 0;
        wheelRejectionMessageSeen = false;
    }

    private Rabbit bestAvailableRabbit() {
        return ChocolateFactoryRabbitParser.bestRabbit(rabbits, blockedSlots);
    }

    private Rabbit rabbitAt(int slotId) {
        for (Rabbit rabbit : rabbits) {
            if (rabbit.slotId() == slotId) return rabbit;
        }
        return null;
    }

    private void stopAutomation(String reason, boolean announce) {
        if (!autoRunning) return;
        autoRunning = false;
        autoScreen = null;
        pendingSlotId = -1;
        pendingLevel = -1;
        rejectionMessageSeen = false;
        blockedSlots.clear();
        updateButtonState();
        if (announce) notifyPlayer("Автопрокачка остановлена: " + reason + ".");
    }

    private void updateButtonState() {
        if (autoButton != null) autoButton.setMessage(Text.literal(autoRunning ? "🐇✓" : "🐇"));
    }

    private void notifyPlayer(String message) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            client.player.sendMessage(Text.literal("[ShadowMantle] " + message).formatted(Formatting.GRAY), false);
        }
    }

    private static String normalize(String value) {
        return value == null ? "" : value.replace('\u00A0', ' ')
                .replaceAll("§.", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static String formatCost(Double value) {
        return value == null ? "unknown" : String.format(Locale.ROOT, "%,.0f", value);
    }

    private static String formatCost(double value) {
        return String.format(Locale.ROOT, "%,.0f", value);
    }

    private void clearVisibleState() {
        clearWheelPromotions();
        visibleScreen = null;
        autoButton = null;
        rabbits = List.of();
        bestSlotId = -1;
        lastRefreshTick = tick;
    }

    /**
     * Handles mouse-wheel input over a parsed Chocolate Factory rabbit slot.
     * Each wheel notch queues one promotion click, acknowledged by the next level.
     */
    public static boolean handleMouseScroll(HandledScreen<?> screen,
                                            double mouseX, double mouseY,
                                            double verticalAmount) {
        ChocolateFactoryFeature feature = instance;
        if (feature == null || verticalAmount == 0.0
                || !ChocolateFactoryRabbitParser.isChocolateFactoryScreen(screen)) {
            return false;
        }

        if (feature.visibleScreen != screen) {
            feature.visibleScreen = screen;
            feature.addAutoButton(screen);
        }
        feature.refresh(screen);

        HandledScreenAccessor accessor = (HandledScreenAccessor) screen;
        double relativeX = mouseX - accessor.fakePixel$getX();
        double relativeY = mouseY - accessor.fakePixel$getY();
        Rabbit hoveredRabbit = null;

        for (Rabbit rabbit : feature.rabbits) {
            for (Slot slot : screen.getScreenHandler().slots) {
                if (slot.id == rabbit.slotId()
                        && relativeX >= slot.x && relativeX < slot.x + 16
                        && relativeY >= slot.y && relativeY < slot.y + 16) {
                    hoveredRabbit = rabbit;
                    break;
                }
            }
            if (hoveredRabbit != null) break;
        }

        if (hoveredRabbit == null || !hoveredRabbit.hasUpgradeCost()) return false;

        // The automatic optimizer already owns the slot while it is running.
        if (feature.autoRunning && feature.autoScreen == screen) return true;

        // Do not switch targets while an earlier click is awaiting server confirmation.
        if (feature.wheelClickPending
                && (feature.wheelScreen != screen || feature.wheelSlotId != hoveredRabbit.slotId())) {
            return true;
        }

        if (feature.wheelScreen != screen || feature.wheelSlotId != hoveredRabbit.slotId()) {
            feature.clearWheelPromotions();
            feature.wheelScreen = screen;
            feature.wheelSlotId = hoveredRabbit.slotId();
            feature.nextWheelActionTick = feature.tick;
        }

        int steps = Math.max(1, Math.min(8, (int) Math.ceil(Math.abs(verticalAmount))));
        feature.queuedWheelPromotions = Math.min(32, feature.queuedWheelPromotions + steps);
        return true;
    }

    public static void renderSlotHighlight(HandledScreen<?> screen, DrawContext context, Slot slot) {
        ChocolateFactoryFeature feature = instance;
        if (feature == null || feature.visibleScreen != screen || feature.bestSlotId != slot.id
                || slot.inventory instanceof PlayerInventory || !slot.hasStack()) {
            return;
        }

        int x = ((HandledScreenAccessor) screen).fakePixel$getX() + slot.x;
        int y = ((HandledScreenAccessor) screen).fakePixel$getY() + slot.y;
        int fill = 0x6635D977;
        int border = 0xFF38E875;
        context.fill(x - 1, y - 1, x + 17, y + 17, fill);
        context.fill(x - 1, y - 1, x + 17, y, border);
        context.fill(x - 1, y + 16, x + 17, y + 17, border);
        context.fill(x - 1, y - 1, x, y + 17, border);
        context.fill(x + 16, y - 1, x + 17, y + 17, border);
    }

    @Override
    public void shutdown() {
        stopAutomation("мод выключен", false);
        for (EventBus.Subscription subscription : subscriptions) subscription.unsubscribe();
        subscriptions.clear();
        clearVisibleState();
        if (instance == this) instance = null;
    }
}

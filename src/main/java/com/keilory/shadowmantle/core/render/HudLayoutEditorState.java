package com.keilory.shadowmantle.core.render;

import net.minecraft.client.gui.DrawContext;
import org.joml.Vector2f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Captures the exact GUI draw operations emitted by each HUD renderer.
 * The same captured operations can be replayed as a preview while a
 * conditional HUD element is temporarily not being rendered.
 */
public final class HudLayoutEditorState {
    private static final Deque<CaptureScope> SCOPES = new ArrayDeque<>();
    private static final Map<String, RenderedElement> FRAME_ELEMENTS = new LinkedHashMap<>();
    private static final Map<String, Snapshot> LAST_RENDERED = new LinkedHashMap<>();

    private static boolean frameActive;
    private static boolean editorActive;
    private static boolean previewEnabled = true;
    private static boolean replaying;

    private HudLayoutEditorState() {}

    /** Starts a capture frame around the real InGameHud.render call. */
    public static void beginFrame() {
        if (!editorActive) return;
        FRAME_ELEMENTS.clear();
        SCOPES.clear();
        frameActive = true;
    }

    public static void endFrame() {
        if (!editorActive) return;
        frameActive = false;
        SCOPES.clear();
    }

    public static void setEditorActive(boolean active) {
        editorActive = active;
        if (!active) {
            replaying = false;
            SCOPES.clear();
        }
    }

    public static boolean isEditorActive() {
        return editorActive;
    }

    /** Drops stale preview geometry when a HUD element changes presentation mode. */
    public static void forgetElement(String id) {
        if (id == null) return;
        FRAME_ELEMENTS.remove(id);
        LAST_RENDERED.remove(id);
    }

    public static boolean isPreviewEnabled() {
        return editorActive && previewEnabled;
    }

    public static boolean previewEnabled() {
        return previewEnabled;
    }

    public static void setPreviewEnabled(boolean enabled) {
        previewEnabled = enabled;
    }

    /** Opens the draw-capture scope after the element transform has been applied. */
    public static void beginElement(DrawContext context, String id,
                                    float pivotX, float pivotY) {
        if (!editorActive || context == null || id == null) return;
        CaptureScope scope = new CaptureScope(id, pivotX, pivotY);
        SCOPES.push(scope);
    }

    /** Closes the current draw-capture scope and publishes its live bounds. */
    public static void endElement() {
        if (SCOPES.isEmpty()) return;
        CaptureScope scope = SCOPES.pop();
        if (scope.hitRects.isEmpty()) return;

        RenderedElement rendered = new RenderedElement(
                scope.id,
                scope.pivotX,
                scope.pivotY,
                scope.hitRects,
                scope.minX,
                scope.minY,
                scope.maxX,
                scope.maxY
        );
        FRAME_ELEMENTS.put(scope.id, rendered);

        if (!replaying && !scope.operations.isEmpty()) {
            LAST_RENDERED.put(scope.id, new Snapshot(
                    scope.id, scope.pivotX, scope.pivotY, List.copyOf(scope.operations)));
        }
    }

    /**
     * Records the actual geometry of one DrawContext primitive, transformed
     * through the current Matrix3x2fStack into screen GUI coordinates.
     */
    public static void capture(DrawContext context, float x1, float y1,
                               float x2, float y2, String operationKey,
                               Consumer<DrawContext> operation) {
        if (!editorActive || context == null || SCOPES.isEmpty()) return;
        CaptureScope scope = SCOPES.peek();

        Vector2f p1 = context.getMatrices().transformPosition(x1, y1, new Vector2f());
        Vector2f p2 = context.getMatrices().transformPosition(x2, y1, new Vector2f());
        Vector2f p3 = context.getMatrices().transformPosition(x2, y2, new Vector2f());
        Vector2f p4 = context.getMatrices().transformPosition(x1, y2, new Vector2f());

        float minX = Math.min(Math.min(p1.x, p2.x), Math.min(p3.x, p4.x));
        float minY = Math.min(Math.min(p1.y, p2.y), Math.min(p3.y, p4.y));
        float maxX = Math.max(Math.max(p1.x, p2.x), Math.max(p3.x, p4.x));
        float maxY = Math.max(Math.max(p1.y, p2.y), Math.max(p3.y, p4.y));

        if (maxX > minX && maxY > minY) {
            HitRect rect = new HitRect(minX, minY, maxX, maxY);
            scope.hitRects.add(rect);
            scope.minX = Math.min(scope.minX, minX);
            scope.minY = Math.min(scope.minY, minY);
            scope.maxX = Math.max(scope.maxX, maxX);
            scope.maxY = Math.max(scope.maxY, maxY);
        }

        if (!replaying && operation != null
                && (operationKey == null || scope.operationKeys.add(operationKey))) {
            scope.operations.add(operation);
        }
    }

    public static List<RenderedElement> renderedElements() {
        return List.copyOf(FRAME_ELEMENTS.values());
    }

    /** Returns the topmost element whose real draw geometry contains the pointer. */
    public static RenderedElement hitTest(double mouseX, double mouseY) {
        List<RenderedElement> elements = renderedElements();
        for (int i = elements.size() - 1; i >= 0; i--) {
            RenderedElement element = elements.get(i);
            if (element.contains(mouseX, mouseY)) return element;
        }
        return null;
    }

    /**
     * Replays the last real draw operations for conditional elements that are
     * absent from this frame. No sample content or placeholder geometry is made.
     */
    public static void replayInactive(DrawContext context) {
        if (!isPreviewEnabled() || replaying || context == null) return;

        List<Snapshot> snapshots = List.copyOf(LAST_RENDERED.values());
        replaying = true;
        try {
            for (Snapshot snapshot : snapshots) {
                if (FRAME_ELEMENTS.containsKey(snapshot.id)) continue;

                HudLayoutTransform.push(context, snapshot.id,
                        snapshot.pivotX, snapshot.pivotY);
                try {
                    for (Consumer<DrawContext> operation : snapshot.operations) {
                        operation.accept(context);
                    }
                } finally {
                    HudLayoutTransform.pop(context);
                }
            }
        } finally {
            replaying = false;
        }
    }

    private static final class CaptureScope {
        private final String id;
        private final float pivotX;
        private final float pivotY;
        private final Set<HitRect> hitRects = new LinkedHashSet<>();
        private final Set<String> operationKeys = new LinkedHashSet<>();
        private final List<Consumer<DrawContext>> operations = new ArrayList<>();
        private float minX = Float.POSITIVE_INFINITY;
        private float minY = Float.POSITIVE_INFINITY;
        private float maxX = Float.NEGATIVE_INFINITY;
        private float maxY = Float.NEGATIVE_INFINITY;

        private CaptureScope(String id, float pivotX, float pivotY) {
            this.id = id;
            this.pivotX = pivotX;
            this.pivotY = pivotY;
        }
    }

    private record Snapshot(String id, float pivotX, float pivotY,
                            List<Consumer<DrawContext>> operations) {}

    public record HitRect(float minX, float minY, float maxX, float maxY) {
        public boolean contains(double x, double y) {
            return x >= minX && x <= maxX && y >= minY && y <= maxY;
        }
    }

    public record Point(double x, double y) {}

    public record RenderedElement(String id, float pivotX, float pivotY,
                                  Set<HitRect> hitRects,
                                  float minX, float minY, float maxX, float maxY) {
        public boolean contains(double x, double y) {
            for (HitRect rect : hitRects) {
                if (rect.contains(x, y)) return true;
            }
            return false;
        }

        public Point[] corners() {
            return new Point[] {
                    new Point(minX, minY),
                    new Point(maxX, minY),
                    new Point(maxX, maxY),
                    new Point(minX, maxY)
            };
        }
    }
}

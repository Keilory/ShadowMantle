package com.keilory.shadowmantle.core.render;

import com.keilory.shadowmantle.config.ShadowMantleSettings;
import net.minecraft.client.gui.DrawContext;

/** Applies persistent translation and quarter-turn rotation to one HUD element. */
public final class HudLayoutTransform {
    private HudLayoutTransform() {}

    public static void push(DrawContext context, String id, float pivotX, float pivotY) {
        push(context, id, pivotX, pivotY, 0.0f, 0.0f);
    }

    /** Pushes the game transform and starts collecting the element's actual draw calls. */
    public static void push(DrawContext context, String id, float pivotX, float pivotY,
                            float width, float height) {
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(
                ShadowMantleSettings.hudOffsetX(id),
                ShadowMantleSettings.hudOffsetY(id)
        );
        int rotation = ShadowMantleSettings.hudRotation(id);
        if (rotation != 0) {
            matrices.rotateAbout((float) Math.toRadians(rotation), pivotX, pivotY);
        }
        // While the editor preview is active, hidden elements are drawn for
        // inspection without changing their saved visibility setting.
        if (!ShadowMantleSettings.hudElementVisible(id)
                && !HudLayoutEditorState.isPreviewEnabled()) {
            matrices.scale(0.0f, 0.0f);
        }
        HudLayoutEditorState.beginElement(context, id, pivotX, pivotY);
    }

    public static void pop(DrawContext context) {
        HudLayoutEditorState.endElement();
        context.getMatrices().popMatrix();
    }
}

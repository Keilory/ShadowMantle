package com.keilory.shadowmantle.core.minimap;

import net.minecraft.client.gui.DrawContext;

/** Filled polygons and Bresenham outlines; intentionally uses no marker textures. */
public final class PlayerMarkerRenderer {
    private static final float[][] TRIANGLE = {
            {0.0f, -1.0f}, {0.78f, 0.72f}, {-0.78f, 0.72f}
    };
    private static final float[][] ARROW = {
            {0.0f, -1.0f}, {0.48f, -0.20f}, {0.19f, -0.20f},
            {0.19f, 0.88f}, {-0.19f, 0.88f}, {-0.19f, -0.20f},
            {-0.48f, -0.20f}
    };
    private static final float[][] CHEVRON = {
            {0.0f, -1.0f}, {0.78f, 0.62f}, {0.39f, 0.62f},
            {0.0f, 0.02f}, {-0.39f, 0.62f}, {-0.78f, 0.62f}
    };
    private static final float[] X = new float[8];
    private static final float[] Y = new float[8];
    private static final float[] INTERSECTIONS = new float[8];

    private PlayerMarkerRenderer() { }

    public static void draw(DrawContext context, float centerX, float centerY,
                            double headingDegrees, int size, int color, int opacity,
                            int outlineColor, int outlineWidth, PlayerMarkerStyle style) {
        if (context == null || style == null || size < 2) return;

        float[][] points = switch (style) {
            case TRIANGLE -> TRIANGLE;
            case CHEVRON -> CHEVRON;
            case ARROW, OUTLINED_ARROW -> ARROW;
        };
        int width = Math.max(0, Math.min(4, outlineWidth));
        int alphaColor = withOpacity(color, opacity);
        int alphaOutline = withOpacity(outlineColor, opacity);

        if (width > 0 || style == PlayerMarkerStyle.OUTLINED_ARROW) {
            int stroke = Math.max(1, width);
            drawPolygon(context, centerX, centerY, headingDegrees,
                    points, size + stroke * 2, alphaOutline);
        }
        drawPolygon(context, centerX, centerY, headingDegrees,
                points, size, alphaColor);
    }

    private static void drawPolygon(DrawContext context, float centerX, float centerY,
                                    double headingDegrees, float[][] points,
                                    int size, int color) {
        double radians = Math.toRadians(headingDegrees);
        float sin = (float) Math.sin(radians);
        float cos = (float) Math.cos(radians);
        float radius = size / 2.0f;
        int count = points.length;

        float minY = Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            float px = points[i][0] * radius;
            float py = points[i][1] * radius;
            X[i] = centerX + px * cos - py * sin;
            Y[i] = centerY + px * sin + py * cos;
            minY = Math.min(minY, Y[i]);
            maxY = Math.max(maxY, Y[i]);
        }

        int firstY = (int) Math.floor(minY);
        int lastY = (int) Math.ceil(maxY);
        for (int scanY = firstY; scanY < lastY; scanY++) {
            float sampleY = scanY + 0.5f;
            int intersections = 0;
            for (int i = 0; i < count; i++) {
                int next = (i + 1) % count;
                float y1 = Y[i];
                float y2 = Y[next];
                if ((sampleY >= Math.min(y1, y2)) && sampleY < Math.max(y1, y2)) {
                    float fraction = (sampleY - y1) / (y2 - y1);
                    INTERSECTIONS[intersections++] = X[i] + fraction * (X[next] - X[i]);
                }
            }
            if (intersections >= 2) {
                for (int i = 0; i < intersections - 1; i++) {
                    for (int j = i + 1; j < intersections; j++) {
                        if (INTERSECTIONS[j] < INTERSECTIONS[i]) {
                            float swap = INTERSECTIONS[i];
                            INTERSECTIONS[i] = INTERSECTIONS[j];
                            INTERSECTIONS[j] = swap;
                        }
                    }
                }
                int left = (int) Math.floor(INTERSECTIONS[0]);
                int right = (int) Math.ceil(INTERSECTIONS[intersections - 1]);
                if (right > left) context.fill(left, scanY, right, scanY + 1, color);
            }
        }

        for (int i = 0; i < count; i++) {
            int next = (i + 1) % count;
            drawLine(context, Math.round(X[i]), Math.round(Y[i]),
                    Math.round(X[next]), Math.round(Y[next]), color);
        }
    }

    private static void drawLine(DrawContext context, int x0, int y0,
                                 int x1, int y1, int color) {
        int dx = Math.abs(x1 - x0);
        int sx = x0 < x1 ? 1 : -1;
        int dy = -Math.abs(y1 - y0);
        int sy = y0 < y1 ? 1 : -1;
        int error = dx + dy;
        while (true) {
            context.fill(x0, y0, x0 + 1, y0 + 1, color);
            if (x0 == x1 && y0 == y1) break;
            int twice = error * 2;
            if (twice >= dy) {
                error += dy;
                x0 += sx;
            }
            if (twice <= dx) {
                error += dx;
                y0 += sy;
            }
        }
    }

    private static int withOpacity(int color, int opacity) {
        int alpha = Math.max(0, Math.min(100, opacity)) * ((color >>> 24) & 255) / 100;
        return (color & 0x00FFFFFF) | (alpha << 24);
    }
}

package com.keilory.shadowmantle.core.feature;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import net.minecraft.client.gl.UniformType;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Immediate world-space geometry renderer with both x-ray and depth-tested layers.
 * Use the visible layer for geometry that should respect walls and terrain.
 */
public final class DungeonWorldOverlay {
    private static final RenderPipeline XRAY_GEOMETRY_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("shadowmantle", "pipeline/xray_geometry"))
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                    .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withBlend(BlendFunction.OVERLAY)
                    .withDepthWrite(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .build()
    );

    private static final RenderLayer XRAY_GEOMETRY_LAYER = RenderLayer.of(
            "shadowmantle_xray_geometry",
            4096,
            XRAY_GEOMETRY_PIPELINE,
            RenderLayer.MultiPhaseParameters.builder().build(false)
    );

    private static final RenderPipeline VISIBLE_GEOMETRY_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("shadowmantle", "pipeline/visible_geometry"))
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                    .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withBlend(BlendFunction.OVERLAY)
                    .withDepthWrite(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .build()
    );

    private static final RenderLayer VISIBLE_GEOMETRY_LAYER = RenderLayer.of(
            "shadowmantle_visible_geometry",
            4096,
            VISIBLE_GEOMETRY_PIPELINE,
            RenderLayer.MultiPhaseParameters.builder().build(false)
    );

    private static final Vec3d WORLD_UP = new Vec3d(0.0, 1.0, 0.0);
    private static final Vec3d WORLD_FORWARD = new Vec3d(0.0, 0.0, 1.0);

    private DungeonWorldOverlay() {
    }

    public static void render(WorldRenderContext context, GeometryWriter writer) {
        render(context, writer, XRAY_GEOMETRY_LAYER);
    }

    /** Renders with the world depth buffer so geometry is hidden behind blocks. */
    public static void renderVisible(WorldRenderContext context, GeometryWriter writer) {
        render(context, writer, VISIBLE_GEOMETRY_LAYER);
    }

    private static void render(WorldRenderContext context, GeometryWriter writer,
                               RenderLayer layer) {
        if (context == null || writer == null || context.matrices() == null
                || context.worldState() == null
                || context.worldState().cameraRenderState == null) return;

        Vec3d camera = context.worldState().cameraRenderState.pos;
        MatrixStack matrices = context.matrices();
        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);

        Matrix4f matrix = matrices.peek().getPositionMatrix();
        BufferBuilder buffer = Tessellator.getInstance().begin(
                VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        LineWriter lines = new LineWriter(buffer, matrix);
        try {
            writer.write(lines);
        } finally {
            matrices.pop();
        }

        // BufferBuilder.end() throws when no vertices were emitted. This can
        // happen when a render callback filters every entity or skips all geometry.
        if (!lines.hasVertices()) return;

        var built = buffer.end();
        if (built != null) layer.draw(built);
    }

    public static void drawBox(LineWriter lines, Box box, int argb) {
        double minX = box.minX;
        double minY = box.minY;
        double minZ = box.minZ;
        double maxX = box.maxX;
        double maxY = box.maxY;
        double maxZ = box.maxZ;

        lines.line(minX, minY, minZ, maxX, minY, minZ, argb);
        lines.line(maxX, minY, minZ, maxX, minY, maxZ, argb);
        lines.line(maxX, minY, maxZ, minX, minY, maxZ, argb);
        lines.line(minX, minY, maxZ, minX, minY, minZ, argb);

        lines.line(minX, maxY, minZ, maxX, maxY, minZ, argb);
        lines.line(maxX, maxY, minZ, maxX, maxY, maxZ, argb);
        lines.line(maxX, maxY, maxZ, minX, maxY, maxZ, argb);
        lines.line(minX, maxY, maxZ, minX, maxY, minZ, argb);

        lines.line(minX, minY, minZ, minX, maxY, minZ, argb);
        lines.line(maxX, minY, minZ, maxX, maxY, minZ, argb);
        lines.line(maxX, minY, maxZ, maxX, maxY, maxZ, argb);
        lines.line(minX, minY, maxZ, minX, maxY, maxZ, argb);
    }

    @FunctionalInterface
    public interface GeometryWriter {
        void write(LineWriter lines);
    }

    public static final class LineWriter {
        private static final double DEFAULT_LINE_WIDTH = 0.025;

        private final BufferBuilder buffer;
        private final Matrix4f matrix;
        private int vertexCount;

        private LineWriter(BufferBuilder buffer, Matrix4f matrix) {
            this.buffer = buffer;
            this.matrix = matrix;
        }

        /** Draws a slim volume instead of a one-pixel GL line. */
        public void line(double x1, double y1, double z1,
                         double x2, double y2, double z2, int argb) {
            thickLine(x1, y1, z1, x2, y2, z2, argb, DEFAULT_LINE_WIDTH);
        }

        /** Adds a camera-independent rectangular prism to represent a thick line. */
        public void thickLine(double x1, double y1, double z1,
                              double x2, double y2, double z2,
                              int argb, double width) {
            Vec3d start = new Vec3d(x1, y1, z1);
            Vec3d end = new Vec3d(x2, y2, z2);
            Vec3d direction = end.subtract(start).normalize();
            if (direction.lengthSquared() < 1.0E-8) return;

            Vec3d side = direction.crossProduct(WORLD_UP);
            if (side.lengthSquared() < 1.0E-8) side = direction.crossProduct(WORLD_FORWARD);
            side = side.normalize().multiply(Math.max(0.0125, width * 0.5));
            Vec3d up = side.crossProduct(direction).normalize()
                    .multiply(Math.max(0.0125, width * 0.5));

            Vec3d a = start.add(side).add(up);
            Vec3d b = start.subtract(side).add(up);
            Vec3d c = start.subtract(side).subtract(up);
            Vec3d d = start.add(side).subtract(up);
            Vec3d e = end.add(side).add(up);
            Vec3d f = end.subtract(side).add(up);
            Vec3d g = end.subtract(side).subtract(up);
            Vec3d h = end.add(side).subtract(up);

            quad(a, e, f, b, argb);
            quad(d, c, g, h, argb);
            quad(a, d, h, e, argb);
            quad(b, f, g, c, argb);
            quad(a, b, c, d, argb);
            quad(e, h, g, f, argb);
        }

        /** Draws one translucent horizontal tile without twelve costly box edges. */
        public void flatQuad(double minX, double y, double minZ,
                             double maxX, double maxZ, int argb) {
            quad(new Vec3d(minX, y, minZ),
                    new Vec3d(maxX, y, minZ),
                    new Vec3d(maxX, y, maxZ),
                    new Vec3d(minX, y, maxZ), argb);
        }

        /** Alias used by feature renderers for block and entity bounds. */
        public void box(Box bounds, int argb) {
            DungeonWorldOverlay.drawBox(this, bounds, argb);
        }

        private void quad(Vec3d first, Vec3d second, Vec3d third, Vec3d fourth, int argb) {
            vertex(first, argb);
            vertex(second, argb);
            vertex(third, argb);
            vertex(fourth, argb);
        }

        private boolean hasVertices() {
            return vertexCount > 0;
        }

        private void vertex(Vec3d position, int argb) {
            buffer.vertex(matrix, (float) position.x, (float) position.y,
                    (float) position.z).color(argb);
            vertexCount++;
        }
    }
}

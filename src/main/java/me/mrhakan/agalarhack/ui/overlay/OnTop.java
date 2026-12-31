package me.mrhakan.agalarhack.ui.overlay;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.gizmos.GizmoPrimitives;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;

/**
 * Takes the lines of an overlay, two corners at a time, and hands them to the game to be drawn over everything else, walls included.
 *
 * <p>The buffer the other overlays write into is depth tested like any block. What the game draws "always on top" goes into a pass of its own after the
 * world, with a depth of its own, and shaders and other renderers know about it. It is also the only one of the two that lets lines be see-through.
 */
final class OnTop implements VertexConsumer {
    private final GizmoPrimitives into;
    private final Vec3 camera;
    private Vec3 from, at;
    private int color;

    OnTop(GizmoPrimitives into, Vec3 camera) { this.into = into; this.camera = camera; }

    @Override public VertexConsumer addVertex(float x, float y, float z) { at = new Vec3(camera.x + x, camera.y + y, camera.z + z); return this; }
    @Override public VertexConsumer setColor(int r, int g, int b, int a) { color = ARGB.color(a, r, g, b); return this; }
    @Override public VertexConsumer setColor(int argb) { color = argb; return this; }

    /** The last thing said about a corner, so every second one completes a line. */
    @Override public VertexConsumer setLineWidth(float width) {
        if (from == null) from = at;
        else { into.addLine(from, at, color, width); from = null; }
        return this;
    }

    @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    @Override public VertexConsumer setUv(float u, float v) { return this; }
    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) { return this; }
    @Override public VertexConsumer setUv3(float u, float v) { return this; }
}

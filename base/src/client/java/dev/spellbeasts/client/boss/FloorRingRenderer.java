package dev.spellbeasts.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.spellbeasts.boss.FloorRing;
import dev.spellbeasts.boss.MarkLook;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Draws a broad ring on the flat floor of an arena. It fills from its inner to its outer edge. In the last moment clods of
 * earth come down all over it, and they lie there for as long as the ring does.
 */
final class FloorRingRenderer extends EntityRenderer<FloorRing, FloorRingRenderer.State> {
    /** Enough that the largest ring looks round. */
    private static final int PIECES = 64;
    /** One clod on this many blocks of the band. */
    private static final float CLOD_EVERY = 0.7F;
    /** How full the ring is when they appear above it. */
    private static final float FALLS_FROM = 0.7F;
    private static final float FALLS = 7;
    /** From the middle of the smallest and of the largest clod to its sides. */
    private static final float SMALLEST = 0.1F;
    private static final float LARGEST = 0.24F;
    private static final int CLOD_TOP = 0xFF7A5A3E;
    private static final int CLOD_SIDE = 0xFF553C28;
    private static final int CLOD_FOOT = 0xFF35241A;

    FloorRingRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /** One ring in one frame. */
    static final class State extends EntityRenderState {
        private float radius;
        private float filled;
        private MarkLook look;
        private int seed;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FloorRing ring, State state, float partialTicks) {
        super.extractRenderState(ring, state, partialTicks);
        state.radius = ring.radius();
        state.filled = ring.filled(state.ageInTicks);
        state.look = ring.look();
        state.seed = ring.getId();
    }

    @Override
    protected AABB getBoundingBoxForCulling(FloorRing ring, float partialTicks) {
        double size = ring.radius() + FloorRing.HALF_WIDTH;
        return super.getBoundingBoxForCulling(ring, partialTicks).inflate(size, FALLS, size);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        collector.submitCustomGeometry(poseStack, FloorLineRenderer.DARK, (pose, buffer) -> drawDark(state, new Pen(pose, buffer)));
        collector.submitCustomGeometry(poseStack, FloorLineRenderer.LIGHT, (pose, buffer) -> draw(state, new Pen(pose, buffer)));
    }

    /** What is dark: the other layer only adds light. */
    private static void drawDark(State state, Pen pen) {
        if (state.filled < 1) {
            float inner = state.radius - FloorRing.HALF_WIDTH;
            float outer = state.radius + FloorRing.HALF_WIDTH;
            pen.band(inner - FloorLineRenderer.DARK_EDGE, inner, FloorLineRenderer.BORDER_LIFT, state.look.edge);
            pen.band(outer, outer + FloorLineRenderer.DARK_EDGE, FloorLineRenderer.BORDER_LIFT, state.look.edge);
        }
        if (state.filled < FALLS_FROM) {
            return;
        }
        float height = FALLS * Math.max(0, 1 - state.filled) / (1 - FALLS_FROM);
        int clods = Mth.ceil(state.radius * Mth.TWO_PI / CLOD_EVERY);
        for (int i = 0; i < clods; i++) {
            float angle = (i + chance(state.seed, i)) * Mth.TWO_PI / clods;
            float out = state.radius + (chance(state.seed, i + 500) * 2 - 1) * (FloorRing.HALF_WIDTH - LARGEST);
            pen.clod(Mth.cos(angle) * out, height, Mth.sin(angle) * out, Mth.lerp(chance(state.seed, i + 1000), SMALLEST, LARGEST));
        }
    }

    private static void draw(State state, Pen pen) {
        float inner = state.radius - FloorRing.HALF_WIDTH;
        float outer = state.radius + FloorRing.HALF_WIDTH;
        // Once they have fallen, the floor is safe again, so nothing but the clods may be left of the warning.
        if (state.filled < 1) {
            if (state.filled > 0) {
                pen.band(inner, Mth.lerp(state.filled, inner, outer), FloorLineRenderer.LIFT, state.look.fill);
            }
            pen.band(inner, inner + FloorLineRenderer.BORDER, FloorLineRenderer.BORDER_LIFT, state.look.border);
            pen.band(outer - FloorLineRenderer.BORDER, outer, FloorLineRenderer.BORDER_LIFT, state.look.border);
        }
    }

    /** From 0 to 1, always the same for the same numbers, so that each clod stays where it is. */
    private static float chance(int seed, int index) {
        return (Mth.murmurHash3Mixer(seed * 131 + index) & 0xFFFF) / 65535F;
    }

    private record Pen(PoseStack.Pose pose, VertexConsumer buffer) {
        /** A flat ring between these two distances from the middle. */
        private void band(float inner, float outer, float height, int color) {
            for (int i = 0; i < PIECES; i++) {
                float from = i * Mth.TWO_PI / PIECES;
                float to = (i + 1) * Mth.TWO_PI / PIECES;
                vertex(Mth.cos(from) * inner, height, Mth.sin(from) * inner, color);
                vertex(Mth.cos(to) * inner, height, Mth.sin(to) * inner, color);
                vertex(Mth.cos(to) * outer, height, Mth.sin(to) * outer, color);
                vertex(Mth.cos(from) * outer, height, Mth.sin(from) * outer, color);
            }
        }

        /** A lump without a bottom, which nobody sees. */
        private void clod(float x, float bottom, float z, float size) {
            float top = bottom + size * 1.6F;
            vertex(x - size, top, z - size, CLOD_TOP);
            vertex(x - size, top, z + size, CLOD_TOP);
            vertex(x + size, top, z + size, CLOD_TOP);
            vertex(x + size, top, z - size, CLOD_TOP);
            for (int side = 0; side < 4; side++) {
                // Each side runs from one corner to the next.
                float fromX = side == 0 || side == 3 ? -size : size;
                float fromZ = side < 2 ? -size : size;
                float toX = side < 2 ? size : -size;
                float toZ = side == 0 || side == 3 ? -size : size;
                vertex(x + fromX, bottom, z + fromZ, CLOD_FOOT);
                vertex(x + fromX, top, z + fromZ, CLOD_SIDE);
                vertex(x + toX, top, z + toZ, CLOD_SIDE);
                vertex(x + toX, bottom, z + toZ, CLOD_FOOT);
            }
        }
        private void vertex(float x, float y, float z, int color) {
            buffer.addVertex(pose, x, y, z).setColor(color).setUv(0.5F, 0.5F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }
    }
}

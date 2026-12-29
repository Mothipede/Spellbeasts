package dev.spellbeasts.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.FloorLine;
import dev.spellbeasts.boss.MarkLook;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Draws a line on the flat floor of an arena, in the same look as the ring of a bolt. Its filling runs from the start to the
 * end. Once a line of lightning is full, a crooked bolt stands on it for as long as it hurts.
 */
final class FloorLineRenderer extends EntityRenderer<FloorLine, FloorLineRenderer.State> {
    /** The same layers and plain white picture as the ring, and the dark edge in one of its own for the same reason. */
    static final RenderType LIGHT = RenderTypes.eyes(Spellbeasts.id("textures/entity/bolt_ring.png"));
    static final RenderType DARK = RenderTypes.entityTranslucent(Spellbeasts.id("textures/entity/bolt_ring.png"));

    static final float BORDER = 0.1F;
    static final float DARK_EDGE = 0.08F;
    /** Above the ground, so that the two don't flicker. */
    static final float LIFT = 0.03F;
    /** A little higher, because the filling lies under it. */
    static final float BORDER_LIFT = 0.04F;
    private static final float KINK_EVERY = 0.8F;
    /** The bolt takes a new shape this often. Slow enough that it doesn't flash. */
    private static final int NEW_SHAPE_TICKS = 4;

    private static final int GLOW_COLOR = 0xA06FC7F2;
    private static final int GLOW_TOP_COLOR = 0x006FC7F2;

    FloorLineRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /** One line in one frame. */
    static final class State extends EntityRenderState {
        private float length;
        private float halfWidth;
        private float filled;
        private MarkLook look;
        /** The direction it runs, along the ground. */
        private float alongX;
        private float alongZ;
        private int seed;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FloorLine line, State state, float partialTicks) {
        super.extractRenderState(line, state, partialTicks);
        state.length = line.length();
        state.halfWidth = line.halfWidth();
        state.filled = line.filled(state.ageInTicks);
        state.look = line.look();
        float angle = line.getYRot(partialTicks) * Mth.DEG_TO_RAD;
        state.alongX = -Mth.sin(angle);
        state.alongZ = Mth.cos(angle);
        state.seed = line.getId() + (int) (state.ageInTicks / NEW_SHAPE_TICKS) * 31;
    }

    @Override
    protected AABB getBoundingBoxForCulling(FloorLine line, float partialTicks) {
        return super.getBoundingBoxForCulling(line, partialTicks).inflate(line.length(), 2, line.length());
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        collector.submitCustomGeometry(poseStack, DARK, (pose, buffer) -> drawEdges(new Pen(state, pose, buffer)));
        collector.submitCustomGeometry(poseStack, LIGHT, (pose, buffer) -> draw(new Pen(state, pose, buffer)));
    }

    private static void drawEdges(Pen pen) {
        float half = pen.state.halfWidth;
        pen.flat(0, pen.state.length, -half - DARK_EDGE, -half, BORDER_LIFT, pen.state.look.edge);
        pen.flat(0, pen.state.length, half, half + DARK_EDGE, BORDER_LIFT, pen.state.look.edge);
    }

    private static void draw(Pen pen) {
        float half = pen.state.halfWidth;
        float length = pen.state.length;
        MarkLook look = pen.state.look;
        pen.flat(0, length * Math.min(1, pen.state.filled), -half, half, LIFT, look.fill);
        pen.flat(0, length, -half, BORDER - half, BORDER_LIFT, look.border);
        pen.flat(0, length, half - BORDER, half, BORDER_LIFT, look.border);
        if (look != MarkLook.STORM || pen.state.filled < 1) {
            return;
        }
        pen.wall(0, -half, length, -half, 0, 0.7F, GLOW_COLOR, GLOW_TOP_COLOR);
        pen.wall(0, half, length, half, 0, 0.7F, GLOW_COLOR, GLOW_TOP_COLOR);
        int kinks = Mth.ceil(length / KINK_EVERY);
        for (int i = 0; i < kinks; i++) {
            float from = length * i / kinks;
            float to = length * (i + 1) / kinks;
            float height = 0.15F + 0.35F * chance(pen.state.seed, i + 100);
            pen.wall(from, side(pen.state.seed, i), to, side(pen.state.seed, i + 1), height, height + 0.12F, look.border, look.border);
        }
    }

    /** How far to the side the bolt is at this kink. */
    private static float side(int seed, int kink) {
        return (chance(seed, kink) - 0.5F) * 2 * (FloorLine.HALF_WIDTH - 0.2F);
    }

    /** From 0 to 1, always the same for the same numbers, so that the bolt keeps its shape between two frames. */
    private static float chance(int seed, int index) {
        return (Mth.murmurHash3Mixer(seed * 131 + index) & 0xFFFF) / 65535F;
    }

    /** Draws in the line's own directions: along it, and to its side. */
    private record Pen(State state, PoseStack.Pose pose, VertexConsumer buffer) {
        /** Lies on the floor. */
        private void flat(float from, float to, float left, float right, float height, int color) {
            vertex(from, left, height, color);
            vertex(from, right, height, color);
            vertex(to, right, height, color);
            vertex(to, left, height, color);
        }

        /** Stands upright. Drawn from both sides, because this layer shows only the front of a face. */
        private void wall(float from, float fromSide, float to, float toSide, float bottom, float top, int color, int topColor) {
            vertex(from, fromSide, bottom, color);
            vertex(to, toSide, bottom, color);
            vertex(to, toSide, top, topColor);
            vertex(from, fromSide, top, topColor);
            vertex(to, toSide, bottom, color);
            vertex(from, fromSide, bottom, color);
            vertex(from, fromSide, top, topColor);
            vertex(to, toSide, top, topColor);
        }

        private void vertex(float along, float side, float height, int color) {
            float x = state.alongX * along - state.alongZ * side;
            float z = state.alongZ * along + state.alongX * side;
            buffer.addVertex(pose, x, height, z).setColor(color).setUv(0.5F, 0.5F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }
    }
}

package dev.spellbeasts.client.lightning;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.lightning.BoltRing;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Draws the ring of a bolt. It has to be seen on white sand at noon and in tall grass at night, so it is a bright line
 * with a dark edge, and a curtain of light stands on it. It lies on every block by itself, so slopes don't hide it. In the
 * last half second the curtain shoots up and all of it turns white, which also shows in grass and from under water.
 */
final class BoltRingRenderer extends EntityRenderer<BoltRing, BoltRingRenderer.State> {
    /** The vanilla layer for glowing eyes: bright at night, and shader packs know it. It needs a picture, so a plain white one. */
    private static final RenderType LIGHT = RenderTypes.eyes(Spellbeasts.id("textures/entity/bolt_ring.png"));
    /**
     * For the dark edge. Shader packs add glowing eyes to what is behind them, so there they can only make it brighter. This
     * layer is drawn over it, and from both sides.
     */
    private static final RenderType DARK = RenderTypes.entityTranslucent(Spellbeasts.id("textures/entity/bolt_ring.png"));

    private static final int SEGMENTS = 32;
    private static final float LINE = 0.16F;
    private static final float EDGE = 0.1F;
    /** High enough to look out of tall grass. */
    private static final float CURTAIN = 1.3F;
    private static final float CURTAIN_AT_THE_END = 2.6F;
    /**
     * How strong the curtain is seen from inside. There it also stays low and ends below the eyes: whoever stands in the
     * ring has to notice it, even in grass, but still has to see the way out and the mobs around it.
     */
    private static final float FROM_INSIDE = 0.5F;
    /** The last half second, in ticks. */
    private static final int END = 10;
    /** The filling is cut into this many rings, so that each piece can lie on its own block. */
    private static final int FILL_BANDS = 4;
    /** Above the ground, so that the two don't flicker. */
    private static final float LIFT = 0.03F;

    private static final int LINE_COLOR = 0xFFE4F6FF;
    private static final int EDGE_COLOR = 0xD0102A44;
    private static final int CURTAIN_COLOR = 0xB06FC7F2;
    private static final int CURTAIN_TOP_COLOR = 0x006FC7F2;
    private static final int FILL_COLOR = 0x906FC7F2;
    private static final int END_COLOR = 0xF0FFFFFF;
    private static final int END_TOP_COLOR = 0x60FFFFFF;

    BoltRingRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /** One ring in one frame. */
    static final class State extends EntityRenderState {
        /** See {@link BoltRing#filled}. */
        private float filled;
        /** 0 until the last half second, then from 0.4 to 1, so that the change can't be missed. */
        private float end;
        private float radius;
        /** Height of the ground below each piece, seen from the ring's own height. The last row is under the line. NaN: no ground. */
        private final float[][] ground = new float[FILL_BANDS + 1][SEGMENTS];
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BoltRing ring, State state, float partialTicks) {
        super.extractRenderState(ring, state, partialTicks);
        state.filled = ring.filled(state.ageInTicks);
        float left = ring.left(state.ageInTicks);
        state.end = left > END ? 0 : Mth.clampedLerp(left / END, 1, 0.4F);
        state.radius = ring.radius();
        float fillRadius = state.radius - LINE;
        // The bands of the filling aren't drawn before it starts to fill.
        for (int band = state.filled > 0 ? 0 : FILL_BANDS; band <= FILL_BANDS; band++) {
            float radius = band == FILL_BANDS ? state.radius - LINE / 2 : (band + 0.5F) * fillRadius / FILL_BANDS;
            for (int i = 0; i < SEGMENTS; i++) {
                state.ground[band][i] = ground(ring.level(), state.x + x(i + 0.5F) * radius, state.y, state.z + z(i + 0.5F) * radius);
            }
        }
    }

    /** The top of the ground near this height, relative to it. */
    private static float ground(Level level, double x, double y, double z) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(x, y + 1, z).mutable();
        for (int i = 0; i < 6; i++, pos.move(0, -1, 0)) {
            BlockState state = level.getBlockState(pos);
            // The outline and not the collision shape, because one sinks into mud. Thin snow has no collision shape at all.
            boolean solid = !state.is(BlockTags.LEAVES)
                    && (state.is(Blocks.SNOW) || !state.getCollisionShape(level, pos).isEmpty());
            double top = solid ? state.getShape(level, pos).max(Direction.Axis.Y) : 0;
            top = Math.max(top, state.getFluidState().getHeight(level, pos));
            if (top > 0) {
                return (float) (pos.getY() + top - y);
            }
        }
        return Float.NaN;
    }

    @Override
    protected AABB getBoundingBoxForCulling(BoltRing ring, float partialTicks) {
        return super.getBoundingBoxForCulling(ring, partialTicks).inflate(ring.radius(), 4, ring.radius());
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        collector.submitCustomGeometry(poseStack, DARK, (pose, buffer) -> drawEdge(state, pose, buffer));
        collector.submitCustomGeometry(poseStack, LIGHT, (pose, buffer) -> draw(state, pose, buffer));
    }

    private static void drawEdge(State state, PoseStack.Pose pose, VertexConsumer buffer) {
        for (int i = 0; i < SEGMENTS; i++) {
            float ground = state.ground[FILL_BANDS][i];
            if (!isGap(state, i) && !Float.isNaN(ground)) {
                flatSide(pose, buffer, i, i + 1, state.radius, state.radius + EDGE, ground + LIFT, EDGE_COLOR);
            }
        }
    }

    /** While it follows someone it is a turning broken line, and a whole one once it stands still. */
    private static boolean isGap(State state, int segment) {
        return state.filled < 0 && Math.floorMod(segment + (int) state.ageInTicks, 4) == 0;
    }

    private static void draw(State state, PoseStack.Pose pose, VertexConsumer buffer) {
        float fillRadius = state.radius - LINE;
        int fillColor = ARGB.srgbLerp(state.end, FILL_COLOR, END_COLOR);
        for (int i = 0; i < SEGMENTS; i++) {
            for (int band = 0; band < FILL_BANDS; band++) {
                float inner = band * fillRadius / FILL_BANDS;
                float outer = Math.min((band + 1) * fillRadius / FILL_BANDS, state.filled * fillRadius);
                if (outer > inner) {
                    flat(pose, buffer, i, inner, outer, state.ground[band][i], fillColor);
                }
            }
            if (isGap(state, i)) {
                continue;
            }
            float ground = state.ground[FILL_BANDS][i];
            flat(pose, buffer, i, fillRadius, state.radius, ground, LINE_COLOR);
            // The inner side and the outer side. This layer draws only the front of a face.
            curtain(pose, buffer, i, i + 1, state, ground, true);
            curtain(pose, buffer, i + 1, i, state, ground, false);
        }
    }

    /** A piece of a ring lying on the ground. Both sides again, for someone who looks up at it out of the water. */
    private static void flat(PoseStack.Pose pose, VertexConsumer buffer, int segment, float inner, float outer, float ground, int color) {
        if (!Float.isNaN(ground)) {
            flatSide(pose, buffer, segment, segment + 1, inner, outer, ground + LIFT, color);
            flatSide(pose, buffer, segment + 1, segment, inner, outer, ground + LIFT, color);
        }
    }

    private static void flatSide(PoseStack.Pose pose, VertexConsumer buffer, int from, int to, float inner, float outer, float y, int color) {
        vertex(pose, buffer, from, inner, y, color);
        vertex(pose, buffer, to, inner, y, color);
        vertex(pose, buffer, to, outer, y, color);
        vertex(pose, buffer, from, outer, y, color);
    }

    /** One side of a piece of the light that stands on the line and fades upwards. */
    private static void curtain(PoseStack.Pose pose, VertexConsumer buffer, int from, int to, State state, float ground, boolean inside) {
        if (Float.isNaN(ground)) {
            return;
        }
        float top = ground + (inside ? CURTAIN : Mth.lerp(state.end, CURTAIN, CURTAIN_AT_THE_END));
        int color = ARGB.multiplyAlpha(ARGB.srgbLerp(state.end, CURTAIN_COLOR, END_COLOR), inside ? FROM_INSIDE : 1);
        int topColor = inside ? CURTAIN_TOP_COLOR : ARGB.srgbLerp(state.end, CURTAIN_TOP_COLOR, END_TOP_COLOR);
        vertex(pose, buffer, from, state.radius, ground, color);
        vertex(pose, buffer, to, state.radius, ground, color);
        vertex(pose, buffer, to, state.radius, top, topColor);
        vertex(pose, buffer, from, state.radius, top, topColor);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int segment, float radius, float y, int color) {
        buffer.addVertex(pose, x(segment) * radius, y, z(segment) * radius).setColor(color).setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    private static float x(float segment) {
        return Mth.cos(segment / SEGMENTS * Mth.TWO_PI);
    }

    private static float z(float segment) {
        return Mth.sin(segment / SEGMENTS * Mth.TWO_PI);
    }
}

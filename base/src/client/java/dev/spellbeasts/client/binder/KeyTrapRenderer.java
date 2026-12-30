package dev.spellbeasts.client.binder;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.binder.KeyTrap;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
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
 * Draws a ring of keys. They push up out of the floor and lean back, and in the last moment they all snap inwards like the teeth
 * of a trap. The red mark on the floor fills up until then, so one knows how much time is left.
 */
final class KeyTrapRenderer extends EntityRenderer<KeyTrap, KeyTrapRenderer.State> {
    private static final int KEYS = 11;
    /** Larger than those he throws. */
    private static final float SIZE = 2;
    private static final float RISES = 6;
    private static final float SINKS = 5;
    private static final float SNAPS = 2;
    /** How far below the floor they start, so that nothing of them shows. */
    private static final float DEPTH = 1.9F;
    /** Degrees above the floor, towards the middle. More than 90 is outwards. */
    private static final float LEANS_BACK = 108;
    private static final float SHUT = 38;
    /** The art kit builds the key with its middle this many blocks below its origin, and its ring this far behind that. */
    private static final float MODEL_CENTRE = 20 / 16F;
    private static final float MODEL_END = 7 / 16F;

    /** The layers of the marks that the bosses draw on the floor. */
    private static final RenderType LIGHT = RenderTypes.eyes(Spellbeasts.id("textures/entity/bolt_ring.png"));
    private static final RenderType DARK = RenderTypes.entityTranslucent(Spellbeasts.id("textures/entity/bolt_ring.png"));
    private static final RenderType KEY = RenderTypes.entityCutout(Spellbeasts.id("textures/entity/flying_key/flying_key.png"));
    private static final RenderType KEY_GLOW = RenderTypes.eyes(Spellbeasts.id("textures/entity/flying_key/flying_key_glow.png"));
    private static final int PIECES = 48;
    private static final int FILL = 0xFF5A0C10;
    private static final int BORDER = 0xFFE0322E;
    private static final int EDGE = 0xC0200406;

    private final Model model;

    KeyTrapRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new Model(context.bakeLayer(BinderClientModule.FLYING_KEY));
    }

    /** One ring in one frame. */
    static final class State extends EntityRenderState {
        /** Each ring begins somewhere else. */
        private float turn;
    }

    /** The key as it is. All that moves is the whole of it. */
    private static final class Model extends EntityModel<State> {
        private Model(ModelPart root) {
            super(root);
        }
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(KeyTrap trap, State state, float partialTicks) {
        super.extractRenderState(trap, state, partialTicks);
        state.turn = trap.getId() * 47 % 360;
    }

    @Override
    protected AABB getBoundingBoxForCulling(KeyTrap trap, float partialTicks) {
        return super.getBoundingBoxForCulling(trap, partialTicks).inflate(KeyTrap.RADIUS + 1, 2, KeyTrap.RADIUS + 1);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float age = state.ageInTicks;
        if (age < KeyTrap.SHUTS_AFTER) {
            collector.submitCustomGeometry(poseStack, DARK, (pose, buffer) ->
                    band(pose, buffer, KeyTrap.RADIUS, KeyTrap.RADIUS + 0.1F, 0.04F, EDGE));
            collector.submitCustomGeometry(poseStack, LIGHT, (pose, buffer) -> {
                // From the ring inwards, the way the keys will go.
                band(pose, buffer, KeyTrap.RADIUS * (1 - age / KeyTrap.SHUTS_AFTER), KeyTrap.RADIUS, 0.03F, FILL);
                band(pose, buffer, KeyTrap.RADIUS - 0.12F, KeyTrap.RADIUS, 0.04F, BORDER);
            });
        }
        float up = Math.min(1, age / RISES) * Math.clamp((KeyTrap.GONE_AFTER - age) / SINKS, 0, 1);
        float shut = Math.clamp((age - KeyTrap.SHUTS_AFTER + SNAPS) / SNAPS, 0, 1);
        float lean = Mth.lerp(shut * shut, LEANS_BACK, SHUT);
        for (int i = 0; i < KEYS; i++) {
            float angle = state.turn + i * 360F / KEYS;
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, angle);
            poseStack.translate(0, (up - 1) * DEPTH, -KeyTrap.RADIUS);
            // Half a turn more, because models are upside down and look to minus z.
            poseStack.rotateDegrees(Axis.XP, 180 - lean);
            poseStack.scale(SIZE, SIZE, SIZE);
            poseStack.translate(0, -MODEL_CENTRE, -MODEL_END);
            collector.submitModel(model, state, poseStack, KEY, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            collector.order(1).submitModel(model, state, poseStack, KEY_GLOW, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
        super.submit(state, poseStack, collector, camera);
    }

    /** A flat ring on the floor between these two distances from the middle. */
    private static void band(PoseStack.Pose pose, VertexConsumer buffer, float inner, float outer, float height, int color) {
        for (int i = 0; i < PIECES; i++) {
            float from = i * Mth.TWO_PI / PIECES;
            float to = (i + 1) * Mth.TWO_PI / PIECES;
            vertex(pose, buffer, from, inner, height, color);
            vertex(pose, buffer, to, inner, height, color);
            vertex(pose, buffer, to, outer, height, color);
            vertex(pose, buffer, from, outer, height, color);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float angle, float out, float height, int color) {
        buffer.addVertex(pose, Mth.cos(angle) * out, height, Mth.sin(angle) * out).setColor(color).setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}

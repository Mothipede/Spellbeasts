package dev.spellbeasts.client.beast.owl;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.owl.Owl;
import dev.spellbeasts.beast.owl.OwlModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;

/** Draws the Hooktalon on foot and in flight. */
final class OwlRenderer extends BeastRenderer<Owl, OwlRenderer.State> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(OwlAnimations.ALL, new Gait(OwlAnimations.WALK, 11, 0.6F));

    /** Its eyes flare up this many ticks before it strikes: just when its aim is fixed. */
    private static final int FLARE_BEFORE = 6;
    /** The tick of the stare in which its wings are spread. */
    private static final int WINGS_SPREAD = 10;

    /** The waves of its shout: rings of pixels, one picture beside the other, each wider than the last. */
    private static final RenderType WAVE = RenderTypes.entityCutout(Spellbeasts.id("textures/entity/marks/shout.png"));
    private static final int WAVE_PICTURES = 6;
    private static final int WAVES = 3;
    private static final int WAVE_EVERY = 3;
    private static final int WAVE_TICKS = 9;
    /** Half as wide as a picture, in blocks. */
    private static final float WAVE_SIZE = 2;

    OwlRenderer(EntityRendererProvider.Context context) {
        super(context, OwlModule.TYPE, new BeastModel<>(context.bakeLayer(OwlClientModule.LAYER), ANIMATIONS, "head"), 0.55F);
        addLayer(new FlareLayer(this));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected float flight(Owl owl, float partialTicks) {
        return owl.flight(partialTicks);
    }

    @Override
    public void extractRenderState(Owl owl, State state, float partialTicks) {
        super.extractRenderState(owl, state, partialTicks);
        Attack attack = owl.shownAttack();
        float tick = attack == null ? 0 : owl.actionAnimation.getTimeInMillis(state.ageInTicks) / 50F;
        boolean isDive = attack != null && (attack.name().equals("swoop") || attack.name().equals("snatch"));
        boolean isStare = attack != null && attack.name().equals("stare");
        state.flares = (isDive || isStare) && tick >= attack.windUp() - FLARE_BEFORE && tick < attack.windUp() + attack.active();
        state.shouts = attack == Owl.SHOUT ? tick - attack.windUp() : -1;
        state.wingsShine = isStare && tick >= WINGS_SPREAD && tick < attack.windUp() + attack.active();
    }

    /** With the waves in front of it. */
    @Override
    protected AABB getBoundingBoxForCulling(Owl owl, float partialTicks) {
        return super.getBoundingBoxForCulling(owl, partialTicks).inflate(Owl.SHOUT.reach());
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        if (state.shouts < 0 || state.isInvisible || state.deathTime > 0) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0, state.eyeHeight, 0);
        poseStack.rotateDegrees(Axis.YP, -state.bodyRot);
        collector.submitCustomGeometry(poseStack, WAVE, (pose, buffer) -> {
            for (int i = 0; i < WAVES; i++) {
                float way = (state.shouts - i * WAVE_EVERY) / WAVE_TICKS;
                if (way >= 0 && way < 1) {
                    wave(pose, buffer, 0.6F + way * Owl.SHOUT.reach(), (int) (way * WAVE_PICTURES));
                }
            }
        });
        poseStack.popPose();
    }

    private static void wave(PoseStack.Pose pose, VertexConsumer buffer, float ahead, int picture) {
        for (int corner = 0; corner < 4; corner++) {
            float right = corner == 1 || corner == 2 ? 1 : 0;
            float down = corner < 2 ? 1 : 0;
            buffer.addVertex(pose, (2 * right - 1) * WAVE_SIZE, (1 - 2 * down) * WAVE_SIZE, ahead).setColor(-1)
                    .setUv((picture + right) / WAVE_PICTURES, down)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }
    }

    /** With how much it is flying, and what lights up. */
    static final class State extends BeastRenderState {
        private boolean flares;
        private boolean wingsShine;
        /** Ticks since it opened its beak to shout, below 0 before that. */
        private float shouts;
    }

    /**
     * What lights up in an attack, over the usual glow: its eyes, wide open, when it fixes its aim and when it blinds, and before that
     * the eyes on the wings of a rare one.
     */
    private static final class FlareLayer extends RenderLayer<State, BeastModel<State>> {
        private FlareLayer(RenderLayerParent<State, BeastModel<State>> renderer) {
            super(renderer);
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
            if (!state.flares && !state.wingsShine || state.isInvisible || state.deathTime > 0) {
                return;
            }
            // The flare of a rare one has the eyes on its wings in it: in a dive all four light up at once.
            String name = "owl" + (state.isRare ? "_rare" : "") + (state.isSecond ? "_b" : "") + (state.flares ? "_flare" : "_spots");
            Identifier glow = Spellbeasts.id("textures/entity/owl/" + name + "_glow.png");
            collector.order(2).submitModel(getParentModel(), state, pose, RenderTypes.eyes(glow), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
    }
}

package dev.spellbeasts.client.shapeshifter;

import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import dev.spellbeasts.shapeshifter.Founder;
import dev.spellbeasts.shapeshifter.ShapeshifterModule;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.LightCoordsUtil;

/** Draws The Founder: a body of stars under white plates, with the six tablets in a ring behind it. */
final class FounderRenderer extends BeastRenderer<Founder, FounderRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            FounderAnimations.IDLE,
            new Gait(FounderAnimations.WALK, 24, 1),
            null,
            FounderAnimations.OPEN,
            FounderAnimations.DEATH,
            Map.of("cuts", FounderAnimations.CUTS, "sweep", FounderAnimations.SWEEP,
                    "rain", FounderAnimations.RAIN, "slam", FounderAnimations.SLAM));

    FounderRenderer(EntityRendererProvider.Context context) {
        super(context, ShapeshifterModule.FOUNDER, new Model(context.bakeLayer(ShapeshifterClientModule.FOUNDER)), 0.5F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Founder founder, State state, float partialTicks) {
        super.extractRenderState(founder, state, partialTicks);
        state.isWaiting = founder.isWaiting();
        // It stands in its own light, like a super rare boss.
        state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
    }

    /** What to draw in one frame. */
    static final class State extends BeastRenderState {
        private boolean isWaiting;
    }

    private static final class Model extends BeastModel<State> {
        private final KeyframeAnimation wait;
        private final ModelPart halo;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            wait = FounderAnimations.WAIT.bake(root);
            halo = root.createPartLookup().apply("halo");
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (state.isWaiting && state.deathTime == 0) {
                float turned = halo.yRot;
                resetPose();
                halo.yRot = turned;
                wait.apply((long) (state.ageInTicks * 50), 1);
            }
        }
    }
}

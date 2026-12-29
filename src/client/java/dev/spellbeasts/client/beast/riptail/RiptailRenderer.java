package dev.spellbeasts.client.beast.riptail;

import dev.spellbeasts.beast.riptail.Riptail;
import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the Riptail, with its stone under its arm or without it. */
final class RiptailRenderer extends BeastRenderer<Riptail, RiptailRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            RiptailAnimations.IDLE,
            new Gait(RiptailAnimations.WALK, 5, 0.55F),
            null,
            RiptailAnimations.OPEN,
            RiptailAnimations.DEATH,
            Map.of("skip", RiptailAnimations.SKIP, "spin", RiptailAnimations.SPIN, "slap", RiptailAnimations.SLAP));

    RiptailRenderer(EntityRendererProvider.Context context) {
        super(context, RiptailModule.TYPE, new Model(context.bakeLayer(RiptailClientModule.LAYER)), 0.35F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Riptail riptail, State state, float partialTicks) {
        super.extractRenderState(riptail, state, partialTicks);
        state.hasStone = riptail.hasStone();
        state.isAsleep = riptail.isAsleep();
    }

    /** With its eyes shut while it sleeps. */
    @Override
    protected String skin(State state) {
        return state.isAsleep ? "riptail_asleep" : super.skin(state);
    }

    @Override
    protected String glow(State state) {
        return skin(state) + "_glow";
    }

    /** What else shows on it. */
    static final class State extends BeastRenderState {
        private boolean hasStone;
        private boolean isAsleep;
    }

    /** Swims in the water, and floats there on its back when it sleeps. */
    private static final class Model extends BeastModel<State> {
        private final KeyframeAnimation swim;
        private final KeyframeAnimation sleep;
        private final ModelPart stone;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            swim = RiptailAnimations.SWIM.bake(root);
            sleep = RiptailAnimations.SLEEP.bake(root);
            stone = root.createPartLookup().apply("stone");
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            stone.visible = state.hasStone;
            if (state.deathTime == 0 && !state.isOpen && state.attack == null && state.isInWater) {
                // Instead of standing or walking, which has been applied already.
                resetPose();
                (state.isAsleep ? sleep : swim).apply((long) (state.ageInTicks * 50), 1);
            }
        }
    }
}

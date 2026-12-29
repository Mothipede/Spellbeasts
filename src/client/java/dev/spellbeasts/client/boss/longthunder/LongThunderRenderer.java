package dev.spellbeasts.client.boss.longthunder;

import dev.spellbeasts.boss.longthunder.LongThunder;
import dev.spellbeasts.boss.longthunder.LongThunderModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts Long Thunder's shape, animations and textures together. It glows brighter while it makes lightning. */
final class LongThunderRenderer extends BeastRenderer<LongThunder, LongThunderRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            LongThunderAnimations.IDLE,
            new Gait(LongThunderAnimations.WALK, 22, 0.6F),
            null,
            LongThunderAnimations.OPEN,
            LongThunderAnimations.DEATH,
            Map.of("phase", LongThunderAnimations.PHASE, "volley", LongThunderAnimations.VOLLEY,
                    "spear_dive", LongThunderAnimations.SPEAR_DIVE, "gale", LongThunderAnimations.GALE,
                    "spokes", LongThunderAnimations.SPOKES, "ball_lightning", LongThunderAnimations.BALL_LIGHTNING));
    private static final Set<String> MAKES_LIGHTNING = Set.of("volley", "spokes", "ball_lightning");

    /** What only this boss has to show. */
    static final class State extends BeastRenderState {
        /** How much of the flying animation to show, 0 to 1. */
        private float flight;
        private boolean isSinging;
    }

    LongThunderRenderer(EntityRendererProvider.Context context) {
        super(context, LongThunderModule.TYPE.id(), LongThunderModule.TYPE.attacks(),
                new Model(context.bakeLayer(LongThunderClientModule.LAYER)), 0.9F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(LongThunder bird, State state, float partialTicks) {
        super.extractRenderState(bird, state, partialTicks);
        state.flight = bird.flight(partialTicks);
        state.isSinging = bird.isSinging();
        // Its legs don't walk in the air.
        state.walkAnimationSpeed *= 1 - state.flight;
    }

    @Override
    protected String glow(State state) {
        boolean isCharged = state.isSinging || state.attack != null && MAKES_LIGHTNING.contains(state.attack);
        return isCharged ? "long_thunder_charged" : super.glow(state);
    }

    /** Also flies. Its attacks already have their own wing beats. */
    private static final class Model extends BeastModel<State> {
        private final KeyframeAnimation fly;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "neck_1");
            fly = LongThunderAnimations.FLY.bake(root);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (state.attack == null && !state.isOpen && state.deathTime == 0) {
                fly.apply((long) (state.ageInTicks * 50), state.flight);
            }
        }
    }
}

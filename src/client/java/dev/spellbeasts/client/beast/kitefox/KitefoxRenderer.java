package dev.spellbeasts.client.beast.kitefox;

import dev.spellbeasts.beast.kitefox.Kitefox;
import dev.spellbeasts.beast.kitefox.KitefoxModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the Kitefox on foot and on the wind. */
final class KitefoxRenderer extends BeastRenderer<Kitefox, KitefoxRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            KitefoxAnimations.IDLE,
            new Gait(KitefoxAnimations.WALK, 11, 0.48F),
            null,
            KitefoxAnimations.OPEN,
            KitefoxAnimations.DEATH,
            Map.of("gust", KitefoxAnimations.GUST, "dive", KitefoxAnimations.DIVE, "whirl", KitefoxAnimations.WHIRL,
                    "razor", KitefoxAnimations.RAZOR, "downburst", KitefoxAnimations.DOWNBURST),
            KitefoxAnimations.EAT, null);

    KitefoxRenderer(EntityRendererProvider.Context context) {
        super(context, KitefoxModule.TYPE, new Model(context.bakeLayer(KitefoxClientModule.LAYER)), 0.5F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Kitefox fox, State state, float partialTicks) {
        super.extractRenderState(fox, state, partialTicks);
        state.flight = fox.flight(partialTicks);
        // No steps in the air.
        state.walkAnimationSpeed *= 1 - state.flight;
    }

    /** The veins in its skins only light up while the wind carries it. */
    @Override
    protected String glow(State state) {
        return state.flight > 0.5F ? "kitefox_wind_glow" : super.glow(state);
    }

    /** With how much it is gliding. */
    static final class State extends BeastRenderState {
        private float flight;
    }

    /** Lies on the wind when it does nothing else. */
    private static final class Model extends BeastModel<State> {
        private final KeyframeAnimation fly;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "neck");
            fly = KitefoxAnimations.FLY.bake(root);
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

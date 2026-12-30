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
            new Gait(KitefoxAnimations.WALK, 15, 0.48F),
            null,
            KitefoxAnimations.OPEN,
            KitefoxAnimations.DEATH,
            Map.of("gust", KitefoxAnimations.GUST, "dive", KitefoxAnimations.DIVE, "whirl", KitefoxAnimations.WHIRL,
                    "razor", KitefoxAnimations.RAZOR, "downburst", KitefoxAnimations.DOWNBURST),
            KitefoxAnimations.EAT, null);

    KitefoxRenderer(EntityRendererProvider.Context context) {
        super(context, KitefoxModule.TYPE, new Model(context.bakeLayer(KitefoxClientModule.LAYER)), 0.7F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Kitefox fox, State state, float partialTicks) {
        super.extractRenderState(fox, state, partialTicks);
        state.flight = fox.flight(partialTicks);
        state.wind = fox.wind();
        // No steps in the air.
        state.walkAnimationSpeed *= 1 - state.flight;
    }

    /** The veins in its skins show how much wind is in them, so you see it fill up and let go. */
    @Override
    protected String shownGlow(State state) {
        return "kitefox" + (state.isRare ? "_rare" : "") + (state.isSecond ? "_b" : "")
                + (state.wind == 2 ? "_charged_glow" : state.wind == 1 ? "_wind_glow" : "_glow");
    }

    /** With how much it is gliding, and {@link Kitefox#wind}. */
    static final class State extends BeastRenderState {
        private float flight;
        private int wind;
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

package dev.spellbeasts.client.beast.gluttonhound;

import dev.spellbeasts.beast.gluttonhound.GluttonHound;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the Glutton Hound, which turns green after a bad meal. */
final class GluttonHoundRenderer extends BeastRenderer<GluttonHound, GluttonHoundRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            GluttonHoundAnimations.IDLE,
            new Gait(GluttonHoundAnimations.WALK, 10, 0.6F),
            new Gait(GluttonHoundAnimations.RUN, 11, 0.36F),
            GluttonHoundAnimations.OPEN,
            GluttonHoundAnimations.DEATH,
            Map.of("gulp", GluttonHoundAnimations.GULP, "belly_flop", GluttonHoundAnimations.BELLY_FLOP,
                    "inhale", GluttonHoundAnimations.INHALE, "eat", GluttonHoundAnimations.EAT));

    GluttonHoundRenderer(EntityRendererProvider.Context context) {
        super(context, GluttonHoundModule.TYPE,
                new BeastModel<>(context.bakeLayer(GluttonHoundClientModule.LAYER), ANIMATIONS, "neck"), 0.7F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GluttonHound hound, State state, float partialTicks) {
        super.extractRenderState(hound, state, partialTicks);
        state.sick = hound.isSick();
    }

    @Override
    protected String skin(State state) {
        return state.sick ? "glutton_hound_sick" : super.skin(state);
    }

    @Override
    protected String glow(State state) {
        return skin(state) + "_glow";
    }

    static final class State extends BeastRenderState {
        private boolean sick;
    }
}

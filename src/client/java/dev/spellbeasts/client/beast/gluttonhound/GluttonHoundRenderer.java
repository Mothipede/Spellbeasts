package dev.spellbeasts.client.beast.gluttonhound;

import dev.spellbeasts.beast.gluttonhound.GluttonHound;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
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
                    "inhale", GluttonHoundAnimations.INHALE, "eat", GluttonHoundAnimations.EAT,
                    "whirl", GluttonHoundAnimations.WHIRL));

    GluttonHoundRenderer(EntityRendererProvider.Context context) {
        super(context, GluttonHoundModule.TYPE,
                new Model(context.bakeLayer(GluttonHoundClientModule.LAYER)), 0.7F);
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

    /** Its hunger lights up the whole mouth when that opens wide. */
    @Override
    protected String glow(State state) {
        boolean isHungry = !state.sick && ("gulp".equals(state.attack) || "inhale".equals(state.attack));
        return isHungry ? (state.isSecond ? "glutton_hound_b" : "glutton_hound") + "_hungry_glow" : skin(state) + "_glow";
    }

    static final class State extends BeastRenderState {
        private boolean sick;
    }

    /** Shows all of the chain while it whirls, and otherwise only the short end that hangs down. */
    private static final class Model extends BeastModel<State> {
        private final ModelPart shortEnd;
        private final ModelPart allOfIt;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "neck");
            shortEnd = root.createPartLookup().apply("chain");
            allOfIt = root.createPartLookup().apply("chain_whip");
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            allOfIt.visible = "whirl".equals(state.attack) && state.deathTime == 0;
            shortEnd.visible = !allOfIt.visible;
        }
    }
}

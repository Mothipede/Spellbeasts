package dev.spellbeasts.client.beast.hushmoth;

import dev.spellbeasts.beast.hushmoth.Hushmoth;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the Hushmoth's shape, animations and textures together, and shows how it falls to dust. */
final class HushmothRenderer extends BeastRenderer<Hushmoth, HushmothRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            HushmothAnimations.IDLE,
            // One beat of the wings carries it 2 blocks, so it beats faster the faster it flies.
            new Gait(HushmothAnimations.FLY, 32, 1),
            null,
            HushmothAnimations.OPEN,
            HushmothAnimations.DEATH,
            Map.of("dust_kiss", HushmothAnimations.DUST_KISS, "scale_cloud", HushmothAnimations.SCALE_CLOUD, "needle", HushmothAnimations.NEEDLE,
                    "gale", HushmothAnimations.GALE, "brood", HushmothAnimations.BROOD),
            HushmothAnimations.EAT, null);

    HushmothRenderer(EntityRendererProvider.Context context) {
        super(context, HushmothModule.TYPE, new Model(context.bakeLayer(HushmothClientModule.LAYER)), 0.4F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Hushmoth moth, State state, float partialTicks) {
        super.extractRenderState(moth, state, partialTicks);
        state.isFalseMoth = moth.isFalseMoth();
        state.dustAge = moth.isDust() ? moth.dustTicks() + partialTicks : -1;
    }

    @Override
    protected String skin(State state) {
        return state.isFalseMoth ? "hushmoth_false" : super.skin(state);
    }

    @Override
    protected String glow(State state) {
        // Its eye spots are shut. That is how you tell.
        return state.isFalseMoth ? null : super.glow(state);
    }

    /** What only this beast has to show. */
    static final class State extends BeastRenderState {
        private boolean isFalseMoth;
        /** How long it has been falling to dust, in ticks; negative if it isn't. */
        private float dustAge;
    }

    /** The usual movements, and the collapse into dust, which is neither an attack nor a death. */
    private static final class Model extends BeastModel<State> {
        private final KeyframeAnimation burst;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            burst = HushmothAnimations.BURST.bake(root);
        }

        @Override
        public void setupAnim(State state) {
            if (state.dustAge < 0) {
                super.setupAnim(state);
            } else {
                resetPose();
                burst.apply((long) (state.dustAge * 50), 1);
            }
        }
    }
}

package dev.spellbeasts.client.beast.anvilback;

import dev.spellbeasts.beast.anvilback.Anvilback;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the Anvilback's shape, animations and textures together, and rolls it onto its back and up again. */
final class AnvilbackRenderer extends BeastRenderer<Anvilback, AnvilbackRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            AnvilbackAnimations.IDLE,
            new Gait(AnvilbackAnimations.WALK, 8, 0.7F),
            null,
            AnvilbackAnimations.OPEN,
            AnvilbackAnimations.DEATH,
            Map.of("stamp", AnvilbackAnimations.STAMP, "butt", AnvilbackAnimations.BUTT, "boulder", AnvilbackAnimations.BOULDER,
                    "spin", AnvilbackAnimations.SPIN, "quake", AnvilbackAnimations.QUAKE, "rockslide", AnvilbackAnimations.ROCKSLIDE),
            AnvilbackAnimations.EAT, AnvilbackAnimations.SLEEP);

    AnvilbackRenderer(EntityRendererProvider.Context context) {
        super(context, AnvilbackModule.TYPE, new Model(context.bakeLayer(AnvilbackClientModule.LAYER)), 0.9F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Anvilback beast, State state, float partialTicks) {
        super.extractRenderState(beast, state, partialTicks);
        state.rolled = beast.rolled(partialTicks);
    }

    /** Adds how far it lies on its back. */
    static final class State extends BeastRenderState {
        private float rolled;
    }

    private static final class Model extends BeastModel<State> {
        private final ModelPart whole;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "neck");
            whole = root.getChild("whole");
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            OnItsBack.pose(whole, state, state.rolled);
        }
    }
}

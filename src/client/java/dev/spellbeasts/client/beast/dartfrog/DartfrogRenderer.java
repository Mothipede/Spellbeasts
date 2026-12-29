package dev.spellbeasts.client.beast.dartfrog;

import dev.spellbeasts.beast.dartfrog.Dartfrog;
import dev.spellbeasts.beast.dartfrog.DartfrogModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the Dartfrog. Its throat lights up while it is full, and a rare one has claws of bone. */
final class DartfrogRenderer extends BeastRenderer<Dartfrog, DartfrogRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            DartfrogAnimations.IDLE,
            // It hops, so no foot slides over the ground. These numbers make one hop 2.5 blocks long.
            new Gait(DartfrogAnimations.WALK, 20, 0.5F),
            null,
            DartfrogAnimations.OPEN,
            DartfrogAnimations.DEATH,
            Map.of("darts", DartfrogAnimations.DARTS, "leap", DartfrogAnimations.LEAP, "lash", DartfrogAnimations.LASH,
                    "barrage", DartfrogAnimations.BARRAGE, "claws", DartfrogAnimations.CLAWS, "spines", DartfrogAnimations.SPINES));

    DartfrogRenderer(EntityRendererProvider.Context context) {
        super(context, DartfrogModule.TYPE, new Model(context.bakeLayer(DartfrogClientModule.LAYER)), 0.6F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Dartfrog frog, State state, float partialTicks) {
        super.extractRenderState(frog, state, partialTicks);
        state.isSwollen = frog.isSwollen();
    }

    /** Not named {@code _rare_glow}, because then the shared renderer would always use that one, even with a full throat. */
    @Override
    protected String glow(State state) {
        return "dart_frog" + (state.isRare ? "_bones" : "") + (state.isSwollen ? "_swollen" : "") + "_glow";
    }

    /** Also knows whether the throat is full. */
    static final class State extends BeastRenderState {
        private boolean isSwollen;
    }

    /** Leaves out the claws of an ordinary one. They are mirrored with the hands, so they can't be named like other rare parts. */
    private static final class Model extends BeastModel<State> {
        private final List<ModelPart> claws;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            claws = Stream.of("claws_l", "claws_r").map(root.createPartLookup()).toList();
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            claws.forEach(claw -> claw.visible = state.isRare);
        }
    }
}

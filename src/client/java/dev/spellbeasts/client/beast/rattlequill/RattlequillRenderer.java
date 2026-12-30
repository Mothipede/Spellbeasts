package dev.spellbeasts.client.beast.rattlequill;

import dev.spellbeasts.beast.rattlequill.Rattlequill;
import dev.spellbeasts.beast.rattlequill.RattlequillModule;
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

/** Draws the Rattlequill with as many rows of quills as it has left. */
final class RattlequillRenderer extends BeastRenderer<Rattlequill, RattlequillRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            RattlequillAnimations.IDLE,
            new Gait(RattlequillAnimations.WALK, 6, 0.6F),
            null,
            RattlequillAnimations.OPEN,
            RattlequillAnimations.DEATH,
            Map.of("volley", RattlequillAnimations.VOLLEY, "rain", RattlequillAnimations.RAIN, "rush", RattlequillAnimations.RUSH,
                    "recall", RattlequillAnimations.RECALL, "burst", RattlequillAnimations.BURST, "lances", RattlequillAnimations.LANCES));

    RattlequillRenderer(EntityRendererProvider.Context context) {
        super(context, RattlequillModule.TYPE, new Model(context.bakeLayer(RattlequillClientModule.LAYER)), 0.55F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Rattlequill beast, State state, float partialTicks) {
        super.extractRenderState(beast, state, partialTicks);
        state.rows = beast.rows();
    }

    /** Also knows how many rows of quills there are. */
    static final class State extends BeastRenderState {
        private int rows;
    }

    /** Leaves out the rows that it has shot. */
    private static final class Model extends BeastModel<State> {
        /** From its head to its tail, the order in which they fly. */
        private final List<ModelPart> rows;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            rows = Stream.of("row_1", "row_2", "row_3", "row_4").map(root.createPartLookup()).toList();
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            for (int i = 0; i < rows.size(); i++) {
                rows.get(i).visible = i >= rows.size() - state.rows;
            }
        }
    }
}

package dev.spellbeasts.client.beast.nineblades;

import dev.spellbeasts.beast.nineblades.NineBlades;
import dev.spellbeasts.beast.nineblades.NineBladesModule;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the shape, animations and textures of Nine Swords together, with those hilts that are still in its hide. */
public final class NineBladesRenderer extends BeastRenderer<NineBlades, NineBladesRenderer.State> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(NineBladesAnimations.ALL, new Gait(NineBladesAnimations.WALK, 14, 0.5F));

    /** What only this beast has to show. */
    public static final class State extends BeastRenderState {
        private final boolean[] isGone = new boolean[NineBlades.BLADES];
    }

    public NineBladesRenderer(EntityRendererProvider.Context context) {
        super(context, NineBladesModule.TYPE.id(), NineBladesModule.TYPE.attacks(), new Model(context.bakeLayer(NineBladesClientModule.LAYER)), 1);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(NineBlades bull, State state, float partialTicks) {
        super.extractRenderState(bull, state, partialTicks);
        for (int blade = 0; blade < NineBlades.BLADES; blade++) {
            state.isGone[blade] = bull.isGone(blade);
        }
    }

    /** Shows only the hilts that are still there. */
    private static final class Model extends BeastModel<State> {
        private final List<ModelPart> hilts;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            hilts = IntStream.range(0, NineBlades.BLADES).mapToObj(blade -> root.createPartLookup().apply("hilt_" + blade)).toList();
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            for (int blade = 0; blade < hilts.size(); blade++) {
                hilts.get(blade).visible = !state.isGone[blade];
            }
        }
    }
}

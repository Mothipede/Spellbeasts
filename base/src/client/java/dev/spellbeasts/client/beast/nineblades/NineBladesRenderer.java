package dev.spellbeasts.client.beast.nineblades;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.nineblades.BladeCarrier;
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
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** Puts the shape, animations and textures of Nine Swords together, with those hilts that are still in its hide. */
public final class NineBladesRenderer<T extends Fighter & BladeCarrier> extends BeastRenderer<T, NineBladesRenderer.State> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(NineBladesAnimations.ALL, new Gait(NineBladesAnimations.WALK, 14, 0.5F));

    /** What only this beast has to show. */
    public static final class State extends BeastRenderState {
        private static final int NONE = -1;

        private final boolean[] isPulled = new boolean[BladeCarrier.BLADES];
        private int loose;
    }

    /** @param attacks of whichever it draws: other mods have one too */
    public NineBladesRenderer(EntityRendererProvider.Context context, List<Attack> attacks) {
        super(context, NineBladesModule.TYPE.id(), attacks, new Model(context.bakeLayer(NineBladesClientModule.LAYER)), 1);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T bull, State state, float partialTicks) {
        super.extractRenderState(bull, state, partialTicks);
        state.loose = State.NONE;
        for (int blade = 0; blade < BladeCarrier.BLADES; blade++) {
            state.isPulled[blade] = bull.isPulled(blade);
            if (bull.isLoose(blade)) {
                state.loose = blade;
            }
        }
    }

    /** The loose hilt glints. It has a picture of its own, because all hilts are drawn at once. */
    @Override
    protected @Nullable String shownGlow(State state) {
        return state.loose == State.NONE ? super.shownGlow(state) : "nine_blades_" + (state.isRare ? "rare_" : "") + "loose_" + state.loose;
    }

    /** Shows no hilt that has been pulled, and makes the loose one wobble. */
    private static final class Model extends BeastModel<State> {
        /** In radians, and in ticks. Fast and wide enough to be seen from the other side of the room. */
        private static final float WOBBLE = 0.35F;
        private static final float WOBBLE_TAKES = 5;

        private final List<ModelPart> hilts;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            hilts = IntStream.range(0, BladeCarrier.BLADES).mapToObj(blade -> root.createPartLookup().apply("hilt_" + blade)).toList();
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            for (int blade = 0; blade < hilts.size(); blade++) {
                hilts.get(blade).visible = !state.isPulled[blade];
            }
            if (state.loose != State.NONE) {
                hilts.get(state.loose).zRot += WOBBLE * Mth.sin(state.ageInTicks * Mth.TWO_PI / WOBBLE_TAKES);
            }
        }
    }
}

package dev.spellbeasts.client.boss.nineswords;

import dev.spellbeasts.boss.nineswords.NineSwords;
import dev.spellbeasts.boss.nineswords.NineSwordsModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

/** Puts the shape, animations and textures of Nine Swords together, with those hilts that are still in its hide. */
final class NineSwordsRenderer extends BeastRenderer<NineSwords, NineSwordsRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            NineSwordsAnimations.IDLE,
            new Gait(NineSwordsAnimations.WALK, 14, 0.5F),
            null,
            NineSwordsAnimations.OPEN,
            NineSwordsAnimations.DEATH,
            Map.of("phase", NineSwordsAnimations.PHASE, "tusk_left", NineSwordsAnimations.TUSK_LEFT,
                    "tusk_right", NineSwordsAnimations.TUSK_RIGHT, "tusk_high", NineSwordsAnimations.TUSK_HIGH,
                    "gallop", NineSwordsAnimations.GALLOP, "gallop_back", NineSwordsAnimations.GALLOP_BACK,
                    "wallow_left", NineSwordsAnimations.WALLOW_LEFT, "wallow_right", NineSwordsAnimations.WALLOW_RIGHT,
                    "bristle_rain", NineSwordsAnimations.BRISTLE_RAIN, "old_iron", NineSwordsAnimations.OLD_IRON));

    /** What only this boss has to show. */
    static final class State extends BeastRenderState {
        private static final int NONE = -1;

        private final boolean[] isPulled = new boolean[NineSwords.BLADES];
        private int loose;
    }

    NineSwordsRenderer(EntityRendererProvider.Context context) {
        super(context, NineSwordsModule.TYPE.id(), NineSwordsModule.TYPE.attacks(),
                new Model(context.bakeLayer(NineSwordsClientModule.LAYER)), 1);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(NineSwords boar, State state, float partialTicks) {
        super.extractRenderState(boar, state, partialTicks);
        state.loose = State.NONE;
        for (int blade = 0; blade < NineSwords.BLADES; blade++) {
            state.isPulled[blade] = boar.isPulled(blade);
            if (boar.isLoose(blade)) {
                state.loose = blade;
            }
        }
    }

    /** The loose hilt glints. It has a picture of its own, because all hilts are drawn at once. */
    @Override
    protected String glow(State state) {
        return state.loose == State.NONE ? super.glow(state) : "nine_swords_loose_" + state.loose;
    }

    /** Shows no hilt that has been pulled, and makes the loose one wobble. */
    private static final class Model extends BeastModel<State> {
        /** In radians, and in ticks. Fast and wide enough to be seen from the other side of the room. */
        private static final float WOBBLE = 0.35F;
        private static final float WOBBLE_TAKES = 5;

        private final List<ModelPart> hilts;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            hilts = IntStream.range(0, NineSwords.BLADES).mapToObj(blade -> root.createPartLookup().apply("hilt_" + blade)).toList();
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
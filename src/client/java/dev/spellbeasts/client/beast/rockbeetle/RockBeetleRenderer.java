package dev.spellbeasts.client.beast.rockbeetle;

import dev.spellbeasts.beast.rockbeetle.RockBeetle;
import dev.spellbeasts.beast.rockbeetle.RockBeetleModule;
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

/** Puts the Gritbeetle's shape, animations and textures together, lights up its belly while its mouth is full, and leaves out the
 * crystals that it has burst. */
final class RockBeetleRenderer extends BeastRenderer<RockBeetle, RockBeetleRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            RockBeetleAnimations.IDLE,
            new Gait(RockBeetleAnimations.WALK, 9, 0.6F),
            null,
            RockBeetleAnimations.OPEN,
            RockBeetleAnimations.DEATH,
            Map.of("bite", RockBeetleAnimations.BITE, "spew", RockBeetleAnimations.SPEW, "rush", RockBeetleAnimations.RUSH,
                    "rockfall", RockBeetleAnimations.ROCKFALL, "rampage", RockBeetleAnimations.RAMPAGE, "shatter", RockBeetleAnimations.SHATTER));

    RockBeetleRenderer(EntityRendererProvider.Context context) {
        super(context, RockBeetleModule.TYPE, new Model(context.bakeLayer(RockBeetleClientModule.LAYER)), 0.9F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RockBeetle beetle, State state, float partialTicks) {
        super.extractRenderState(beetle, state, partialTicks);
        state.isFull = beetle.isFull();
        state.blazes = beetle.blazes();
        state.crystals = beetle.crystals(partialTicks);
    }

    @Override
    protected String glowEnding(State state) {
        return state.isFull ? "_full" : state.isRare && state.blazes ? "_hot" : "";
    }

    /** Adds whether it has just eaten, and its crystals. */
    static final class State extends BeastRenderState {
        private boolean isFull;
        private boolean blazes;
        private float crystals;
    }

    /** The crystals on its back are as large as they have grown. Those on its fists stay. */
    private static final class Model extends BeastModel<State> {
        private final List<ModelPart> crystals;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            crystals = IntStream.rangeClosed(1, 8).mapToObj(i -> root.createPartLookup().apply("rare_" + i)).toList();
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            for (ModelPart crystal : crystals) {
                crystal.visible = state.isRare && state.crystals > 0;
                crystal.xScale = state.crystals;
                crystal.yScale = state.crystals;
                crystal.zScale = state.crystals;
            }
        }
    }
}

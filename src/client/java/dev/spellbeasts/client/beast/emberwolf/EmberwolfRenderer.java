package dev.spellbeasts.client.beast.emberwolf;

import dev.spellbeasts.beast.emberwolf.Emberwolf;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the Emberwolf's shape, animations and textures together. The leader burns white, and a soaked wolf not at all. */
final class EmberwolfRenderer extends BeastRenderer<Emberwolf, EmberwolfRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            EmberwolfAnimations.IDLE,
            new Gait(EmberwolfAnimations.WALK, 9, 0.55F),
            new Gait(EmberwolfAnimations.RUN, 11, 0.34F),
            EmberwolfAnimations.OPEN,
            EmberwolfAnimations.DEATH,
            Map.of("lunge", EmberwolfAnimations.LUNGE, "snap", EmberwolfAnimations.SNAP, "howl", EmberwolfAnimations.HOWL,
                    "encircle", EmberwolfAnimations.ENCIRCLE, "harry", EmberwolfAnimations.HARRY),
            EmberwolfAnimations.EAT, EmberwolfAnimations.SLEEP);

    /** What only this beast has to show. */
    static final class State extends BeastRenderState {
        private boolean isLeader;
        private boolean isSoaked;
    }

    EmberwolfRenderer(EntityRendererProvider.Context context) {
        super(context, EmberwolfModule.TYPE,
                new BeastModel<>(context.bakeLayer(EmberwolfClientModule.LAYER), ANIMATIONS, "neck"), 0.5F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Emberwolf wolf, State state, float partialTicks) {
        super.extractRenderState(wolf, state, partialTicks);
        state.isLeader = wolf.isLeader();
        state.isSoaked = wolf.isSoaked();
    }

    @Override
    protected String skin(State state) {
        return state.isSoaked ? "emberwolf_soaked" : super.skin(state);
    }

    @Override
    protected String glow(State state) {
        return state.isSoaked ? null : state.isLeader ? state.isSecond ? "emberwolf_leader_b_glow" : "emberwolf_leader_glow" : super.glow(state);
    }
}

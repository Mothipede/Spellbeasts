package dev.spellbeasts.client.boss.longthunder;

import dev.spellbeasts.boss.longthunder.LongThunder;
import dev.spellbeasts.boss.longthunder.LongThunderModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Set;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts Long Thunder's shape, animations and textures together. It glows brighter while it makes lightning. */
final class LongThunderRenderer extends BeastRenderer<LongThunder, LongThunderRenderer.State> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(LongThunderAnimations.ALL, new Gait(LongThunderAnimations.WALK, 22, 0.6F));
    private static final Set<String> MAKES_LIGHTNING = Set.of("volley", "spokes", "ball_lightning");

    /** What only this boss has to show. */
    static final class State extends BeastRenderState {
        private boolean isSinging;
    }

    LongThunderRenderer(EntityRendererProvider.Context context) {
        super(context, LongThunderModule.TYPE.id(), LongThunderModule.TYPE.attacks(),
                new BeastModel<>(context.bakeLayer(LongThunderClientModule.LAYER), ANIMATIONS, "neck_1"), 0.9F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected float flight(LongThunder bird, float partialTicks) {
        return bird.flight(partialTicks);
    }

    @Override
    public void extractRenderState(LongThunder bird, State state, float partialTicks) {
        super.extractRenderState(bird, state, partialTicks);
        state.isSinging = bird.isSinging();
    }

    @Override
    protected String glow(State state) {
        boolean isCharged = state.isSinging || state.attack != null && MAKES_LIGHTNING.contains(state.attack);
        return isCharged ? "long_thunder_charged" : super.glow(state);
    }
}

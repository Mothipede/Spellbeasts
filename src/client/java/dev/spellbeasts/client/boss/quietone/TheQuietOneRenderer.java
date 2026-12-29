package dev.spellbeasts.client.boss.quietone;

import dev.spellbeasts.boss.quietone.TheQuietOne;
import dev.spellbeasts.boss.quietone.TheQuietOneModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the Quiet One's shape, animations and textures together. The faces on its wings wake up when it has been found. */
final class TheQuietOneRenderer extends BeastRenderer<TheQuietOne, TheQuietOneRenderer.State> {
    static final BeastAnimations ANIMATIONS = new BeastAnimations(
            TheQuietOneAnimations.IDLE,
            // One beat of the wings carries it 3 blocks.
            new Gait(TheQuietOneAnimations.FLY, 48, 1),
            null,
            TheQuietOneAnimations.OPEN,
            TheQuietOneAnimations.DEATH,
            Map.of("phase", TheQuietOneAnimations.PHASE, "dust_line", TheQuietOneAnimations.DUST_LINE, "kiss", TheQuietOneAnimations.KISS,
                    "snuff", TheQuietOneAnimations.SNUFF, "silk", TheQuietOneAnimations.SILK, "false_moths", TheQuietOneAnimations.FALSE_MOTHS));
    /** Among its false moths it can't keep its eyes shut: they open for a moment, again and again. */
    private static final int BLINK_EVERY = 50;
    private static final int BLINK = 12;

    /** What only this boss has to show. */
    static final class State extends BeastRenderState {
        private boolean isAwake;
    }

    TheQuietOneRenderer(EntityRendererProvider.Context context) {
        super(context, TheQuietOneModule.TYPE.id(), TheQuietOneModule.TYPE.attacks(),
                new BeastModel<>(context.bakeLayer(TheQuietOneClientModule.LAYER), ANIMATIONS, "head"), 0.9F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TheQuietOne moth, State state, float partialTicks) {
        super.extractRenderState(moth, state, partialTicks);
        state.isAwake = moth.isOpen() || !moth.isAlive() || moth.isDancing() && moth.tickCount % BLINK_EVERY < BLINK;
    }

    @Override
    protected String skin(State state) {
        return state.isAwake ? "the_quiet_one_awake" : super.skin(state);
    }

    @Override
    protected String glow(State state) {
        return state.isAwake ? super.glow(state) : null;
    }
}

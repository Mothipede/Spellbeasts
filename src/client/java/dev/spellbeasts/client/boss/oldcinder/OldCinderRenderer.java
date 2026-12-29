package dev.spellbeasts.client.boss.oldcinder;

import dev.spellbeasts.boss.oldcinder.OldCinder;
import dev.spellbeasts.boss.oldcinder.OldCinderModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts Old Cinder's shape, animations and textures together. Its mane burns hotter with every phase, and not at all when wet. */
final class OldCinderRenderer extends BeastRenderer<OldCinder, OldCinderRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            OldCinderAnimations.IDLE,
            new Gait(OldCinderAnimations.WALK, 21, 0.56F),
            new Gait(OldCinderAnimations.RUN, 25, 0.36F),
            OldCinderAnimations.OPEN,
            OldCinderAnimations.DEATH,
            Map.of("phase", OldCinderAnimations.PHASE, "lunge", OldCinderAnimations.LUNGE, "swipe", OldCinderAnimations.SWIPE,
                    "tail", OldCinderAnimations.TAIL, "breath", OldCinderAnimations.BREATH, "howl", OldCinderAnimations.HOWL,
                    "wildfire", OldCinderAnimations.WILDFIRE));

    /** What only this boss has to show. */
    static final class State extends BeastRenderState {
        private int phase;
    }

    OldCinderRenderer(EntityRendererProvider.Context context) {
        super(context, OldCinderModule.TYPE.id(), OldCinderModule.TYPE.attacks(),
                new BeastModel<>(context.bakeLayer(OldCinderClientModule.LAYER), ANIMATIONS, "neck"), 1.1F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(OldCinder cinder, State state, float partialTicks) {
        super.extractRenderState(cinder, state, partialTicks);
        state.phase = cinder.phase();
    }

    @Override
    protected String skin(State state) {
        return state.isOpen ? "old_cinder_out" : super.skin(state);
    }

    @Override
    protected String glow(State state) {
        return state.isOpen ? null : switch (state.phase) {
            case 2 -> "old_cinder_glow_yellow";
            case 3 -> "old_cinder_glow_white";
            default -> super.glow(state);
        };
    }
}

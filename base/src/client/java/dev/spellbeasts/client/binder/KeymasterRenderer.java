package dev.spellbeasts.client.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.binder.Keymaster;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;

/** Draws the Keymaster. */
final class KeymasterRenderer extends BeastRenderer<Keymaster, KeymasterRenderer.State> {
    private static final Identifier ID = Spellbeasts.id("keymaster");
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            KeymasterAnimations.IDLE,
            new Gait(KeymasterAnimations.WALK, 16, 0.56F),
            null,
            KeymasterAnimations.OPEN,
            KeymasterAnimations.DEATH,
            Map.of("key_fan", KeymasterAnimations.KEY_FAN, "chain_sweep", KeymasterAnimations.CHAIN_SWEEP,
                    "shut", KeymasterAnimations.SHUT));

    KeymasterRenderer(EntityRendererProvider.Context context) {
        super(context, ID, Keymaster.ATTACKS, new BeastModel<>(context.bakeLayer(BinderClientModule.KEYMASTER), ANIMATIONS, "head"), 0.5F);
    }

    @Override
    protected String skin(State state) {
        return "keymaster_" + state.skin;
    }

    @Override
    protected String glow(State state) {
        return skin(state) + "_glow";
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Keymaster keymaster, State state, float partialTicks) {
        super.extractRenderState(keymaster, state, partialTicks);
        state.skin = keymaster.skin();
    }

    /** What to draw in one frame. */
    static final class State extends BeastRenderState {
        private String skin = "hold";
    }
}

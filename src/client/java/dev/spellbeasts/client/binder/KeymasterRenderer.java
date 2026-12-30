package dev.spellbeasts.client.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.binder.Fortress;
import dev.spellbeasts.binder.Keymaster;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Draws the Keymaster in the colours of his fortress, or in crimson in his own hold. */
final class KeymasterRenderer extends BeastRenderer<Keymaster, KeymasterRenderer.State> {
    private static final Identifier ID = Spellbeasts.id("keymaster");
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            KeymasterAnimations.IDLE,
            new Gait(KeymasterAnimations.WALK, 16, 0.56F),
            null,
            KeymasterAnimations.OPEN,
            KeymasterAnimations.DEATH,
            Map.of("key_fan", KeymasterAnimations.KEY_FAN, "chain_sweep", KeymasterAnimations.CHAIN_SWEEP,
                    "turnkey", KeymasterAnimations.TURNKEY, "shut", KeymasterAnimations.SHUT));

    KeymasterRenderer(EntityRendererProvider.Context context) {
        super(context, ID, Keymaster.ATTACKS, new Model(context.bakeLayer(BinderClientModule.KEYMASTER)), 0.5F);
    }

    @Override
    protected String skin(State state) {
        return "keymaster_" + (state.fortress != null ? state.fortress.id() : state.isSecond ? "hold_b" : "hold");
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
        // As for the beasts: one that is called "B" shows the second skin. Only in his hold, because the others wear their Elder's colours.
        state.isSecond = Component.literal("B").equals(keymaster.getCustomName());
        state.fortress = keymaster.fortress();
        state.isWaiting = keymaster.isWaiting();
    }

    /** What to draw in one frame. */
    static final class State extends BeastRenderState {
        /** Null in his own hold. */
        private @Nullable Fortress fortress;
        private boolean isWaiting;
    }

    /** Stands back while something fights for him. */
    private static final class Model extends BeastModel<State> {
        private final KeyframeAnimation wait;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            wait = KeymasterAnimations.WAIT.bake(root);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (state.isWaiting && state.attack == null && !state.isOpen && state.deathTime == 0) {
                resetPose();
                wait.apply((long) (state.ageInTicks * 50), 1);
            }
        }
    }
}

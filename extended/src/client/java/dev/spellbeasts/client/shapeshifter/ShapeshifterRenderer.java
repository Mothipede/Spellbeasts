package dev.spellbeasts.client.shapeshifter;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import dev.spellbeasts.client.binder.KeymasterAnimations;
import dev.spellbeasts.shapeshifter.Founder;
import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.shapeshifter.Shapeshifter;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * Draws a shapeshifter as itself. It has the shape of the Keymaster in robes of its own, white with the colour of its lands. The boss
 * of the bosses wears black and gold, and has the keys and the chain as well.
 */
final class ShapeshifterRenderer extends BeastRenderer<Shapeshifter, ShapeshifterRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            KeymasterAnimations.IDLE,
            new Gait(KeymasterAnimations.WALK, 16, 0.56F),
            null,
            KeymasterAnimations.OPEN,
            KeymasterAnimations.DEATH,
            Map.of("cuts", KeymasterAnimations.KEY_FAN, "sweep", KeymasterAnimations.CHAIN_SWEEP,
                    "rain", KeymasterAnimations.TURNKEY, "slam", KeymasterAnimations.SHUT));

    ShapeshifterRenderer(EntityRendererProvider.Context context, BeastType<?> type) {
        // The pictures lie with those of the Keymaster.
        super(context, Spellbeasts.id("keymaster"), type.attacks(), new Model(context.bakeLayer(ShapeshifterClientModule.LAYER)), 0.5F);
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
    public void extractRenderState(Shapeshifter shapeshifter, State state, float partialTicks) {
        super.extractRenderState(shapeshifter, state, partialTicks);
        state.isFounder = shapeshifter instanceof Founder;
        Lands lands = shapeshifter.lands();
        state.skin = state.isFounder ? "founder" : "shifter_" + (lands == null ? Lands.WHITE_GROVE : lands).getSerializedName();
        state.isWaiting = shapeshifter.isWaiting();
    }

    /** What to draw in one frame. */
    static final class State extends BeastRenderState {
        private String skin = "founder";
        private boolean isFounder;
        private boolean isWaiting;
    }

    private static final class Model extends BeastModel<State> {
        private final KeyframeAnimation wait;
        private final ModelPart keys;
        private final ModelPart greatKey;
        private final ModelPart chain;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            wait = KeymasterAnimations.WAIT.bake(root);
            Function<String, ModelPart> parts = root.createPartLookup();
            keys = parts.apply("keys");
            greatKey = parts.apply("great_key");
            chain = parts.apply("chain_a");
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            keys.visible = greatKey.visible = chain.visible = state.isFounder;
            if (state.isWaiting && state.isFounder && state.deathTime == 0) {
                resetPose();
                wait.apply((long) (state.ageInTicks * 50), 1);
            }
        }
    }
}

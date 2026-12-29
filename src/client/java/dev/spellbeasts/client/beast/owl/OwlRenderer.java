package dev.spellbeasts.client.beast.owl;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.owl.Owl;
import dev.spellbeasts.beast.owl.OwlModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** Draws the Dreadowl on foot and in flight. */
final class OwlRenderer extends BeastRenderer<Owl, OwlRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            OwlAnimations.IDLE,
            new Gait(OwlAnimations.WALK, 11, 0.6F),
            null,
            OwlAnimations.OPEN,
            OwlAnimations.DEATH,
            Map.of("swoop", OwlAnimations.SWOOP, "talons", OwlAnimations.TALONS, "gust", OwlAnimations.GUST,
                    "snatch", OwlAnimations.SNATCH, "stare", OwlAnimations.STARE));

    OwlRenderer(EntityRendererProvider.Context context) {
        super(context, OwlModule.TYPE, new Model(context.bakeLayer(OwlClientModule.LAYER)), 0.55F);
        addLayer(new StareLayer(this));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Owl owl, State state, float partialTicks) {
        super.extractRenderState(owl, state, partialTicks);
        state.flight = owl.flight(partialTicks);
        // No steps in the air.
        state.walkAnimationSpeed *= 1 - state.flight;
    }

    /** With how much it is flying. */
    static final class State extends BeastRenderState {
        private float flight;
    }

    /** Sails on spread wings when it is in the air and does nothing else. */
    private static final class Model extends BeastModel<State> {
        private final KeyframeAnimation fly;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            fly = OwlAnimations.FLY.bake(root);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (state.attack == null && !state.isOpen && state.deathTime == 0) {
                fly.apply((long) (state.ageInTicks * 50), state.flight);
            }
        }
    }

    /** The eyes of a rare one, wide open, over their usual glow. */
    private static final class StareLayer extends RenderLayer<State, BeastModel<State>> {
        private static final Identifier EYES = Spellbeasts.id("textures/entity/owl/owl_stare_glow.png");

        private StareLayer(RenderLayerParent<State, BeastModel<State>> renderer) {
            super(renderer);
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
            if ("stare".equals(state.attack) && !state.isInvisible && state.deathTime == 0) {
                collector.order(2).submitModel(getParentModel(), state, pose, RenderTypes.eyes(EYES), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            }
        }
    }
}

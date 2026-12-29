package dev.spellbeasts.client.beast.riptail;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.riptail.RiptailStone;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** Draws the thrown stone: it spins as it skips, and bobs where it waits to be taken. */
final class RiptailStoneRenderer extends EntityRenderer<RiptailStone, RiptailStoneRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/riptail_stone/riptail_stone.png");

    private final Model model;

    RiptailStoneRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new Model(context.bakeLayer(RiptailClientModule.STONE_LAYER));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RiptailStone stone, State state, float partialTicks) {
        super.extractRenderState(stone, state, partialTicks);
        state.isFlying = stone.isFlying();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        // The same steps that turn the model of any mob the right way up.
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501F, 0);
        collector.submitModel(model, state, pose, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    /** What the renderer needs to know about a stone in one frame. */
    static final class State extends EntityRenderState {
        private boolean isFlying;
    }

    /** Its two movements, one at a time. */
    private static final class Model extends EntityModel<State> {
        private final KeyframeAnimation bob;
        private final KeyframeAnimation fly;

        private Model(ModelPart root) {
            super(root);
            bob = RiptailStoneAnimations.IDLE.bake(root);
            fly = RiptailStoneAnimations.FLY.bake(root);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            (state.isFlying ? fly : bob).apply((long) (state.ageInTicks * 50), 1);
        }
    }
}

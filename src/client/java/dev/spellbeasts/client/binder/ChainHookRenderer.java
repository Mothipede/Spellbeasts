package dev.spellbeasts.client.binder;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.binder.ChainHook;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Draws the Catcher's hook and the chain back to his hand, from the same pieces that hang on his arm. */
final class ChainHookRenderer extends EntityRenderer<ChainHook, ChainHookRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/binder/binder.png");
    /** The piece of chain on the model is 8 pixels long. */
    private static final float LINK = 0.5F;

    private final ModelPart hook;
    private final ModelPart link;

    ChainHookRenderer(EntityRendererProvider.Context context) {
        super(context);
        // Two copies of the model, because the links must not have a hook each.
        hook = piece(context, "catcher_hook");
        link = piece(context, "catcher_chain");
        link.getChild("catcher_hook").visible = false;
    }

    /** One piece of the model, moved from the arm to the origin. */
    private static ModelPart piece(EntityRendererProvider.Context context, String name) {
        ModelPart part = context.bakeLayer(BinderClientModule.BINDER).createPartLookup().apply(name);
        part.setPos(0, 0, 0);
        return part;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ChainHook entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        Entity thrower = entity.getOwner();
        state.toHand = thrower == null ? Vec3.ZERO
                : ChainHook.handOf(thrower, partialTicks).subtract(entity.getPosition(partialTicks));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        double length = state.toHand.length();
        if (length > 0.01) {
            poseStack.pushPose();
            // The pieces hang down from the arm in the model, which is plus Y there. So plus Y points away from the hand.
            Vec3 away = state.toHand.scale(-1 / length);
            poseStack.rotate(new Quaternionf().rotationTo(0, 1, 0, (float) away.x, (float) away.y, (float) away.z));
            submitPiece(hook, state, poseStack, collector);
            // Whole links, stretched a little so that the last one ends in the hand.
            int links = Math.max(1, (int) Math.round(length / LINK));
            poseStack.scale(1, (float) length / (links * LINK), 1);
            for (int i = 0; i < links; i++) {
                poseStack.translate(0, -LINK, 0);
                submitPiece(link, state, poseStack, collector);
            }
            poseStack.popPose();
        }
        super.submit(state, poseStack, collector, camera);
    }

    private static void submitPiece(ModelPart piece, State state, PoseStack poseStack, SubmitNodeCollector collector) {
        collector.submitModelPart(piece, poseStack, RenderTypes.entityCutout(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
    }

    /** The chain is visible even when its hook is off the screen. */
    @Override
    protected boolean affectedByCulling(ChainHook entity) {
        return false;
    }

    /** What to draw in one frame. */
    static final class State extends EntityRenderState {
        private Vec3 toHand = Vec3.ZERO;
    }
}

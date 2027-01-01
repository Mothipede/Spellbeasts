package dev.spellbeasts.client.beast.paleadder;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.paleadder.GroundFangs;
import dev.spellbeasts.client.ThingRenderer;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;

/** Draws the two fangs that come out of the ground. All they do is in their one animation. */
final class GroundFangsRenderer extends ThingRenderer<GroundFangs, GroundFangsRenderer.State> {
    private static final Identifier SKIN = Spellbeasts.id("textures/entity/ground_fangs/ground_fangs.png");

    GroundFangsRenderer(EntityRendererProvider.Context context) {
        super(context, new Model<>(context.bakeLayer(PaleAdderClientModule.GROUND_FANGS), root -> {
            KeyframeAnimation snap = GroundFangsAnimations.IDLE.bake(root);
            return state -> snap.apply(age(state), 1);
        }));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GroundFangs fangs, State state, float partialTicks) {
        super.extractRenderState(fangs, state, partialTicks);
        state.yRot = fangs.getYRot(partialTicks);
    }

    @Override
    protected void place(State state, PoseStack pose) {
        pose.rotateDegrees(Axis.YP, 180 - state.yRot);
    }

    @Override
    protected Identifier skin(State state) {
        return SKIN;
    }

    /** What the renderer needs to know about them in one frame. */
    static final class State extends EntityRenderState {
        private float yRot;
    }
}

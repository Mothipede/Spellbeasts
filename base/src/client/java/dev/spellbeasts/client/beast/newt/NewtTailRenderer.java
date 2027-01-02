package dev.spellbeasts.client.beast.newt;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.newt.NewtTail;
import dev.spellbeasts.client.ThingRenderer;
import java.util.function.Consumer;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

/** Draws a tail without its newt: it thrashes on the ground, tumbles through the air, or swells up before it bursts. */
final class NewtTailRenderer extends ThingRenderer<NewtTail, NewtTailRenderer.State> {
    private static final Identifier TEXTURE = texture("newt_tail");
    private static final Identifier GLOW = texture("newt_tail_glow");
    private static final Identifier SECOND_TEXTURE = texture("newt_tail_b");
    private static final Identifier SECOND_GLOW = texture("newt_tail_b_glow");

    NewtTailRenderer(EntityRendererProvider.Context context) {
        super(context, new Model<>(context.bakeLayer(NewtClientModule.TAIL_LAYER), NewtTailRenderer::movements));
        shadowRadius = 0.4F;
    }

    private static Identifier texture(String name) {
        return Spellbeasts.id("textures/entity/newt_tail/" + name + ".png");
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(NewtTail tail, State state, float partialTicks) {
        super.extractRenderState(tail, state, partialTicks);
        state.yRot = tail.getYRot(partialTicks);
        state.isSecond = tail.showsSecondSkin();
        state.isFlying = tail.isFlying();
        state.isSwelling = tail.isSwelling();
        state.swelling.copyFrom(tail.swelling);
    }

    @Override
    protected void place(State state, PoseStack pose) {
        pose.rotateDegrees(Axis.YP, 180 - state.yRot);
        pose.scale(NewtRenderer.SIZE, NewtRenderer.SIZE, NewtRenderer.SIZE);
    }

    @Override
    protected Identifier skin(State state) {
        return state.isSecond ? SECOND_TEXTURE : TEXTURE;
    }

    @Override
    protected Identifier glow(State state) {
        return state.isSecond ? SECOND_GLOW : GLOW;
    }

    /** What the renderer needs to know about a tail in one frame. */
    static final class State extends EntityRenderState {
        private float yRot;
        private boolean isSecond;
        private boolean isFlying;
        private boolean isSwelling;
        private final AnimationState swelling = new AnimationState();
    }

    /** Its three movements, one at a time. */
    private static Consumer<State> movements(ModelPart root) {
        KeyframeAnimation thrash = NewtTailAnimations.IDLE.bake(root);
        KeyframeAnimation fly = NewtTailAnimations.FLY.bake(root);
        KeyframeAnimation swell = NewtTailAnimations.SWELL.bake(root);
        return state -> {
            if (state.isSwelling) {
                swell.apply(state.swelling, state.ageInTicks);
            } else {
                (state.isFlying ? fly : thrash).apply(age(state), 1);
            }
        };
    }
}

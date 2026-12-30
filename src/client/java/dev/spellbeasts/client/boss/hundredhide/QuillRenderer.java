package dev.spellbeasts.client.boss.hundredhide;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.hundredhide.Quill;
import dev.spellbeasts.client.ThingRenderer;
import java.util.function.Consumer;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

/** Draws a quill of the heron. Twice as large as its model once it stands, because players have to find it in the fight. */
final class QuillRenderer extends ThingRenderer<Quill, QuillRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/quill/quill.png");
    private static final Identifier GLOW = Spellbeasts.id("textures/entity/quill/quill_glow.png");
    private static final float SCALE = 2;
    /** How high the middle of the shaft is in the model, in blocks. */
    private static final float MIDDLE = 0.25F;
    /** From the middle to the tip. */
    private static final float TIP = 0.4F;

    QuillRenderer(EntityRendererProvider.Context context) {
        super(context, new Model<>(context.bakeLayer(HundredhideClientModule.QUILL), QuillRenderer::movements));
    }

    /** One quill in one frame. */
    static final class State extends EntityRenderState {
        private float yRot;
        private float xRot;
        private final AnimationState stuck = new AnimationState();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Quill quill, State state, float partialTicks) {
        super.extractRenderState(quill, state, partialTicks);
        state.yRot = quill.getYRot();
        state.xRot = quill.getXRot();
        state.stuck.copyFrom(quill.stuck);
    }

    @Override
    protected void place(State state, PoseStack pose) {
        pose.rotateDegrees(Axis.YP, 180 - state.yRot);
        pose.rotateDegrees(Axis.XP, -state.xRot);
        if (state.stuck.isStarted()) {
            // Its tip is in the floor, where the quill itself is.
            pose.translate(0, 0, TIP * SCALE);
        }
        pose.scale(SCALE, SCALE, SCALE);
        // It turns round the middle of its shaft.
        pose.translate(0, -MIDDLE, 0);
    }

    @Override
    protected Identifier skin(State state) {
        return TEXTURE;
    }

    @Override
    protected Identifier glow(State state) {
        return GLOW;
    }

    /** It turns while it flies, shivers when it hits the floor, and then only its feather moves. */
    private static Consumer<State> movements(ModelPart root) {
        KeyframeAnimation fly = QuillAnimations.FLY.bake(root);
        KeyframeAnimation stick = QuillAnimations.STICK.bake(root);
        KeyframeAnimation idle = QuillAnimations.IDLE.bake(root);
        return state -> {
            if (state.stuck.isStarted()) {
                stick.apply(state.stuck, state.ageInTicks);
                idle.apply(state.stuck, state.ageInTicks);
            } else {
                fly.apply(age(state), 1);
            }
        };
    }
}

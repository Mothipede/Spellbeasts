package dev.spellbeasts.client.beast.rattlequill;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.rattlequill.RattlequillSpine;
import dev.spellbeasts.client.ThingRenderer;
import java.util.function.Consumer;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;
import org.jspecify.annotations.Nullable;

/** Draws one quill: it shivers when it hits the ground, trembles when it is called, and shines whenever it can hurt or soon will. */
final class RattlequillSpineRenderer extends ThingRenderer<RattlequillSpine, RattlequillSpineRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/rattlequill_spine/rattlequill_spine.png");
    private static final Identifier GLOW = Spellbeasts.id("textures/entity/rattlequill_spine/rattlequill_spine_glow.png");
    /** How high above the ground its shaft lies in the model, in blocks. */
    private static final float SHAFT = 0.25F;
    /** How much longer the long quills of a rare beast are. */
    private static final float LONG = 1.5F;

    RattlequillSpineRenderer(EntityRendererProvider.Context context) {
        super(context, new Model<>(context.bakeLayer(RattlequillClientModule.SPINE_LAYER), RattlequillSpineRenderer::movements));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RattlequillSpine quill, State state, float partialTicks) {
        super.extractRenderState(quill, state, partialTicks);
        state.yRot = quill.getYRot(partialTicks);
        state.xRot = quill.getXRot(partialTicks);
        state.isLong = quill.isLong();
        state.isTrembling = quill.isTrembling();
        state.isLit = quill.isCalled() || !quill.isStanding();
        state.sticking.copyFrom(quill.sticking);
    }

    @Override
    protected void place(State state, PoseStack pose) {
        pose.rotateDegrees(Axis.YP, 180 - state.yRot);
        pose.rotateDegrees(Axis.XP, -state.xRot);
        if (state.isLong) {
            pose.scale(1, 1, LONG);
        }
        // It turns round its shaft and not round a point below it.
        pose.translate(0, -SHAFT, 0);
    }

    @Override
    protected Identifier skin(State state) {
        return TEXTURE;
    }

    @Override
    protected @Nullable Identifier glow(State state) {
        return state.isLit ? GLOW : null;
    }

    /** What the renderer needs to know about a quill in one frame. */
    static final class State extends EntityRenderState {
        private float yRot;
        private float xRot;
        private boolean isLong;
        private boolean isTrembling;
        private boolean isLit;
        private final AnimationState sticking = new AnimationState();
    }

    /** Its two movements. In the air it keeps still. */
    private static Consumer<State> movements(ModelPart root) {
        KeyframeAnimation tremble = RattlequillSpineAnimations.IDLE.bake(root);
        KeyframeAnimation stick = RattlequillSpineAnimations.STICK.bake(root);
        return state -> {
            if (state.isTrembling) {
                tremble.apply(age(state), 1);
            } else if (!state.isLit) {
                stick.apply(state.sticking, state.ageInTicks);
            }
        };
    }
}

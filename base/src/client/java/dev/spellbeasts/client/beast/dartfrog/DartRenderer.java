package dev.spellbeasts.client.beast.dartfrog;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.dartfrog.Dart;
import dev.spellbeasts.client.ThingRenderer;
import java.util.function.Consumer;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Draws one dart. It turns round its shaft, and its wet tip shines. A bone from the back of a rare one doesn't. */
final class DartRenderer extends ThingRenderer<Dart, DartRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/dart_frog_dart/dart_frog_dart.png");
    private static final Identifier GLOW = Spellbeasts.id("textures/entity/dart_frog_dart/dart_frog_dart_glow.png");
    private static final Identifier BONE = Spellbeasts.id("textures/entity/dart_frog_dart/dart_frog_dart_bone.png");
    /** How high above the ground its shaft lies in the model, in blocks. */
    private static final float SHAFT = 0.25F;

    DartRenderer(EntityRendererProvider.Context context) {
        super(context, new Model<>(context.bakeLayer(DartfrogClientModule.DART_LAYER), DartRenderer::movements));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Dart dart, State state, float partialTicks) {
        super.extractRenderState(dart, state, partialTicks);
        state.yRot = dart.getYRot(partialTicks);
        state.xRot = dart.getXRot(partialTicks);
        state.isBone = dart.isBone();
    }

    @Override
    protected void place(State state, PoseStack pose) {
        pose.rotateDegrees(Axis.YP, 180 - state.yRot);
        pose.rotateDegrees(Axis.XP, -state.xRot);
        // It turns round its shaft and not round a point below it.
        pose.translate(0, -SHAFT, 0);
    }

    @Override
    protected Identifier skin(State state) {
        return state.isBone ? BONE : TEXTURE;
    }

    @Override
    protected @Nullable Identifier glow(State state) {
        return state.isBone ? null : GLOW;
    }

    /** What the renderer needs to know about a dart in one frame. */
    static final class State extends EntityRenderState {
        private float yRot;
        private float xRot;
        private boolean isBone;
    }

    /** Its only movement. */
    private static Consumer<State> movements(ModelPart root) {
        KeyframeAnimation spin = DartAnimations.IDLE.bake(root);
        return state -> spin.apply(age(state), 1);
    }
}

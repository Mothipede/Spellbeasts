package dev.spellbeasts.client.beast.switchtail;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.switchtail.TailRing;
import dev.spellbeasts.client.ThingRenderer;
import java.util.function.Consumer;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;
import org.jspecify.annotations.Nullable;

/** Draws one ring: it draws together, glimmers, creeps round and shines once it is lit, and snaps shut. */
final class TailRingRenderer extends ThingRenderer<TailRing, TailRingRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/tail_ring/tail_ring.png");
    private static final Identifier GLIMMER = Spellbeasts.id("textures/entity/tail_ring/tail_ring_glow.png");
    private static final Identifier LIT = Spellbeasts.id("textures/entity/tail_ring/tail_ring_lit_glow.png");
    private static final int CLOSES_IN = (int) (TailRingAnimations.CLOSE.lengthInSeconds() * 20);

    TailRingRenderer(EntityRendererProvider.Context context) {
        super(context, new Model<>(context.bakeLayer(SwitchtailClientModule.RING_LAYER), TailRingRenderer::movements));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TailRing ring, State state, float partialTicks) {
        super.extractRenderState(ring, state, partialTicks);
        state.yRot = ring.getYRot();
        state.isLit = ring.isLit() && !ring.isSnapped();
        state.snapping.copyFrom(ring.snapping);
    }

    @Override
    protected void place(State state, PoseStack pose) {
        pose.rotateDegrees(Axis.YP, 180 - state.yRot);
    }

    @Override
    protected Identifier skin(State state) {
        return TEXTURE;
    }

    @Override
    protected @Nullable Identifier glow(State state) {
        return state.snapping.isStarted() ? null : state.isLit ? LIT : GLIMMER;
    }

    /** What the renderer needs to know about a ring in one frame. */
    static final class State extends EntityRenderState {
        private float yRot;
        private boolean isLit;
        private final AnimationState snapping = new AnimationState();
    }

    /** Its three movements, one at a time. */
    private static Consumer<State> movements(ModelPart root) {
        KeyframeAnimation close = TailRingAnimations.CLOSE.bake(root);
        KeyframeAnimation creep = TailRingAnimations.IDLE.bake(root);
        KeyframeAnimation snap = TailRingAnimations.SNAP.bake(root);
        return state -> {
            if (state.snapping.isStarted()) {
                snap.apply(state.snapping, state.ageInTicks);
            } else if (state.ageInTicks < CLOSES_IN) {
                close.apply(age(state), 1);
            } else if (state.isLit) {
                creep.apply(age(state), 1);
            }
        };
    }
}

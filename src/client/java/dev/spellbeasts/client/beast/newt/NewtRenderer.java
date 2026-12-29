package dev.spellbeasts.client.beast.newt;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.beast.newt.Newt;
import dev.spellbeasts.beast.newt.NewtModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the newt with as much of its tail as it has. */
final class NewtRenderer extends BeastRenderer<Newt, NewtRenderer.State> {
    /** It is drawn this much larger than its model: long enough to block a path. */
    static final float SIZE = 1.3F;
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            NewtAnimations.IDLE,
            new Gait(NewtAnimations.WALK, 7 * SIZE, 0.58F),
            null,
            NewtAnimations.OPEN,
            NewtAnimations.DEATH,
            Map.of("snap", NewtAnimations.SNAP, "sweep", NewtAnimations.SWEEP, "slide", NewtAnimations.SLIDE,
                    "arch", NewtAnimations.ARCH, "flail", NewtAnimations.FLAIL, "cast", NewtAnimations.CAST));

    NewtRenderer(EntityRendererProvider.Context context) {
        super(context, NewtModule.TYPE, new Model(context.bakeLayer(NewtClientModule.LAYER)), 0.8F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected void scale(State state, PoseStack pose) {
        pose.scale(SIZE, SIZE, SIZE);
    }

    @Override
    public void extractRenderState(Newt newt, State state, float partialTicks) {
        super.extractRenderState(newt, state, partialTicks);
        state.tail = newt.tail();
    }

    /** What else shows on it. */
    static final class State extends BeastRenderState {
        /** How much of the tail there is, 0 to 1. */
        private float tail;
    }

    /** Swims in the water. */
    private static final class Model extends BeastModel<State> {
        private final KeyframeAnimation swim;
        private final ModelPart tail;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            swim = NewtAnimations.SWIM.bake(root);
            tail = root.createPartLookup().apply("tail");
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (state.deathTime == 0 && !state.isOpen && state.attack == null && state.isInWater) {
                // Instead of standing or walking, which has been applied already.
                resetPose();
                swim.apply((long) (state.ageInTicks * 50), 1);
            }
            tail.visible = state.tail > 0;
            tail.xScale *= state.tail;
            tail.yScale *= state.tail;
            tail.zScale *= state.tail;
        }
    }
}

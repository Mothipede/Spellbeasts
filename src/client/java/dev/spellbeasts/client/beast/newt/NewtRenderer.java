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
import org.jspecify.annotations.Nullable;

/**
 * Draws the newt with as much of its tail as it has. The light in it flares up each time it heals or grows new tails, and its warts
 * fill with poison before they burst.
 */
final class NewtRenderer extends BeastRenderer<Newt, NewtRenderer.State> {
    /** It is drawn this much larger than its model: long enough to block a path. */
    static final float SIZE = 1.3F;
    /** When its warts are full, in ticks of the attack: they are empty again when they have burst. */
    private static final int WARTS_FULL = 7;
    private static final int WARTS_EMPTY = 27;
    /** It heals once a second, and for this part of it one sees that. */
    private static final int SECOND = 20;
    private static final int MENDING = 9;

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
    protected @Nullable String flare(State state) {
        if ("arch".equals(state.attack)) {
            float tick = state.action.getTimeInMillis(state.ageInTicks) / 50F;
            return tick >= WARTS_FULL && tick < WARTS_EMPTY ? "poison" : null;
        }
        return "cast".equals(state.attack) || state.isMending && state.ageInTicks % SECOND < MENDING ? "mend" : null;
    }

    @Override
    protected void scale(State state, PoseStack pose) {
        pose.scale(SIZE, SIZE, SIZE);
    }

    @Override
    public void extractRenderState(Newt newt, State state, float partialTicks) {
        super.extractRenderState(newt, state, partialTicks);
        state.tail = newt.tail();
        state.isMending = newt.hasTail() && newt.getHealth() < newt.getMaxHealth();
    }

    /** What else shows on it. */
    static final class State extends BeastRenderState {
        /** How much of the tail there is, 0 to 1. */
        private float tail;
        private boolean isMending;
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

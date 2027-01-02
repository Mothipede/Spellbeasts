package dev.spellbeasts.client.beast.rimehare;

import dev.spellbeasts.beast.rimehare.Rimehare;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the Rimehare. */
final class RimehareRenderer extends PlainBeastRenderer<Rimehare> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(RimehareAnimations.ALL,
            new Gait(RimehareAnimations.WALK, 8, 0.5F),
            // It has no step lines, because it is all leaps. With these numbers it takes its 10 ticks at full speed.
            new Gait(RimehareAnimations.RUN, 20, 0.5F));

    RimehareRenderer(EntityRendererProvider.Context context) {
        super(context, RimehareModule.TYPE, new Model(context.bakeLayer(RimehareClientModule.LAYER)), 0.5F);
    }

    /** Trips before it lies there. */
    private static final class Model extends BeastModel<BeastRenderState> {
        private static final int TUMBLE_MILLIS = (int) (RimehareAnimations.TUMBLE.lengthInSeconds() * 1000);
        private final KeyframeAnimation tumble;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            tumble = RimehareAnimations.TUMBLE.bake(root);
        }

        @Override
        public void setupAnim(BeastRenderState state) {
            super.setupAnim(state);
            if (state.deathTime > 0) {
                return;
            }
            long millis = state.action.getTimeInMillis(state.ageInTicks);
            if (state.isOpen && millis < TUMBLE_MILLIS) {
                // Instead of lying there, which has been applied already.
                resetPose();
                tumble.apply(millis, 1);
            }
        }
    }
}

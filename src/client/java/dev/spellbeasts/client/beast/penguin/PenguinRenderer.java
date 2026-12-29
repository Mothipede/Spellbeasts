package dev.spellbeasts.client.beast.penguin;

import dev.spellbeasts.beast.penguin.Penguin;
import dev.spellbeasts.beast.penguin.PenguinModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the Spearbill. */
final class PenguinRenderer extends BeastRenderer<Penguin, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            PenguinAnimations.IDLE,
            new Gait(PenguinAnimations.WALK, 7, 0.55F),
            // It has no step lines, because it lies on its belly. With these numbers a stroke takes about 14 ticks.
            new Gait(PenguinAnimations.GLIDE, 32, 0.5F),
            PenguinAnimations.OPEN,
            PenguinAnimations.DEATH,
            Map.of("slide", PenguinAnimations.SLIDE, "plunge", PenguinAnimations.PLUNGE, "jabs", PenguinAnimations.JABS,
                    "slap", PenguinAnimations.SLAP, "rebound", PenguinAnimations.REBOUND, "rift", PenguinAnimations.RIFT,
                    "bray", PenguinAnimations.BRAY));

    PenguinRenderer(EntityRendererProvider.Context context) {
        super(context, PenguinModule.TYPE, new Model(context.bakeLayer(PenguinClientModule.LAYER)), 0.5F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }

    /** Spins over the ground before it lies there. */
    private static final class Model extends BeastModel<BeastRenderState> {
        private static final int SPIN_MILLIS = (int) (PenguinAnimations.SPIN.lengthInSeconds() * 1000);

        private final KeyframeAnimation spin;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "neck");
            spin = PenguinAnimations.SPIN.bake(root);
        }

        @Override
        public void setupAnim(BeastRenderState state) {
            super.setupAnim(state);
            long millis = state.action.getTimeInMillis(state.ageInTicks);
            if (state.deathTime == 0 && state.isOpen && millis < SPIN_MILLIS) {
                // Instead of lying there, which has been applied already.
                resetPose();
                spin.apply(millis, 1);
            }
        }
    }
}

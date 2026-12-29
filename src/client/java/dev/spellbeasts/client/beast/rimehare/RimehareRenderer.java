package dev.spellbeasts.client.beast.rimehare;

import dev.spellbeasts.beast.rimehare.Rimehare;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the Rimehare. */
final class RimehareRenderer extends BeastRenderer<Rimehare, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            RimehareAnimations.IDLE,
            new Gait(RimehareAnimations.WALK, 8, 0.5F),
            // It has no step lines, because it is all leaps. With these numbers it takes its 10 ticks at full speed.
            new Gait(RimehareAnimations.RUN, 20, 0.5F),
            RimehareAnimations.OPEN,
            RimehareAnimations.DEATH,
            Map.of("track", RimehareAnimations.TRACK, "kick", RimehareAnimations.KICK, "bloom", RimehareAnimations.BLOOM,
                    "leap", RimehareAnimations.LEAP, "bite", RimehareAnimations.BITE, "frenzy", RimehareAnimations.FRENZY,
                    "thorns", RimehareAnimations.THORNS),
            RimehareAnimations.EAT, RimehareAnimations.SLEEP);

    RimehareRenderer(EntityRendererProvider.Context context) {
        super(context, RimehareModule.TYPE, new Model(context.bakeLayer(RimehareClientModule.LAYER)), 0.5F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }

    /** Gallops while it races, and trips before it lies there. */
    private static final class Model extends BeastModel<BeastRenderState> {
        private static final int TUMBLE_MILLIS = (int) (RimehareAnimations.TUMBLE.lengthInSeconds() * 1000);
        /** The active part of the race, in ticks since it began to thump. */
        private static final int RACE_FROM = 24;
        private static final int RACE_TO = 74;

        private final KeyframeAnimation run;
        private final KeyframeAnimation tumble;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            run = RimehareAnimations.RUN.bake(root);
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
            } else if ("track".equals(state.attack) && millis >= RACE_FROM * 50 && millis < RACE_TO * 50) {
                run.apply(millis, 1);
            }
        }
    }
}

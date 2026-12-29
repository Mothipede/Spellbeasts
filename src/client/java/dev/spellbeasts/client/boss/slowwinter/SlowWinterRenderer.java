package dev.spellbeasts.client.boss.slowwinter;

import dev.spellbeasts.boss.slowwinter.SlowWinter;
import dev.spellbeasts.boss.slowwinter.SlowWinterModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts Slow Winter's shape, animations and textures together. While it is open, and when it dies, its coat of ice is gone. */
final class SlowWinterRenderer extends BeastRenderer<SlowWinter, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            SlowWinterAnimations.IDLE,
            new Gait(SlowWinterAnimations.WALK, 20, 0.6F),
            new Gait(SlowWinterAnimations.RUN, 22, 0.4F),
            SlowWinterAnimations.OPEN,
            SlowWinterAnimations.DEATH,
            Map.of("phase", SlowWinterAnimations.PHASE, "paw", SlowWinterAnimations.PAW, "other_paw", SlowWinterAnimations.OTHER_PAW,
                    "slide", SlowWinterAnimations.SLIDE, "rebound", SlowWinterAnimations.REBOUND, "breath", SlowWinterAnimations.BREATH,
                    "kerb", SlowWinterAnimations.KERB, "shake", SlowWinterAnimations.SHAKE));

    SlowWinterRenderer(EntityRendererProvider.Context context) {
        super(context, SlowWinterModule.TYPE.id(), SlowWinterModule.TYPE.attacks(),
                new BeastModel<>(context.bakeLayer(SlowWinterClientModule.LAYER), ANIMATIONS, "neck"), 1.1F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }

    @Override
    protected String skin(BeastRenderState state) {
        return isBare(state) ? "slow_winter_bare" : super.skin(state);
    }

    @Override
    protected String glow(BeastRenderState state) {
        return isBare(state) ? null : super.glow(state);
    }

    private static boolean isBare(BeastRenderState state) {
        return state.isOpen || state.deathTime > 0;
    }
}

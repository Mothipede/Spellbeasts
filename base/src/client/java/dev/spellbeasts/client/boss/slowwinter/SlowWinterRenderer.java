package dev.spellbeasts.client.boss.slowwinter;

import dev.spellbeasts.boss.slowwinter.SlowWinter;
import dev.spellbeasts.boss.slowwinter.SlowWinterModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts Slow Winter's shape, animations and textures together. While it is open, and when it dies, its coat of ice is gone. */
final class SlowWinterRenderer extends PlainBeastRenderer<SlowWinter> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(SlowWinterAnimations.ALL,
            new Gait(SlowWinterAnimations.WALK, 20, 0.6F),
            new Gait(SlowWinterAnimations.RUN, 22, 0.4F));

    SlowWinterRenderer(EntityRendererProvider.Context context) {
        super(context, SlowWinterModule.TYPE.id(), SlowWinterModule.TYPE.attacks(),
                new BeastModel<>(context.bakeLayer(SlowWinterClientModule.LAYER), ANIMATIONS, "neck"), 1.1F);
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

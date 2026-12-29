package dev.spellbeasts.client.beast.switchtail;

import dev.spellbeasts.beast.switchtail.Switchtail;
import dev.spellbeasts.beast.switchtail.SwitchtailModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the Switchtail's shape, animations and textures together. */
final class SwitchtailRenderer extends BeastRenderer<Switchtail, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            SwitchtailAnimations.IDLE,
            new Gait(SwitchtailAnimations.WALK, 9, 0.56F),
            // It has no step lines, because it skips. With these numbers it takes its 12 ticks at full speed.
            new Gait(SwitchtailAnimations.RUN, 25, 0.5F),
            SwitchtailAnimations.OPEN,
            SwitchtailAnimations.DEATH,
            Map.of("snare", SwitchtailAnimations.SNARE, "swap", SwitchtailAnimations.SWAP, "scratch", SwitchtailAnimations.SCRATCH,
                    "cage", SwitchtailAnimations.CAGE, "lash", SwitchtailAnimations.LASH, "juggle", SwitchtailAnimations.JUGGLE));

    SwitchtailRenderer(EntityRendererProvider.Context context) {
        super(context, SwitchtailModule.TYPE,
                new BeastModel<>(context.bakeLayer(SwitchtailClientModule.LAYER), ANIMATIONS, "head"), 0.4F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }
}

package dev.spellbeasts.client.beast.lavalizard;

import dev.spellbeasts.beast.lavalizard.LavaLizard;
import dev.spellbeasts.beast.lavalizard.LavaLizardModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the Slagmaw's shape, animations and textures together. */
final class LavaLizardRenderer extends BeastRenderer<LavaLizard, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            LavaLizardAnimations.IDLE,
            new Gait(LavaLizardAnimations.WALK, 9, 0.55F),
            null,
            LavaLizardAnimations.OPEN,
            LavaLizardAnimations.DEATH,
            Map.of("bite", LavaLizardAnimations.BITE, "tail", LavaLizardAnimations.TAIL, "spit", LavaLizardAnimations.SPIT,
                    "furnace", LavaLizardAnimations.FURNACE, "pounce", LavaLizardAnimations.POUNCE,
                    "eruption", LavaLizardAnimations.ERUPTION));

    LavaLizardRenderer(EntityRendererProvider.Context context) {
        super(context, LavaLizardModule.TYPE,
                new BeastModel<>(context.bakeLayer(LavaLizardClientModule.LAYER), ANIMATIONS, "neck"), 0.8F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }
}

package dev.spellbeasts.client.beast.quietone;

import dev.spellbeasts.beast.quietone.QuietOne;
import dev.spellbeasts.beast.quietone.QuietOneModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the shape, animations and textures of The Quiet One together. It never walks: its walk is a row of wing beats. */
final class QuietOneRenderer extends PlainBeastRenderer<QuietOne> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(QuietOneAnimations.ALL, new Gait(QuietOneAnimations.WALK, 46, 1));

    QuietOneRenderer(EntityRendererProvider.Context context) {
        super(context, QuietOneModule.TYPE, new BeastModel<>(context.bakeLayer(QuietOneClientModule.LAYER), ANIMATIONS, "head"), 1);
    }
}

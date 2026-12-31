package dev.spellbeasts.client.beast.bonevulture;

import dev.spellbeasts.beast.bonevulture.BoneVulture;
import dev.spellbeasts.beast.bonevulture.BoneVultureModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the Bone Vulture on foot and in flight. */
final class BoneVultureRenderer extends PlainBeastRenderer<BoneVulture> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(BoneVultureAnimations.ALL, new Gait(BoneVultureAnimations.WALK, 8, 0.6F));

    BoneVultureRenderer(EntityRendererProvider.Context context) {
        super(context, BoneVultureModule.TYPE, new BeastModel<>(context.bakeLayer(BoneVultureClientModule.LAYER), ANIMATIONS, "head"), 0.7F);
    }

    @Override
    protected float flight(BoneVulture bird, float partialTicks) {
        return bird.flight(partialTicks);
    }
}

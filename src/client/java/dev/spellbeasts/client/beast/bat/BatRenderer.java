package dev.spellbeasts.client.beast.bat;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.beast.bat.Bat;
import dev.spellbeasts.beast.bat.BatModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the Shriekwing. */
final class BatRenderer extends PlainBeastRenderer<Bat> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(BatAnimations.ALL, new Gait(BatAnimations.FLY, 26, 1));

    /** Its model is drawn a little small, or its wings wouldn't fit on one texture. */
    private static final float SIZE = 1.2F;

    BatRenderer(EntityRendererProvider.Context context) {
        super(context, BatModule.TYPE, new BeastModel<>(context.bakeLayer(BatClientModule.LAYER), ANIMATIONS, "head"), 0.7F);
    }

    @Override
    protected void scale(BeastRenderState state, PoseStack pose) {
        super.scale(state, pose);
        pose.scale(SIZE, SIZE, SIZE);
    }
}

package dev.spellbeasts.client.beast.bat;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.beast.bat.Bat;
import dev.spellbeasts.beast.bat.BatModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the Shriekwing. */
final class BatRenderer extends BeastRenderer<Bat, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            BatAnimations.IDLE,
            new Gait(BatAnimations.FLY, 26, 1),
            null,
            BatAnimations.OPEN,
            BatAnimations.DEATH,
            Map.of("shriek", BatAnimations.SHRIEK, "swoop", BatAnimations.SWOOP, "clap", BatAnimations.CLAP,
                    "echo", BatAnimations.ECHO, "drop", BatAnimations.DROP));

    /** Its model is drawn a little small, or its wings wouldn't fit on one texture. */
    private static final float SIZE = 1.2F;

    BatRenderer(EntityRendererProvider.Context context) {
        super(context, BatModule.TYPE, new BeastModel<>(context.bakeLayer(BatClientModule.LAYER), ANIMATIONS, "head"), 0.7F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }

    @Override
    protected void scale(BeastRenderState state, PoseStack pose) {
        super.scale(state, pose);
        pose.scale(SIZE, SIZE, SIZE);
    }
}

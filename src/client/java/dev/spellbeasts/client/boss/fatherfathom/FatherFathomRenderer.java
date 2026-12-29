package dev.spellbeasts.client.boss.fatherfathom;

import dev.spellbeasts.boss.fatherfathom.FatherFathom;
import dev.spellbeasts.boss.fatherfathom.FatherFathomModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts Father Fathom's shape, animations and textures together. */
final class FatherFathomRenderer extends BeastRenderer<FatherFathom, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            FatherFathomAnimations.IDLE,
            new Gait(FatherFathomAnimations.WALK, 24, 0.6F),
            null,
            FatherFathomAnimations.OPEN,
            FatherFathomAnimations.DEATH,
            Map.of("phase", FatherFathomAnimations.PHASE, "ink_jet", FatherFathomAnimations.INK_JET,
                    "sweep_left", FatherFathomAnimations.SWEEP_LEFT, "sweep_right", FatherFathomAnimations.SWEEP_RIGHT,
                    "shot", FatherFathomAnimations.SHOT, "grasp", FatherFathomAnimations.GRASP,
                    "crush", FatherFathomAnimations.CRUSH, "ink_rain", FatherFathomAnimations.INK_RAIN,
                    "drink", FatherFathomAnimations.DRINK, "flood", FatherFathomAnimations.FLOOD));

    FatherFathomRenderer(EntityRendererProvider.Context context) {
        // Nothing turns to look: head and mantle are one stiff body, and it always faces its target.
        super(context, FatherFathomModule.TYPE.id(), FatherFathomModule.TYPE.attacks(),
                new BeastModel<>(context.bakeLayer(FatherFathomClientModule.LAYER), ANIMATIONS, null), 1.6F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }
}

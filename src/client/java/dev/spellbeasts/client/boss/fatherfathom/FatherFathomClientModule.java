package dev.spellbeasts.client.boss.fatherfathom;

import dev.spellbeasts.boss.fatherfathom.FatherFathomModule;
import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows Father Fathom. */
public final class FatherFathomClientModule {
    private static final ModelLayerLocation LAYER = Shown.layer("father_fathom", FatherFathomShape::createLayer);
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(FatherFathomAnimations.ALL, new Gait(FatherFathomAnimations.WALK, 24, 0.6F));

    public static void register() {
        Shown.entity(FatherFathomModule.TYPE.entity(),
                // Nothing turns to look: head and mantle are one stiff body, and it always faces its target.
                context -> new PlainBeastRenderer<>(context, FatherFathomModule.TYPE.id(), FatherFathomModule.TYPE.attacks(),
                        new BeastModel<>(context.bakeLayer(LAYER), ANIMATIONS, null), 1.6F));
    }

    private FatherFathomClientModule() {
    }
}

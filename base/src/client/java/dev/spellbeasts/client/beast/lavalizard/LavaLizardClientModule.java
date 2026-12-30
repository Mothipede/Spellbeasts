package dev.spellbeasts.client.beast.lavalizard;

import dev.spellbeasts.beast.lavalizard.LavaLizardModule;
import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

/** Shows the Slagmaw and what it spits. */
public final class LavaLizardClientModule {
    private static final ModelLayerLocation LAYER = Shown.layer("lava_lizard", LavaLizardShape::createLayer);
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(LavaLizardAnimations.ALL, new Gait(LavaLizardAnimations.WALK, 9, 0.55F));
    /** A magma block lying on the ground is small, and this has to be seen coming. */
    private static final float GLOB_SCALE = 2.2F;

    public static void register() {
        Shown.entity(LavaLizardModule.TYPE.entity(),
                context -> new PlainBeastRenderer<>(context, LavaLizardModule.TYPE,
                        new BeastModel<>(context.bakeLayer(LAYER), ANIMATIONS, "neck"), 0.8F));
        Shown.entity(LavaLizardModule.GLOB,
                context -> new ThrownItemRenderer<>(context, GLOB_SCALE, true));
    }

    private LavaLizardClientModule() {
    }
}

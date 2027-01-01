package dev.spellbeasts.client.beast.hornsnail;

import dev.spellbeasts.beast.hornsnail.HornSnailModule;
import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Horn Snail. */
public final class HornSnailClientModule {
    private static final ModelLayerLocation LAYER = Shown.layer("horn_snail", HornSnailShape::createLayer);
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(HornSnailAnimations.ALL,
            new Gait(HornSnailAnimations.WALK, 10, 1));

    public static void register() {
        Shown.entity(HornSnailModule.TYPE.entity(), context -> new PlainBeastRenderer<>(context, HornSnailModule.TYPE,
                new BeastModel<>(context.bakeLayer(LAYER), ANIMATIONS, "head"), 0.6F));
    }

    private HornSnailClientModule() {
    }
}

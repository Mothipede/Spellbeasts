package dev.spellbeasts.client.beast.grudgegoat;

import dev.spellbeasts.beast.grudgegoat.GrudgeGoatModule;
import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Grudge Goat. */
public final class GrudgeGoatClientModule {
    private static final ModelLayerLocation LAYER = Shown.layer("grudge_goat", GrudgeGoatShape::createLayer);
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(GrudgeGoatAnimations.ALL,
            new Gait(GrudgeGoatAnimations.WALK, 9, 0.6F));

    public static void register() {
        Shown.entity(GrudgeGoatModule.TYPE.entity(), context -> new PlainBeastRenderer<>(context, GrudgeGoatModule.TYPE,
                new BeastModel<>(context.bakeLayer(LAYER), ANIMATIONS, "head"), 0.8F));
    }

    private GrudgeGoatClientModule() {
    }
}

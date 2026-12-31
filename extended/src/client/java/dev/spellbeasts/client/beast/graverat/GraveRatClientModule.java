package dev.spellbeasts.client.beast.graverat;

import dev.spellbeasts.beast.graverat.GraveRatModule;
import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Grave Rat. */
public final class GraveRatClientModule {
    private static final ModelLayerLocation LAYER = Shown.layer("grave_rat", GraveRatShape::createLayer);
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(GraveRatAnimations.ALL,
            new Gait(GraveRatAnimations.WALK, 8, 0.5F));

    public static void register() {
        Shown.entity(GraveRatModule.TYPE.entity(), context -> new PlainBeastRenderer<>(context, GraveRatModule.TYPE,
                new BeastModel<>(context.bakeLayer(LAYER), ANIMATIONS, "head"), 0.45F));
    }

    private GraveRatClientModule() {
    }
}

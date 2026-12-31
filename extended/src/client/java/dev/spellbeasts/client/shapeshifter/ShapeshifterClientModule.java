package dev.spellbeasts.client.shapeshifter;

import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.binder.KeymasterShape;
import dev.spellbeasts.shapeshifter.ShapeshifterModule;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the shapeshifters and the boss of the bosses. */
public final class ShapeshifterClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("shapeshifter", KeymasterShape::createLayer);

    public static void register() {
        Shown.entity(ShapeshifterModule.SHAPESHIFTER.entity(), context -> new ShapeshifterRenderer(context, ShapeshifterModule.SHAPESHIFTER));
        Shown.entity(ShapeshifterModule.FOUNDER.entity(), context -> new ShapeshifterRenderer(context, ShapeshifterModule.FOUNDER));
    }

    private ShapeshifterClientModule() {
    }
}

package dev.spellbeasts.client.beast.lureangler;

import dev.spellbeasts.beast.lureangler.LureAnglerModule;
import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Lure Angler. */
public final class LureAnglerClientModule {
    private static final ModelLayerLocation LAYER = Shown.layer("lure_angler", LureAnglerShape::createLayer);
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(LureAnglerAnimations.ALL,
            new Gait(LureAnglerAnimations.WALK, 16, 1));

    public static void register() {
        Shown.entity(LureAnglerModule.TYPE.entity(), context -> new PlainBeastRenderer<>(context, LureAnglerModule.TYPE,
                new BeastModel<>(context.bakeLayer(LAYER), ANIMATIONS, "face"), 0.4F));
    }

    private LureAnglerClientModule() {
    }
}

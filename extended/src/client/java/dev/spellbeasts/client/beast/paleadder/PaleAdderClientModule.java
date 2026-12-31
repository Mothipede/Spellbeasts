package dev.spellbeasts.client.beast.paleadder;

import dev.spellbeasts.beast.paleadder.PaleAdderModule;
import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Pale Adder. */
public final class PaleAdderClientModule {
    private static final ModelLayerLocation LAYER = Shown.layer("pale_adder", PaleAdderShape::createLayer);
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(PaleAdderAnimations.ALL,
            new Gait(PaleAdderAnimations.WALK, 22, 0.5F));

    public static void register() {
        Shown.entity(PaleAdderModule.TYPE.entity(), context -> new PlainBeastRenderer<>(context, PaleAdderModule.TYPE,
                new BeastModel<>(context.bakeLayer(LAYER), ANIMATIONS, "head"), 0.8F));
    }

    private PaleAdderClientModule() {
    }
}

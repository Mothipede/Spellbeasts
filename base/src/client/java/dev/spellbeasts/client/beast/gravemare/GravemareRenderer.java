package dev.spellbeasts.client.beast.gravemare;

import dev.spellbeasts.beast.gravemare.Gravemare;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.PlainBeastRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.jspecify.annotations.Nullable;

/** Draws the Gravemare. Its fire flares up for each attack: the animations make it grow, and a hotter picture of it shows. */
final class GravemareRenderer extends PlainBeastRenderer<Gravemare> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(GravemareAnimations.ALL,
            new Gait(GravemareAnimations.WALK, 15, 0.62F),
            new Gait(GravemareAnimations.RUN, 17, 0.27F));

    GravemareRenderer(EntityRendererProvider.Context context) {
        super(context, GravemareModule.TYPE, new BeastModel<>(context.bakeLayer(GravemareClientModule.LAYER), ANIMATIONS, "head"), 0.7F);
    }

    @Override
    protected @Nullable String flare(BeastRenderState state) {
        return state.attack == null || state.isOpen ? null : "flare";
    }
}

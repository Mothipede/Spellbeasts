package dev.spellbeasts.client.beast.gravemare;

import dev.spellbeasts.beast.gravemare.Gravemare;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Draws the Gravemare. */
final class GravemareRenderer extends BeastRenderer<Gravemare, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            GravemareAnimations.IDLE,
            new Gait(GravemareAnimations.WALK, 15, 0.62F),
            new Gait(GravemareAnimations.RUN, 17, 0.27F),
            GravemareAnimations.OPEN,
            GravemareAnimations.DEATH,
            Map.of("pass", GravemareAnimations.PASS, "rear", GravemareAnimations.REAR, "hind_kick", GravemareAnimations.HIND_KICK,
                    "buck_left", GravemareAnimations.BUCK_LEFT, "buck_right", GravemareAnimations.BUCK_RIGHT,
                    "triple_stamp", GravemareAnimations.TRIPLE_STAMP, "grave_fire", GravemareAnimations.GRAVE_FIRE),
            GravemareAnimations.EAT, null);

    GravemareRenderer(EntityRendererProvider.Context context) {
        super(context, GravemareModule.TYPE, new BeastModel<>(context.bakeLayer(GravemareClientModule.LAYER), ANIMATIONS, "head"), 0.7F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }
}

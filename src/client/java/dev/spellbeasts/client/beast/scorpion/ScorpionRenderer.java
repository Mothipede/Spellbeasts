package dev.spellbeasts.client.beast.scorpion;

import dev.spellbeasts.beast.scorpion.Scorpion;
import dev.spellbeasts.beast.scorpion.ScorpionModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the Scorpion's shape, animations and textures together. */
final class ScorpionRenderer extends BeastRenderer<Scorpion, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            ScorpionAnimations.IDLE,
            new Gait(ScorpionAnimations.WALK, 9, 0.5F),
            null,
            ScorpionAnimations.OPEN,
            ScorpionAnimations.DEATH,
            Map.of("snip", ScorpionAnimations.SNIP, "sting", ScorpionAnimations.STING, "burrow", ScorpionAnimations.BURROW,
                    "erupt", ScorpionAnimations.ERUPT, "twin_sting", ScorpionAnimations.TWIN_STING, "venom", ScorpionAnimations.VENOM,
                    "whirl", ScorpionAnimations.WHIRL));

    ScorpionRenderer(EntityRendererProvider.Context context) {
        super(context, ScorpionModule.TYPE,
                new BeastModel<>(context.bakeLayer(ScorpionClientModule.LAYER), ANIMATIONS, "body"), 0.9F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }
}

package dev.spellbeasts.client.beast.scorpion;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.scorpion.Scorpion;
import dev.spellbeasts.beast.scorpion.ScorpionModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import dev.spellbeasts.client.beast.FlareLayer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;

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

    /** How much venom shows while it does nothing. */
    private static final double AT_REST = 0.45;

    ScorpionRenderer(EntityRendererProvider.Context context) {
        super(context, ScorpionModule.TYPE,
                new BeastModel<>(context.bakeLayer(ScorpionClientModule.LAYER), ANIMATIONS, "body"), 0.9F);
        addLayer(new FlareLayer<>(this, ScorpionRenderer::venomTexture, ScorpionRenderer::venom));
    }

    private static Identifier venomTexture(BeastRenderState state) {
        return Spellbeasts.id("textures/entity/scorpion/scorpion" + (state.isRare ? "_rare" : "") + (state.isSecond ? "_b" : "") + "_venom.png");
    }

    /**
     * How full its tail is of venom, 0 to 1. It fills up before a stab, which is a warning, and is empty after it, which is the
     * time to hit back. The ticks are those of the animations.
     */
    private static double venom(BeastRenderState state) {
        if (state.isOpen) {
            return 0;
        }
        double now = FlareLayer.ticks(state);
        return switch (state.attack) {
            case "snip" -> AT_REST + 0.3 * FlareLayer.ramp(now, 12, 30);
            case "sting" -> pumped(now, 15, 17, 26) + AT_REST * FlareLayer.ramp(now, 34, 45);
            // The first tail empties, and the second is still full.
            case "twin_sting" -> now < 21 ? Math.max(pumped(now, 12, 16, 21), 0.4 * FlareLayer.ramp(now, 12, 16))
                    : 0.4 + 0.6 * FlareLayer.ramp(now, 20, 24) - FlareLayer.ramp(now, 26, 34) + AT_REST * FlareLayer.ramp(now, 40, 52);
            case "venom" -> pumped(now, 19, 20, 30) + AT_REST * FlareLayer.ramp(now, 36, 46);
            // All that is seen of it under the ground.
            case "burrow" -> AT_REST + (1 - AT_REST) * FlareLayer.ramp(now, 6, 16);
            case null, default -> AT_REST;
        };
    }

    /** Filled up at one tick, held until the next, and empty at the last. */
    private static double pumped(double now, double full, double lands, double empty) {
        return now < lands ? AT_REST + (1 - AT_REST) * FlareLayer.ramp(now, 0, full) : FlareLayer.ramp(now, empty, lands);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }
}

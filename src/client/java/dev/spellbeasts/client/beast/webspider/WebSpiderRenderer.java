package dev.spellbeasts.client.beast.webspider;

import dev.spellbeasts.beast.webspider.WebSpider;
import dev.spellbeasts.beast.webspider.WebSpiderModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the Shroudspinner's shape, animations and textures together. */
final class WebSpiderRenderer extends BeastRenderer<WebSpider, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            WebSpiderAnimations.IDLE,
            new Gait(WebSpiderAnimations.WALK, 14, 0.55F),
            null,
            WebSpiderAnimations.OPEN,
            WebSpiderAnimations.DEATH,
            Map.of("bite", WebSpiderAnimations.BITE, "pounce", WebSpiderAnimations.POUNCE, "snare", WebSpiderAnimations.SNARE,
                    "web", WebSpiderAnimations.WEB, "flurry", WebSpiderAnimations.FLURRY, "net", WebSpiderAnimations.NET,
                    "brood", WebSpiderAnimations.BROOD));

    WebSpiderRenderer(EntityRendererProvider.Context context) {
        super(context, WebSpiderModule.TYPE,
                new BeastModel<>(context.bakeLayer(WebSpiderClientModule.LAYER), ANIMATIONS, "head"), 1);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }
}

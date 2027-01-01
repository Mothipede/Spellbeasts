package dev.spellbeasts.client.beast.webspider;

import dev.spellbeasts.beast.webspider.WebSpiderModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Spindlespider and its silk. */
public final class WebSpiderClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("web_spider", WebSpiderShape::createLayer);
    static final ModelLayerLocation SILK_LAYER = Shown.layer("spider_silk", SpiderSilkShape::createLayer);

    public static void register() {
        Shown.entity(WebSpiderModule.TYPE.entity(), WebSpiderRenderer::new);
        Shown.entity(WebSpiderModule.THREAD_ENTITY, SilkThreadRenderer::new);
        Shown.entity(WebSpiderModule.WEB_ENTITY, SilkWebRenderer::new);
    }

    private WebSpiderClientModule() {
    }
}

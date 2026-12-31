package dev.spellbeasts.client.beast.thousandshard;

import dev.spellbeasts.beast.thousandshard.ThousandshardModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.NoopRenderer;

/** Shows Thousandshard and its crystals in the ground. */
public final class ThousandshardClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("thousandshard", ThousandshardShape::createLayer);
    static final ModelLayerLocation SHARD_LAYER = Shown.layer("standing_shard", StandingShardShape::createLayer);

    public static void register() {
        Shown.entity(ThousandshardModule.TYPE.entity(), ThousandshardRenderer::new);
        Shown.entity(ThousandshardModule.SHARD, StandingShardRenderer::new);
        // It is drawn with the rest of the body.
        Shown.entity(ThousandshardModule.TAIL, NoopRenderer::new);
    }

    private ThousandshardClientModule() {
    }
}

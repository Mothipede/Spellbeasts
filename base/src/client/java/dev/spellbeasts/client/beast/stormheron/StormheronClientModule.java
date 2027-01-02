package dev.spellbeasts.client.beast.stormheron;

import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.boss.longthunder.LongThunderShape;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.MeshTransformer;

/** Shows the Storm Heron. */
public final class StormheronClientModule {
    /** It has the shape of the first Storm Heron, which is a little larger. */
    static final float SCALE = 0.95F;
    static final ModelLayerLocation LAYER = Shown.layer("stormheron",
            () -> LongThunderShape.createLayer().apply(MeshTransformer.scaling(SCALE)));

    public static void register() {
        Shown.entity(StormheronModule.TYPE.entity(), StormheronRenderer::new);
    }

    private StormheronClientModule() {
    }
}

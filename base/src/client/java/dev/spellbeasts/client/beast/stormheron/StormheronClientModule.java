package dev.spellbeasts.client.beast.stormheron;

import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.boss.longthunder.LongThunderShape;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.MeshTransformer;

/** Shows the Stormheron. */
public final class StormheronClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("stormheron", StormheronShape::createLayer);

    /** A rare one has the shape of the first Stormheron, which is much larger. */
    static final float RARE_SCALE = 0.7F;
    static final ModelLayerLocation RARE = Shown.layer("stormheron", "rare",
            () -> LongThunderShape.createLayer().apply(MeshTransformer.scaling(RARE_SCALE)));

    public static void register() {
        Shown.entity(StormheronModule.TYPE.entity(), StormheronRenderer::new);
    }

    private StormheronClientModule() {
    }
}

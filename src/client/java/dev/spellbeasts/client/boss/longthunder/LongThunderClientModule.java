package dev.spellbeasts.client.boss.longthunder;

import dev.spellbeasts.boss.longthunder.LongThunderModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows Long Thunder and its ball lightning. */
public final class LongThunderClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("long_thunder", LongThunderShape::createLayer);

    public static void register() {
        Shown.entity(LongThunderModule.TYPE.entity(), LongThunderRenderer::new);
        Shown.entity(LongThunderModule.BALL, BallLightningRenderer::new);
    }

    private LongThunderClientModule() {
    }
}

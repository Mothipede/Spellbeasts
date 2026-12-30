package dev.spellbeasts.client.boss.slowwinter;

import dev.spellbeasts.boss.slowwinter.SlowWinterModule;
import dev.spellbeasts.client.Shown;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows Slow Winter and the ice it raises. */
public final class SlowWinterClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("slow_winter", SlowWinterShape::createLayer);

    public static void register() {
        Shown.entity(SlowWinterModule.TYPE.entity(), SlowWinterRenderer::new);
        Shown.entity(SlowWinterModule.KERB, IceKerbRenderer::new);
    }

    private SlowWinterClientModule() {
    }
}

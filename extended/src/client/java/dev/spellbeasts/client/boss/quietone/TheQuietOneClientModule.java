package dev.spellbeasts.client.boss.quietone;

import dev.spellbeasts.boss.quietone.TheQuietOneModule;
import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.beast.hushmoth.Silence;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Shows the Quiet One and its false moths, and silences its room. */
public final class TheQuietOneClientModule {
    static final ModelLayerLocation LAYER = Shown.layer("the_quiet_one", TheQuietOneShape::createLayer);

    public static void register() {
        Shown.entity(TheQuietOneModule.TYPE.entity(), TheQuietOneRenderer::new);
        Shown.entity(TheQuietOneModule.FALSE_MOTH, FalseMothRenderer::new);
        Silence.add(new QuietRoom());
    }

    private TheQuietOneClientModule() {
    }
}

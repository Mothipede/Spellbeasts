package dev.spellbeasts.client.lightning;

import dev.spellbeasts.client.Shown;
import dev.spellbeasts.client.beast.GroundMarkRenderer;
import dev.spellbeasts.lightning.LightningModule;
import net.minecraft.client.renderer.entity.LightningBoltRenderer;

/** Shows the bolts and the rings that warn of them. */
public final class LightningClientModule {
    public static void register() {
        Shown.entity(LightningModule.BOLT, LightningBoltRenderer::new);
        Shown.entity(LightningModule.MARK, GroundMarkRenderer::new);
    }

    private LightningClientModule() {
    }
}

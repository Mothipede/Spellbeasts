package dev.spellbeasts.client.lightning;

import dev.spellbeasts.lightning.LightningModule;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.LightningBoltRenderer;

/** Shows the bolts and the rings that warn of them. */
public final class LightningClientModule {
    public static void register() {
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, LightningModule.BOLT, LightningBoltRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, LightningModule.RING, BoltRingRenderer::new);
    }

    private LightningClientModule() {
    }
}
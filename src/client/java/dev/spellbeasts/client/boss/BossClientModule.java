package dev.spellbeasts.client.boss;

import dev.spellbeasts.boss.BossModule;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows the marks on the floor that all bosses share. */
public final class BossClientModule {
    public static void register() {
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BossModule.LINE, FloorLineRenderer::new);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BossModule.RING, FloorRingRenderer::new);
    }

    private BossClientModule() {
    }
}
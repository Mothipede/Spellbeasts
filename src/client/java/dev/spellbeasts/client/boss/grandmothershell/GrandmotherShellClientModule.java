package dev.spellbeasts.client.boss.grandmothershell;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.grandmothershell.GrandmotherShellModule;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Shows Grandmother Shell. */
public final class GrandmotherShellClientModule {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Spellbeasts.id("grandmother_shell"), "main");

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, GrandmotherShellShape::createLayer);
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, GrandmotherShellModule.TYPE.entity(), GrandmotherShellRenderer::new);
    }

    private GrandmotherShellClientModule() {
    }
}

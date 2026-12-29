package dev.spellbeasts.client;

import dev.spellbeasts.beast.ThrownChainedBook;
import dev.spellbeasts.beast.Tracks;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleType;

/** Where the client half of the mod starts. */
public final class SpellbeastsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BeastTooltips.register();
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ThrownChainedBook.TYPE, ThrownItemRenderer::new);
        for (ParticleType<ColorParticleOption> type : List.of(Tracks.PAWPRINT, Tracks.NICKED_PAWPRINT)) {
            ParticleProviderRegistry.getInstance().register(type, sprites ->
                    (print, level, x, y, z, aheadX, aheadY, aheadZ, random) ->
                            new PawprintParticle(level, x, y, z, aheadX, aheadZ, print, sprites.get(random)));
        }
        ClientModules.registerAll();
    }
}

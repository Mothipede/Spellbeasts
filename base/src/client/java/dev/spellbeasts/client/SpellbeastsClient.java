package dev.spellbeasts.client;

import dev.spellbeasts.map.Pawprints;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;

/** Where the client half of the mod starts. */
public final class SpellbeastsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ParticleProviderRegistry.getInstance().register(Pawprints.PAWPRINT, sprites ->
                (print, level, x, y, z, aheadX, aheadY, aheadZ, random) ->
                        new PawprintParticle(level, x, y, z, aheadX, aheadZ, print, sprites.get(random)));
        ClientModules.registerAll();
    }
}

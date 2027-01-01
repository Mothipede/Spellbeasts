package dev.spellbeasts.client;

import dev.spellbeasts.map.Pawprints;
import dev.spellbeasts.map.TrailRunes;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;

/** Where the client half of the mod starts. */
public final class SpellbeastsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ParticleProviderRegistry.getInstance().register(Pawprints.PAWPRINT, sprites ->
                (print, level, x, y, z, aheadX, aheadY, aheadZ, random) ->
                        new PawprintParticle(level, x, y, z, aheadX, aheadZ, print, sprites.get(random)));
        ParticleProviderRegistry.getInstance().register(Pawprints.RUNE, sprites ->
                (rune, level, x, y, z, aheadX, danger, aheadZ, random) ->
                        new RuneParticle(level, x, y, z, 0.07F, 0, rune, sprites.get(random)));
        ParticleProviderRegistry.getInstance().register(TrailRunes.RUNE, sprites ->
                (rune, level, x, y, z, aheadX, danger, aheadZ, random) ->
                        new RuneParticle(level, x, y, z, 0.17F, danger, rune, sprites.get(random)));
        SoundLayers.register();
        ClientModules.registerAll();
    }
}

package dev.spellbeasts.client;

import dev.spellbeasts.map.Pawprints;
import dev.spellbeasts.map.TrailRunes;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;

/** Where the client half of the mod starts. */
public final class SpellbeastsClient implements ClientModInitializer {
    /** Of the enchanting table's alphabet. */
    private static final int LETTERS = 26;

    @Override
    public void onInitializeClient() {
        ParticleProviderRegistry.getInstance().register(Pawprints.PAWPRINT, sprites ->
                (print, level, x, y, z, aheadX, slope, aheadZ, random) ->
                        new TrailMarkParticle(level, x, y, z, aheadX, slope, aheadZ, 0.38F, print, sprites.get(random)));
        ParticleProviderRegistry.getInstance().register(Pawprints.RUNE, sprites ->
                (rune, level, x, y, z, aheadX, danger, aheadZ, random) ->
                        new RuneParticle(level, x, y, z, 0.07F, danger, rune, sprites.get(random)));
        ParticleProviderRegistry.getInstance().register(TrailRunes.RUNE, sprites ->
                (rune, level, x, y, z, aheadX, slope, aheadZ, random) ->
                        // Always the same letter at the same place, although the server sends a new one every second.
                        new TrailMarkParticle(level, x, y, z, aheadX, slope, aheadZ, 0.5F, rune, sprites.get(letterAt(x, z), LETTERS)));
        SoundLayers.register();
        ClientModules.registerAll();
    }

    private static int letterAt(double x, double z) {
        return Math.floorMod(Double.hashCode(Math.floor(x * 10) * 31 + Math.floor(z * 10)) * 0x9E3779B9 >>> 7, LETTERS);
    }
}

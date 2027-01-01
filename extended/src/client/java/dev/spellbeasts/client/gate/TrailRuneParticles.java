package dev.spellbeasts.client.gate;

import dev.spellbeasts.client.TrailMarkParticle;
import dev.spellbeasts.map.TrailRunes;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;

/** The red letters on the ground that lead to a ruin. */
public final class TrailRuneParticles {
    /** Of the enchanting table's alphabet. */
    private static final int LETTERS = 26;

    public static void register() {
        ParticleProviderRegistry.getInstance().register(TrailRunes.RUNE, sprites ->
                (rune, level, x, y, z, aheadX, slope, aheadZ, random) ->
                        // Always the same letter at the same place, although the server sends a new one every second.
                        new TrailMarkParticle(level, x, y, z, aheadX, slope, aheadZ, 0.5F, rune, sprites.get(letterAt(x, z), LETTERS)));
    }

    private static int letterAt(double x, double z) {
        return Math.floorMod(Double.hashCode(Math.floor(x * 10) * 31 + Math.floor(z * 10)) * 0x9E3779B9 >>> 7, LETTERS);
    }

    private TrailRuneParticles() {
    }
}

package dev.spellbeasts.util;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Particles that tell a player where danger is, or when to strike. They come with every Particles setting: "Minimal" hides
 * all ordinary ones, and nobody can dodge what they can't see. Particles that only look good don't belong here.
 */
public final class WarningParticles {

    /** Server: the numbers mean the same as in {@link ServerLevel#sendParticles}. */
    public static void send(ServerLevel level, ParticleOptions particle, double x, double y, double z, int count,
                            double spreadX, double spreadY, double spreadZ, double speed) {
        level.sendParticles(particle, true, false, x, y, z, count, spreadX, spreadY, spreadZ, speed);
    }

    /** Client: the numbers mean the same as in {@link Level#addParticle}. */
    public static void add(Level level, ParticleOptions particle, double x, double y, double z,
                           double speedX, double speedY, double speedZ) {
        level.addParticle(particle, true, true, x, y, z, speedX, speedY, speedZ);
    }

    private WarningParticles() {
    }
}

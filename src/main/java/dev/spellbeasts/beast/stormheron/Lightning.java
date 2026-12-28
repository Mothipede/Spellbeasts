package dev.spellbeasts.beast.stormheron;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Lightning to look at and listen to. It touches nothing; whoever calls it does the damage. */
final class Lightning {
    private static final int MOST_SPARKS = 40;

    /** A bolt from the sky with its crack, heard about 50 blocks away. Vanilla thunder would be heard everywhere. */
    static void strike(ServerLevel level, Vec3 at) {
        Bolt bolt = new Bolt(level);
        bolt.snapTo(at);
        level.addFreshEntity(bolt);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.2, at.z, 20, 0.7, 0.2, 0.7, 0.15);
        level.playSound(null, at.x, at.y, at.z, StormheronModule.BOLT_SOUND, SoundSource.HOSTILE, 3, 1);
    }

    /** A crooked line of sparks from one point to another. */
    static void arc(ServerLevel level, Vec3 from, Vec3 to) {
        int sparks = Math.clamp((int) (from.distanceTo(to) * 4), 3, MOST_SPARKS);
        for (int i = 0; i <= sparks; i++) {
            Vec3 at = from.lerp(to, i / (double) sparks).offsetRandom(level.getRandom(), 0.25F);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    /**
     * A vanilla bolt for the client, which draws it. On the server it does nothing at all: even a "visual only" vanilla
     * bolt scrapes the rust off copper and sets off lightning rods.
     */
    private static final class Bolt extends LightningBolt {
        private static final int LIFE = 10;

        private Bolt(Level level) {
            super(EntityTypes.LIGHTNING_BOLT, level);
            setSilent(true);
        }

        @Override
        public void tick() {
            if (tickCount > LIFE) {
                discard();
            }
        }
    }

    private Lightning() {
    }
}
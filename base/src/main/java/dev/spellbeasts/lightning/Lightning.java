package dev.spellbeasts.lightning;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Lightning to look at and listen to. It touches nothing; whoever calls it does the damage, with {@link #damage}. */
public final class Lightning {
    private static final int SPARKS_PER_BLOCK = 2;
    private static final int MOST_SPARKS = 24;

    /** A bolt from the sky with the sounds of the vanilla one, but heard only about 50 blocks away and not everywhere. */
    public static void strike(ServerLevel level, Vec3 at) {
        Bolt bolt = new Bolt(LightningModule.BOLT, level);
        bolt.snapTo(at);
        level.addFreshEntity(bolt);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.2, at.z, 20, 0.7, 0.2, 0.7, 0.15);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 3, 0.8F + level.getRandom().nextFloat() * 0.2F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 2, 0.5F + level.getRandom().nextFloat() * 0.2F);
    }

    /** A crooked line of sparks from one point to another. */
    public static void arc(ServerLevel level, Vec3 from, Vec3 to) {
        int sparks = Math.clamp((int) (from.distanceTo(to) * SPARKS_PER_BLOCK), 3, MOST_SPARKS);
        for (int i = 0; i <= sparks; i++) {
            Vec3 at = from.lerp(to, i / (double) sparks).offsetRandom(level.getRandom(), 0.25F);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    /**
     * What lightning does to whoever it touches. It touches the victim, not its owner far away: so it isn't a blow that a
     * shield can stop or armour can answer. Hurt the victim before the bolt is discarded.
     *
     * @param bolt  the entity that touches the victim
     * @param owner whose lightning it is, for the death message
     */
    public static DamageSource damage(Entity bolt, @Nullable Entity owner) {
        return new DamageSource(
                bolt.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(LightningModule.BOLT_DAMAGE), bolt, owner);
    }

    /**
     * Drawn like a vanilla bolt, but it does nothing at all: even a "visual only" vanilla bolt scrapes the rust off copper
     * and sets off lightning rods. On the client it doesn't flicker or light up the whole sky, because several can fall
     * in a second.
     */
    public static final class Bolt extends LightningBolt {
        private static final int LIFE = 10;

        Bolt(EntityType<? extends Bolt> type, Level level) {
            super(type, level);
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

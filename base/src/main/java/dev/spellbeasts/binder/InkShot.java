package dev.spellbeasts.binder;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** The Scribe's ink. Anyone can hit it back at him, like a ghast's fireball, because it is in the tag for that. */
public final class InkShot extends BinderShot {
    private static final int SCRIBE_OPEN = 80;

    public InkShot(EntityType<? extends InkShot> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            level().addParticle(ParticleTypes.SQUID_INK, getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, 0, 0);
        }
    }

    @Override
    protected void hitBack(ServerLevel level, DamageSource source, LivingEntity victim) {
        if (victim instanceof Scribe scribe) {
            scribe.open(SCRIBE_OPEN);
        }
        victim.hurtServer(level, source, Scribe.INK_SHOT.damage());
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel level) {
            playSound(BinderSounds.INK_SPLASH, 1, 1);
            level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY(0.5), getZ(), 12, 0.2, 0.2, 0.2, 0.08);
        }
    }
}

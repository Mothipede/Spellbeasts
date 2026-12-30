package dev.spellbeasts.binder;

import dev.spellbeasts.beast.Attack;
import java.util.List;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Something a Binder has thrown. It flies straight and at one speed until it hits something or has flown far enough. */
public abstract class BinderShot extends AbstractHurtingProjectile {
    /** The attack it belongs to. Only the server knows it, and shots are never saved. */
    private @Nullable Attack attack;
    private int ticksLeft;

    protected BinderShot(EntityType<? extends BinderShot> type, Level level) {
        super(type, level);
        accelerationPower = 0;
    }

    /** Sends it on its way. It flies as far as the attack reaches. */
    final void shoot(Binder thrower, Attack attack, Vec3 from, Vec3 velocity) {
        this.attack = attack;
        setOwner(thrower);
        setPos(from);
        setDeltaMovement(velocity);
        startFlight();
        thrower.level().addFreshEntity(this);
    }

    private void startFlight() {
        ticksLeft = (int) (attack.reach() / Math.max(getDeltaMovement().length(), 0.1));
        // The game makes every target wider while a shot is 2 to 8 ticks old. A shot as slow as these can be inside the wider
        // target from one tick to the next, and then it flies through. So its age stays below zero for the whole way.
        tickCount = -ticksLeft;
    }

    @Override
    public void tick() {
        if (level().isClientSide()) {
            super.tick();
            return;
        }
        Entity inside = whoWalkedIntoIt();
        if (inside != null) {
            hitTargetOrDeflectSelf(new EntityHitResult(inside));
            return;
        }
        super.tick();
        if (ticksLeft-- <= 0) {
            endFlight();
        }
    }

    /** The game only finds those the shot flies into. This finds someone who has run into it since the last tick. */
    private @Nullable Entity whoWalkedIntoIt() {
        List<Entity> inside = level().getEntities(this, getBoundingBox(), entity -> entity != getOwner()
                && entity.getBoundingBox().contains(position()) && canHitEntity(entity));
        return inside.isEmpty() ? null : inside.getFirst();
    }

    /** It has hit something or has flown far enough. */
    protected void endFlight() {
        discard();
    }

    /** Binders don't hit each other, and shots that fly side by side don't stop each other. */
    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !(entity instanceof BinderShot) && !(getOwner() instanceof Binder && entity instanceof Binder);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (level() instanceof ServerLevel level && hit.getEntity() instanceof LivingEntity victim) {
            DamageSource source = damageSources().mobProjectile(this, getOwner() instanceof LivingEntity thrower ? thrower : null);
            if (getOwner() instanceof Binder binder) {
                binder.strikeWithShot(source, victim, attack);
            } else {
                hitBack(level, source, victim);
            }
        }
    }

    /** It hits someone after a player has knocked it back. */
    protected void hitBack(ServerLevel level, DamageSource source, LivingEntity victim) {
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!level().isClientSide()) {
            endFlight();
        }
    }

    /** Knocked back, it keeps flying at one speed, and may fly the whole way again. */
    @Override
    protected void onDeflection(boolean byAttack) {
        super.onDeflection(byAttack);
        accelerationPower = 0;
        startFlight();
    }

    @Override
    protected float getInertia() {
        return 1;
    }

    @Override
    protected float getLiquidInertia() {
        return 1;
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Override
    protected @Nullable ParticleOptions getTrailParticle() {
        return null;
    }
}

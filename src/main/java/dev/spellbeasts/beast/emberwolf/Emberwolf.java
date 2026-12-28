package dev.spellbeasts.beast.emberwolf;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Circles its prey, leaps at it from a distance and snaps when it is close. */
public final class Emberwolf extends BeastEntity {
    static final Attack LUNGE = new Attack("lunge", 14, 8, 18, 6, 5);
    static final Attack SNAP = new Attack("snap", 12, 3, 10, 2, 2.5F);

    private static final double CIRCLE = 6;
    /** A lunge that hits a shield bounces off and leaves it open for this long. */
    private static final int BOUNCE = 30;

    public Emberwolf(EntityType<? extends Emberwolf> type, Level level) {
        super(type, level);
    }

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (distance < SNAP.reach()) {
            return SNAP;
        }
        return distance < LUNGE.reach() + 1 && hasLineOfSight(target) ? LUNGE : null;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == LUNGE && attack.isActive(tick)) {
            if (tick == attack.windUp()) {
                // A small hop, so that it clears a step on the way.
                setDeltaMovement(getDeltaMovement().add(0, 0.25, 0));
            }
            dash(0.8);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.4))) {
                if (strike(victim, attack)) {
                    victim.igniteForSeconds(3);
                }
            }
        } else if (attack == SNAP && attack.isActive(tick)) {
            strikeInFront(attack, 90);
        }
    }

    @Override
    protected void blockedByItem(LivingEntity defender, DamageSource source, float damage, boolean fullyBlocked) {
        super.blockedByItem(defender, source, damage, fullyBlocked);
        if (currentAttack() == LUNGE) {
            setDeltaMovement(aim().scale(-0.4).add(0, 0.2, 0));
            open(BOUNCE);
        }
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (tickCount % 10 != 0) {
            return;
        }
        // The next point on a circle around the target, always the same way round for this wolf.
        Vec3 out = position().subtract(target.position()).multiply(1, 0, 1).normalize();
        Vec3 next = target.position().add(out.yRot(getId() % 2 == 0 ? 0.7F : -0.7F).scale(CIRCLE));
        getNavigation().moveTo(next.x, next.y, next.z, 1);
    }
}

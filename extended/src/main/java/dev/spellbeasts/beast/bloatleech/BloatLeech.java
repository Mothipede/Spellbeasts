package dev.spellbeasts.beast.bloatleech;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BackRider;
import dev.spellbeasts.beast.spit.Spit;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A leech as long as a dog. It jumps on people's backs and drinks until it is full, and what it drinks heals it.
 * Now and then it swells up until blood bursts out of it on all sides.
 *
 * <p><b>Its trick is to be crushed.</b> Whoever jumps back against a wall squeezes it, and whoever burns gets rid of it as well, as with
 * any leech.
 */
public final class BloatLeech extends BackRider {
    static final Attack LATCH = new Attack("latch", 16, 8, 20, 0.3F, 4);
    /** Drops its whole front on whoever is close. */
    static final Attack SLAM = new Attack("slam", 18, 4, 24, 2.4F, 10);
    /** On somebody's back. */
    static final Attack DRINK = new Attack("drink", 20, 120, 0, 0, 2);
    static final Attack BURST = new Attack("burst", 24, 4, 20, 9, 10);

    private static final double LEAP_SPEED = 0.85;
    private static final double LEAPS_FROM = 2;
    private static final double LEAPS_WITHIN = 7;
    private static final double LEAP_UP = 0.32;
    private static final int DROPS = 10;
    private static final double BURST_SPEED = 0.5;
    /** Blocks above its feet that the drops fly. */
    private static final double BURST_HEIGHT = 0.6;
    private static final double BURSTS_WITHIN = 7;

    private static final int GULP_EVERY = 20;
    /** What a gulp gives back to it, as a share of all its health. */
    private static final float GULP_HEALS = 0.05F;
    /** Too short for the jump that brought it here to count as an escape. */
    private static final int FIRM_GRIP = 5;
    private static final int CRUSHED = 80;
    private static final int SHIELDED = 30;
    private static final int REST_AFTER_DRINK = 60;

    public BloatLeech(EntityType<? extends BloatLeech> type, Level level) {
        super(type, level);
    }

    // On somebody's back

    @Override
    protected Attack hold() {
        return DRINK;
    }

    /** Upright, with its belly against their back and its mouth at their neck. */
    @Override
    public Vec3 placeOn(LivingEntity host, Vec3 hostPos, float hostYaw) {
        return hostPos.add(Vec3.directionFromRotation(0, hostYaw).scale(-host.getBbWidth() / 2 + 0.12))
                .add(0, Math.max(0, host.getBbHeight() - 1.4), 0);
    }

    @Override
    protected boolean isShakenOff(LivingEntity host) {
        return host.horizontalCollision && !host.onGround() || host.isOnFire();
    }

    private void tickDrink(ServerLevel level, int tick) {
        LivingEntity host = tickHold(level, tick, FIRM_GRIP, CRUSHED);
        if (host != null && tick >= DRINK.windUp() && tick % GULP_EVERY == 0) {
            nextStrike();
            // Not with its body's centre, which can be in the wall that the host leans on.
            strike(host, DRINK, strikeSource());
        } else if (host == null && isOpen()) {
            playSound(BloatLeechModule.SQUASHED, 1.3F, 1);
        }
    }

    // Fighting

    /** It jumps at whoever has a free back, drops its front on whoever stands before it, and bursts when it has a crowd round it. */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        boolean canLatch = canHold(target) && onGround();
        return choose()
                .add(distance - getBbWidth() / 2 < SLAM.reach(), SLAM, isCrowded() ? 5 : 3)
                .add(distance < BURSTS_WITHIN && hasRested(BURST, 100), BURST, isCrowded() || isAtItsBack(target) ? 6 : 2)
                .add(canLatch && distance > LEAPS_FROM && distance < LEAPS_WITHIN, LATCH, 5)
                .pick();
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == LATCH ? AIM_LOCK + distance / LEAP_SPEED : attack == BURST ? 0 : AIM_LOCK;
    }

    @Override
    protected int restAfter(Attack attack) {
        return attack == DRINK ? REST_AFTER_DRINK : super.restAfter(attack);
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == DRINK) {
            tickDrink(level, tick);
        } else if (attack == LATCH) {
            tickLatch(level, tick);
        } else if (attack == BURST) {
            tickBurst(level, tick);
        } else {
            tickSlam(level, tick);
        }
    }

    private void tickLatch(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(BloatLeechModule.SQUIRM, 1.2F, 0.8F);
        } else if (tick == LATCH.windUp()) {
            playSound(BloatLeechModule.LEAP, 1.2F, 1);
            setDeltaMovement(getDeltaMovement().add(0, LEAP_UP, 0));
        }
        if (!LATCH.isActive(tick)) {
            return;
        }
        dash(LEAP_SPEED);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(LATCH.reach()))) {
            strike(victim, LATCH);
            if (currentAttack() != LATCH) {
                return;
            }
        }
    }

    /** One drop flies straight at its target, and the others leave gaps that grow with the distance. */
    private void tickBurst(ServerLevel level, int tick) {
        if (tick == 0 || tick == 8 || tick == 16) {
            playSound(BloatLeechModule.SQUIRM, 1.1F, 0.8F + tick * 0.03F);
        } else if (tick == BURST.windUp()) {
            playSound(BloatLeechModule.BURST, 1.4F, 1);
            for (int i = 0; i < DROPS; i++) {
                Spit.send(level, this, Spit.Kind.BLOOD, position().add(0, BURST_HEIGHT, 0), aim().yRot(i * Mth.TWO_PI / DROPS),
                        BURST_SPEED, BURST.reach(), (victim, source) -> strike(victim, BURST, source));
            }
        }
    }

    private void tickSlam(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(BloatLeechModule.SQUIRM, 1.2F, 1);
        } else if (tick == SLAM.windUp()) {
            playSound(BloatLeechModule.SLAM, 1.2F, 1);
        }
        if (SLAM.isActive(tick)) {
            strikeInFront(SLAM, 60);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == DRINK) {
            playSound(BloatLeechModule.GULP, 1, 1);
            heal(getMaxHealth() * GULP_HEALS);
            if (level() instanceof ServerLevel level) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
                        victim.getX(), victim.getEyeY() - 0.2, victim.getZ(), 6, 0.15, 0.1, 0.15, 0.02);
            }
        } else if (attack == LATCH && victim.isAlive() && canHold(victim)) {
            playSound(BloatLeechModule.GULP, 1.2F, 0.8F);
            holdOnTo(victim);
            if (victim instanceof ServerPlayer player) {
                player.sendOverlayMessage(Component.translatable("spellbeasts.bloat_leech.on_your_back"));
            }
        }
    }

    @Override
    protected void blockedByItem(LivingEntity defender, DamageSource source, float damage, boolean fullyBlocked) {
        super.blockedByItem(defender, source, damage, fullyBlocked);
        if (currentAttack() == LATCH) {
            setDeltaMovement(aim().scale(-0.4).add(0, 0.2, 0));
            openByChance(SHIELDED);
        }
    }

    /** Nobody can catch it: all it has to give is its curse. */
    @Override
    public boolean holdsPower() {
        return false;
    }
}

package dev.spellbeasts.beast.graverat;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A big mangy rat with three tails that have grown into one knot. It runs at people with its teeth in front, and swings the knot at
 * whoever crowds it.
 *
 * <p><b>Its trick is its own teeth.</b> It can't turn once it runs. Whoever steps aside in front of a wall lets it bite into the wall, and
 * there it is stuck.
 */
public final class GraveRat extends BeastEntity {
    static final Attack GNAW = new Attack("gnaw", 16, 14, 22, 0.3F, 13);
    static final Attack NIP = new Attack("nip", 12, 4, 12, 1.8F, 8);
    /** The knot, all the way round. */
    static final Attack FLAIL = new Attack("flail", 14, 6, 18, 2.4F, 11);

    private static final double GNAWS_FROM = 3;
    private static final double GNAWS_WITHIN = 10;
    private static final double RUN_SPEED = 0.7;
    private static final int DEEPEST_DROP = 3;
    /** It comes this much nearer with each bite. */
    private static final double NIP_STEP = 0.3;
    private static final int STUCK = 80;
    private static final int SHIELDED = 30;

    public GraveRat(EntityType<? extends GraveRat> type, Level level) {
        super(type, level);
    }

    /** It nips at whoever is close, swings its tails when that isn't enough, and runs at whoever is farther away. */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        double beside = distance - getBbWidth() / 2;
        return choose()
                .add(beside < NIP.reach() && !isAtItsBack(target), NIP, 4)
                .add(beside < FLAIL.reach(), FLAIL, isCrowded() || isAtItsBack(target) ? 7 : 1.5)
                .add(distance > GNAWS_FROM && distance < GNAWS_WITHIN, GNAW, isKeptAway() ? 7 : 5)
                .pick();
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == GNAW ? AIM_LOCK + distance / RUN_SPEED : attack == NIP ? AIM_LOCK : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == GNAW) {
            tickGnaw(level, tick);
        } else if (attack == NIP) {
            if (tick == NIP.windUp()) {
                playSound(GraveRatModule.BITE, 1, 1.1F);
            }
            if (NIP.isActive(tick)) {
                dash(NIP_STEP);
                strikeInFront(NIP, 80);
            }
        } else {
            if (tick == FLAIL.windUp()) {
                playSound(GraveRatModule.WHIP, 1.2F, 1);
            }
            if (FLAIL.isActive(tick)) {
                strikeAround(position(), FLAIL.reach() + getBbWidth() / 2, FLAIL);
            }
        }
    }

    /** Straight ahead with its mouth open, until something is between its teeth. */
    private void tickGnaw(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(GraveRatModule.SQUEAL, 1.3F, 0.8F);
        } else if (tick == GNAW.windUp()) {
            playSound(GraveRatModule.SCURRY, 1.2F, 1);
        }
        if (!GNAW.isActive(tick)) {
            return;
        }
        if (horizontalCollision && tick > GNAW.windUp() + 1) {
            bitesWall(level);
            return;
        }
        if (isEdgeAhead(RUN_SPEED, 1, DEEPEST_DROP)) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            endEarly();
            return;
        }
        dash(RUN_SPEED);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(GNAW.reach(), 0.2, GNAW.reach()))) {
            strike(victim, GNAW);
        }
    }

    private void bitesWall(ServerLevel level) {
        Vec3 teeth = position().add(aim().scale(getBbWidth() / 2 + 0.3)).add(0, 0.4, 0);
        BlockState wall = level.getBlockState(BlockPos.containing(teeth));
        if (!wall.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, wall), teeth.x, teeth.y, teeth.z, 20, 0.2, 0.2, 0.2, 0.1);
        }
        setDeltaMovement(0, getDeltaMovement().y, 0);
        playSound(GraveRatModule.STUCK, 1.4F, 1);
        if (!open(STUCK)) {
            // It was open a moment ago, and gets out at once this time.
            endEarly();
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == GNAW) {
            playSound(GraveRatModule.BITE, 1.2F, 0.8F);
            setDeltaMovement(0, getDeltaMovement().y, 0);
            endEarly();
        } else if (attack == FLAIL) {
            toss(victim, victim.position().subtract(position()), 0.6);
        }
    }

    @Override
    protected void blockedByItem(LivingEntity defender, DamageSource source, float damage, boolean fullyBlocked) {
        super.blockedByItem(defender, source, damage, fullyBlocked);
        if (currentAttack() == GNAW) {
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

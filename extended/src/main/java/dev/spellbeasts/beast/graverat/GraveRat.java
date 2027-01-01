package dev.spellbeasts.beast.graverat;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A big mangy rat with three tails that have grown into one knot. It runs at people with its teeth in front, up to three times in a row.
 * Its own attack is the knot: it comes undone, the three tails come down in three lanes, and then they snap together again.
 *
 * <p><b>Its trick is its own teeth.</b> It can't turn once it runs. Whoever steps aside in front of a wall lets it bite into the wall, and
 * there it is stuck.
 */
public final class GraveRat extends BeastEntity {
    /** Three runs, or fewer if one of them gets somebody. Between two of them it turns round. */
    static final Attack GNAW = new Attack("gnaw", 16, 57, 22, 0.3F, 10);
    static final Attack NIP = new Attack("nip", 12, 4, 12, 1.8F, 8);
    /** With its back to its target. */
    static final Attack KNOT = new Attack("knot", 18, 18, 20, 3.6F, 13);

    private static final double GNAWS_FROM = 3;
    private static final double GNAWS_WITHIN = 10;
    private static final double RUN_SPEED = 0.7;
    private static final int DEEPEST_DROP = 3;
    /** Ticks. */
    private static final int RUNS_FOR = 11;
    private static final int TURNS_FOR = 12;
    private static final int RUN_AND_TURN = RUNS_FOR + TURNS_FOR;

    /** Degrees between two of its tails as they come down, and how wide each of them hits. */
    private static final float BETWEEN_TAILS = 42;
    private static final float TAIL_WIDTH = 20;
    /** So many ticks each blow of the tails lasts, and so long after the first one they snap together. */
    private static final int LASHES_FOR = 3;
    private static final int SNAPS_AFTER = 14;
    private static final double KNOTS_WITHIN = 3.4;

    /** It comes this much nearer with each bite. */
    private static final double NIP_STEP = 0.3;
    private static final int STUCK = 80;
    private static final int SHIELDED = 30;

    public GraveRat(EntityType<? extends GraveRat> type, Level level) {
        super(type, level);
    }

    /** It nips at whoever is close, unties its tails when that isn't enough, and runs at whoever is farther away. */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        double beside = distance - getBbWidth() / 2;
        return choose()
                .add(beside < NIP.reach() && !isAtItsBack(target), NIP, 4)
                .add(beside < KNOTS_WITHIN, KNOT, isCrowded() || isAtItsBack(target) ? 7 : 2)
                .add(distance > GNAWS_FROM && distance < GNAWS_WITHIN, GNAW, isKeptAway() ? 7 : 5)
                .pick();
    }

    @Override
    protected float facing(Attack attack) {
        return attack == KNOT ? 180 : 0;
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
            tickKnot(level, tick);
        }
    }

    /** Three lanes with room between them, and then everything between the outer two. */
    private void tickKnot(ServerLevel level, int tick) {
        int ticks = tick - KNOT.windUp();
        if (tick == 0) {
            playSound(GraveRatModule.SQUEAL, 1.1F, 1.2F);
        } else if (ticks == 0 || ticks == SNAPS_AFTER) {
            playSound(GraveRatModule.WHIP, 1.3F, ticks == 0 ? 1 : 0.8F);
        }
        if (ticks < 0 && tick >= KNOT.windUp() - AIM_LOCK || ticks == 0) {
            for (int tail = -1; tail <= 1; tail++) {
                showLane(level, lane(tail), ticks == 0);
            }
        }
        if (ticks >= 0 && ticks < LASHES_FOR) {
            for (int tail = -1; tail <= 1; tail++) {
                strikeToward(lane(tail), KNOT, TAIL_WIDTH);
            }
        } else if (ticks >= SNAPS_AFTER && KNOT.isActive(tick)) {
            strikeInFront(KNOT, 2 * BETWEEN_TAILS + TAIL_WIDTH);
        }
    }

    /** Where one of its tails comes down: -1, 0 or 1. */
    private Vec3 lane(int tail) {
        return aim().yRot(tail * BETWEEN_TAILS * Mth.DEG_TO_RAD);
    }

    private void showLane(ServerLevel level, Vec3 lane, boolean isHit) {
        BlockState ground = getBlockStateOn();
        if (ground.isAir()) {
            return;
        }
        for (double far = 1; far <= KNOT.reach(); far += 0.6) {
            Vec3 at = position().add(lane.scale(far));
            WarningParticles.send(level, new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.1, at.z, isHit ? 5 : 1, 0.1, 0.05, 0.1, 0.05);
        }
    }

    /** Straight ahead with its mouth open, until something is between its teeth. If it finds nobody, it turns round and runs again. */
    private void tickGnaw(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(GraveRatModule.SQUEAL, 1.3F, 0.8F);
        } else if (tick == GNAW.windUp()) {
            playSound(GraveRatModule.SCURRY, 1.2F, 1);
        }
        if (!GNAW.isActive(tick)) {
            return;
        }
        int ofThisRun = (tick - GNAW.windUp()) % RUN_AND_TURN;
        if (ofThisRun >= RUNS_FOR) {
            turnForNextRun(ofThisRun - RUNS_FOR);
            return;
        }
        if (ofThisRun == 0 && tick > GNAW.windUp()) {
            playSound(GraveRatModule.SCURRY, 1.2F, 1.1F);
        }
        if (horizontalCollision && ofThisRun > 1) {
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

    /** Its aim is fixed as long before each run as before the first. */
    private void turnForNextRun(int tick) {
        setDeltaMovement(getDeltaMovement().multiply(0.4, 1, 0.4));
        LivingEntity target = getTarget();
        if (tick == 0) {
            playSound(GraveRatModule.SQUEAL, 1.1F, 1);
        }
        if (target != null && tick < TURNS_FOR - AIM_LOCK) {
            turnAim(aimedPlace(GNAW, target), 40);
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
        } else if (attack == KNOT) {
            toss(victim, aim(), 0.7);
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

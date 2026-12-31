package dev.spellbeasts.beast.paleadder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.curse.DeathCurse;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A viper as long as three people. It strikes farther than one thinks, and whoever it bites heals badly from then on.
 *
 * <p><b>Its trick is its own reach.</b> A strike that finds nobody leaves it stretched out with its head flat on the ground. Whoever
 * jumps on the head then pins it down.
 */
public final class PaleAdder extends BeastEntity {
    static final Attack STRIKE = new Attack("strike", 16, 5, 30, 3.2F, 12);
    /** All the way round with its tail, close over the ground. */
    static final Attack SWEEP = new Attack("sweep", 14, 6, 16, 2.6F, 9);
    /** Shoots along the ground at whoever keeps away. */
    static final Attack DART = new Attack("dart", 18, 14, 22, 0.4F, 11);

    private static final double DARTS_FROM = 4.5;
    private static final double DARTS_WITHIN = 11;
    private static final double DART_SPEED = 0.75;
    private static final int DEEPEST_DROP = 3;
    /** Whoever is this high above the ground has jumped over its tail. */
    private static final double TAIL_HEIGHT = 0.45;

    /** From its middle to its head while it lies stretched out, and how near one has to land, in blocks. */
    private static final double TO_HEAD = 2.7;
    private static final double HEAD_SIZE = 0.8;
    private static final double HEAD_HEIGHT = 1.5;
    private static final int PINNED = 80;

    /** Whether its last strike has found somebody. */
    private boolean hasBitten;

    public PaleAdder(EntityType<? extends PaleAdder> type, Level level) {
        super(type, level);
    }

    /** It strikes at whoever is in front of it, sweeps away whoever crowds it, and darts after whoever keeps away. */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        double beside = distance - getBbWidth() / 2;
        // Who is just running past is less worth its best attack.
        boolean willBeNear = position().distanceTo(ahead(target, STRIKE.windUp())) < STRIKE.reach() + 1;
        return choose()
                .add(beside < STRIKE.reach(), STRIKE, willBeNear ? 5 : 3)
                .add(beside < SWEEP.reach(), SWEEP, isCrowded() || isAtItsBack(target) ? 7 : 1.5)
                .add(distance > DARTS_FROM && distance < DARTS_WITHIN, DART, isKeptAway() ? 6 : 3)
                .pick();
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == STRIKE ? AIM_LOCK + 1 : attack == DART ? AIM_LOCK + distance / DART_SPEED : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == STRIKE) {
            tickStrike(level, tick);
        } else if (attack == SWEEP) {
            tickSweep(level, tick);
        } else {
            tickDart(level, tick);
        }
    }

    /** Draws back, and is stretched out straight a moment later. If it has missed, its head lies there for a while. */
    private void tickStrike(ServerLevel level, int tick) {
        if (tick == 0) {
            hasBitten = false;
            playSound(PaleAdderModule.HISS, 1.2F, 1);
        } else if (tick == STRIKE.windUp()) {
            playSound(PaleAdderModule.STRIKE, 1.2F, 1);
        }
        if (STRIKE.isActive(tick)) {
            strikeInFront(STRIKE, 50);
        } else if (tick >= STRIKE.windUp() + STRIKE.active() && !hasBitten && isHeadJumpedOn(level)) {
            playSound(PaleAdderModule.PINNED, 1.3F, 1);
            open(PINNED);
        }
    }

    /** Whether a player is just coming down on its head. */
    private boolean isHeadJumpedOn(ServerLevel level) {
        Vec3 head = position().add(aim().scale(TO_HEAD * getScale()));
        AABB above = new AABB(head.x, head.y, head.z, head.x, head.y + HEAD_HEIGHT, head.z).inflate(HEAD_SIZE, 0, HEAD_SIZE);
        return !level.getEntitiesOfClass(Player.class, above,
                player -> !player.isSpectator() && !player.onGround() && player.fallDistance > 0).isEmpty();
    }

    private void tickSweep(ServerLevel level, int tick) {
        if (tick == SWEEP.windUp()) {
            playSound(PaleAdderModule.SWEEP, 1.2F, 1);
        }
        if (SWEEP.isActive(tick)) {
            double reach = SWEEP.reach() + getBbWidth() / 2;
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SWEEP.reach(), 0, SWEEP.reach()),
                    victim -> victim.getY() < getY() + TAIL_HEIGHT && victim.position().subtract(position()).horizontalDistance() < reach)) {
                strike(victim, SWEEP);
            }
        }
    }

    private void tickDart(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(PaleAdderModule.HISS, 1.2F, 0.8F);
        } else if (tick == DART.windUp()) {
            playSound(PaleAdderModule.SLITHER, 1.2F, 1);
        }
        if (!DART.isActive(tick)) {
            return;
        }
        if (horizontalCollision && tick > DART.windUp() + 1 || isEdgeAhead(DART_SPEED, 1, DEEPEST_DROP)) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            endEarly();
            return;
        }
        dash(DART_SPEED);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(DART.reach(), 0.2, DART.reach()))) {
            strike(victim, DART);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == STRIKE) {
            hasBitten = true;
            playSound(PaleAdderModule.BITE, 1, 1);
            if (victim instanceof ServerPlayer player) {
                DeathCurse.curse(player, beastType());
            }
        } else if (attack == SWEEP) {
            toss(victim, victim.position().subtract(position()), 0.6);
        }
    }

    /** Nobody can catch it: all it has to give is its curse. */
    @Override
    public boolean holdsPower() {
        return false;
    }
}

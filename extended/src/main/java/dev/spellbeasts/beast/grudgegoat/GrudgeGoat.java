package dev.spellbeasts.beast.grudgegoat;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.curse.DeathCurse;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * An old billy goat that rams, and rises on its hind legs to bring its horns down. Whoever its ram hits has numb hands from then on.
 *
 * <p><b>Its trick is its own fright.</b> It rises to scare people away. Whoever runs straight at it then scares it so much that it
 * goes stiff and falls over, as fainting goats do.
 */
public final class GrudgeGoat extends BeastEntity {
    static final Attack RAM = new Attack("ram", 18, 12, 24, 0.8F, 14);
    static final Attack REAR = new Attack("rear", 20, 4, 20, 2.4F, 17);
    /** With both hind hooves, at whoever stands behind it. */
    static final Attack KICK = new Attack("kick", 12, 3, 14, 2.2F, 9);

    private static final double RAM_SPEED = 0.7;
    private static final double RAMS_FROM = 2.5;
    private static final double RAMS_WITHIN = 11;
    private static final double RAM_THROW = 1.1;
    /** The deepest drop it runs down, in blocks. It is a goat. */
    private static final int DEEPEST_LEAP = 4;
    /** Farther than its horns reach, because it rises to scare people as much as to hit them. */
    private static final double REARS_WITHIN = 5;
    /** Blocks a tick that it comes forward as its horns come down. */
    private static final double REAR_STEP = 0.45;

    /** From this tick of {@link #REAR} on it stands high enough to fall over. */
    private static final int FRIGHTENED_FROM = 5;
    private static final double FRIGHTENED_WITHIN = 4.5;
    /** Blocks a tick that somebody has to come nearer. A sprint is 0.28, a walk 0.22. */
    private static final double RUSH = 0.15;
    private static final int STIFF = 80;

    /** How far away its target was in the last tick. */
    private double lastDistance;

    public GrudgeGoat(EntityType<? extends GrudgeGoat> type, Level level) {
        super(type, level);
    }

    /** It rams whoever keeps away, rises in front of whoever comes near, and kicks whoever gets behind it. */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        boolean isBehind = isAtItsBack(target) && distance < KICK.reach() + getBbWidth() / 2;
        return choose()
                .add(isBehind, KICK, 5)
                .add(!isBehind && distance < REARS_WITHIN, REAR, isCrowded() ? 5 : 3)
                .add(!isBehind && distance > RAMS_FROM && distance < RAMS_WITHIN, RAM, isKeptAway() ? 6 : 3)
                .pick();
    }

    @Override
    protected float facing(Attack attack) {
        return attack == KICK ? 180 : 0;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == RAM ? AIM_LOCK + distance / RAM_SPEED : attack == REAR ? AIM_LOCK : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == RAM) {
            tickRam(level, tick);
        } else if (attack == REAR) {
            tickRear(level, tick);
        } else if (attack.isActive(tick)) {
            if (tick == attack.windUp()) {
                playSound(GrudgeGoatModule.KICK, 1, 1);
            }
            strikeInFront(attack, 80);
        }
    }

    /** Paws the ground with its head down, and runs in a straight line until it hits something. */
    private void tickRam(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(GrudgeGoatModule.HUFF, 1.2F, 1);
        } else if (tick == 5 || tick == 12) {
            dust(level, 8);
            playSound(GrudgeGoatModule.PAW, 1, 1);
        }
        if (!RAM.isActive(tick)) {
            return;
        }
        boolean isStopped = horizontalCollision && tick > RAM.windUp() + 1;
        if (isStopped) {
            playSound(GrudgeGoatModule.IMPACT, 1.3F, 1);
        }
        if (isStopped || isEdgeAhead(RAM_SPEED, 1, DEEPEST_LEAP)) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            endEarly();
            return;
        }
        dash(RAM_SPEED);
        strikeInFront(RAM, 100);
    }

    /** Rises, and comes down horns first. While it stands on two legs it can be frightened. */
    private void tickRear(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        double distance = target == null ? Double.MAX_VALUE : distanceTo(target);
        if (tick == 0) {
            playSound(GrudgeGoatModule.BLEAT, 1.5F, 0.8F);
        } else if (tick >= FRIGHTENED_FROM && tick < REAR.windUp() && target instanceof Player player && player.isSprinting()
                && distance < FRIGHTENED_WITHIN && lastDistance - distance > RUSH) {
            playSound(GrudgeGoatModule.FAINT, 1.5F, 1);
            open(STIFF);
            return;
        }
        lastDistance = distance;
        if (REAR.isActive(tick)) {
            if (tick == REAR.windUp()) {
                playSound(GrudgeGoatModule.SLAM, 1.3F, 1);
                dust(level, 30);
            }
            if (!isEdgeAhead(REAR_STEP, 1, DEEPEST_LEAP)) {
                dash(REAR_STEP);
            }
            strikeInFront(REAR, 90);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == RAM) {
            playSound(GrudgeGoatModule.IMPACT, 1.3F, 1);
            toss(victim, aim(), RAM_THROW);
            if (victim instanceof ServerPlayer player) {
                DeathCurse.curse(player, beastType());
            }
        }
    }

    /** What its hooves throw up. */
    private void dust(ServerLevel level, int pieces) {
        BlockState ground = getBlockStateOn();
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), pieces, 0.6, 0.1, 0.6, 0.1);
        }
    }

    /** Nobody can catch it: all it has to give is its curse. */
    @Override
    public boolean holdsPower() {
        return false;
    }
}

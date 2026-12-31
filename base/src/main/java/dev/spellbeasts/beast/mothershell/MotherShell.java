package dev.spellbeasts.beast.mothershell;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.GroundMark;
import dev.spellbeasts.beast.SpellBoss;
import dev.spellbeasts.boss.FloorLine;
import dev.spellbeasts.boss.FloorRing;
import dev.spellbeasts.boss.MarkLook;
import dev.spellbeasts.boss.Show;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Grandmother Shell, the spell boss of the forests, the jungles and the dry lands: the first of the Anvilbacks. Hardly anything
 * gets through her shell. But when her charge hits nobody, her tusks get stuck in the ground, and she kneels. Whoever jumps up
 * then and strikes down into the crack on her back breaks her open.
 */
public final class MotherShell extends SpellBoss {
    static final Attack PLOUGH = new Attack("plough", 28, 30, 24, 14, 12);
    static final Attack STAMP = new Attack("stamp", 30, 20, 24, 10, 10);
    static final Attack SWEEP = new Attack("sweep", 18, 6, 16, 4.4F, 9);
    static final Attack TAIL = new Attack("tail", 18, 6, 18, 4.6F, 9);
    static final Attack STONES = new Attack("stones", 24, 40, 16, 16, 7);
    /** Draws everything in, and then shakes off whoever stands round her. */
    static final Attack BUCK = new Attack("buck", 24, 6, 20, 4.2F, 9);
    /** Not a blow: what comes after a {@link #PLOUGH} that has hit nobody. */
    static final Attack STUCK = new Attack("stuck", 80, 0, 16, 0, 0);

    static final int CRACKED_FOR = 100;

    private static final double PLOUGH_SPEED = 0.5;
    private static final float PLOUGH_WIDTH = 1.5F;
    private static final int STEP_EVERY = 5;
    /** Between two of the slabs of earth that her tusks throw up on both sides. */
    private static final int SLAB_EVERY = 3;

    // Stamp: two waves and a third one when she is weak, or rows of standing stones
    private static final int WAVE_EVERY = 11;
    private static final int ROWS = 5;
    private static final int ROWS_WARN = 15;
    private static final double ROW = 13;
    private static final float ROW_WIDTH = 1.1F;

    // Stones
    private static final int STONE_COUNT = 5;
    private static final int STONE_EVERY = 8;
    private static final int STONE_FLIES = 20;
    private static final float STONE_RADIUS = 1.9F;

    // Buck
    private static final double OUTER = 6;
    private static final int OUTER_AFTER = 8;

    // Sweep and tail
    private static final double SWING_RUNS = 7;
    private static final int BUCK_PAUSE = 7 * 20;
    private static final double CLOSE = 4;

    /** How much of a blow gets through the shell. From in front it lands on her head. */
    private static final float SHELL = 0.45F;
    /** Cosine of 60 degrees. */
    private static final double FRONT = 0.5;

    private @Nullable FloorLine lane;
    private boolean raisesRows;
    /** Where the stones hang that she is about to throw. */
    private final List<Vec3> stones = new ArrayList<>();
    private boolean hasHit;
    private boolean isSecondStamp;
    private boolean wasOpen;

    MotherShell(EntityType<? extends MotherShell> entityType, Level level) {
        super(entityType, level);
    }

    // The shell and its crack

    /** Whether this blow comes down from above into the crack, while she can't lift her head. */
    private boolean goesIntoTheCrack(DamageSource source) {
        return currentAttack() == STUCK && attackTicks() < STUCK.windUp() && source.isDirect()
                && source.getEntity() instanceof LivingEntity attacker && !attacker.onGround() && attacker.fallDistance > 0;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (goesIntoTheCrack(source) && open(CRACKED_FOR)) {
            // Otherwise a blow from just before would swallow this one.
            damageCooldownTime = 0;
            playSound(MotherShellModule.CRACK, 2, 1);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SHROOMLIGHT.defaultBlockState()), getX(), getY(0.8), getZ(), 40, 0.5, 0.2, 0.5, 0.2);
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    protected float damageTaken(DamageSource source, float amount) {
        boolean isShielded = !isOpen() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && (shownAttack() == BUCK || !comesFromTheFront(source));
        if (isShielded && source.getEntity() != null) {
            playSound(MotherShellModule.CLANG, 1, 1);
        }
        return super.damageTaken(source, amount) * (isShielded ? SHELL : 1);
    }

    private boolean comesFromTheFront(DamageSource source) {
        // An arrow may be anywhere round her when it hits, so what counts is where it came from.
        Vec3 from = source.getDirectEntity() instanceof Projectile arrow && arrow.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4 ? arrow.getDeltaMovement().reverse()
                : source.getSourcePosition() != null ? source.getSourcePosition().subtract(position()) : Vec3.ZERO;
        return from.multiply(1, 0, 1).normalize().dot(Vec3.directionFromRotation(0, yBodyRot)) >= FRONT;
    }

    // Choosing

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        boolean isSeen = hasLineOfSight(target);
        boolean isBehind = isAtItsBack(target);
        isSecondStamp = false;
        return choose()
                .add(isBehind && distance < CLOSE + 1, TAIL, 10)
                .add(!isBehind && distance < CLOSE, SWEEP, 5)
                .add(distance < CLOSE && hasRested(BUCK, BUCK_PAUSE), BUCK, isCrowded() ? 12 : 5)
                .add(distance < STAMP.reach() - 3, STAMP, 3)
                .add(isSeen && distance > CLOSE && distance < STONES.reach(), STONES, 4)
                .add(isSeen && !isBehind && distance > 3 && distance < PLOUGH.reach(), PLOUGH, isKeptAway() ? 12 : 7)
                .pick();
    }

    @Override
    protected int restAfter(Attack attack) {
        return attack == STUCK ? 6 : isWeak() ? 14 : attack == SWEEP || attack == TAIL ? 18 : 28;
    }

    /** The tail aims by itself, at whoever is behind her. */
    @Override
    protected float turnSpeed() {
        return currentAttack() == TAIL || currentAttack() == BUCK || currentAttack() == STUCK ? 0 : 8;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        if (attack == PLOUGH) {
            return AIM_LOCK + distance / PLOUGH_SPEED / 2;
        }
        return attack == STONES ? STONE_FLIES * 0.6 : 0;
    }

    // Attacking

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == PLOUGH) {
            tickPlough(level, tick);
        } else if (attack == STUCK) {
            tickStuck(level, tick);
        } else if (attack == STAMP) {
            tickStamp(level, tick);
        } else if (attack == STONES) {
            tickStones(level, tick);
        } else if (attack == BUCK) {
            if (tick == 0) {
                playSound(MotherShellModule.SHAKE, 1.5F, 1);
                FloorRing.draw(this, MarkLook.IRON, position(), (float) OUTER, BUCK.windUp() + OUTER_AFTER);
            } else if (tick == BUCK.windUp()) {
                playSound(MotherShellModule.HEAVE, 2, 1);
                throwUpGround(level, position(), 60, 1.6);
                stand(position(), 3.2, 10, 2.4, false);
                Vec3 middle = position();
                later(OUTER_AFTER, () -> {
                    playSound(MotherShellModule.CRASH, 2, 1);
                    stand(middle, OUTER, 16, 3.4, true);
                });
            }
            if (BUCK.isActive(tick)) {
                strikeInFront(BUCK, 360);
            }
        } else {
            if (tick == 0) {
                playSound(MotherShellModule.VOICE, 1.5F, 1);
            } else if (tick == attack.windUp()) {
                playSound(MotherShellModule.SWING, 2, 1);
                // The ground goes with it. Whoever got out of its reach still has to jump.
                wave(position(), yawOf(attack == TAIL ? aim().scale(-1) : aim().yRot(-Mth.PI / 4)), 65, SWING_RUNS, 10, attack).appear();
            }
            if (attack.isActive(tick)) {
                // Her head comes from her right and ends in front of her, so her left is safe.
                strikeToward(attack == TAIL ? aim().scale(-1) : aim().yRot(-Mth.PI / 4), attack, 130);
            }
        }
    }

    private void tickPlough(ServerLevel level, int tick) {
        if (tick == 0) {
            hasHit = false;
            playSound(MotherShellModule.VOICE, 2, 1);
        } else if (tick == PLOUGH.windUp() - AIM_LOCK) {
            lane = FloorLine.draw(this, MarkLook.IRON, position(), wayTo(position(), aim(), PLOUGH.reach() + 1), PLOUGH_WIDTH, AIM_LOCK + PLOUGH.active());
        }
        int run = tick - PLOUGH.windUp();
        if (run < 0) {
            return;
        }
        boolean isStopped = run > 1 && horizontalCollision || isEdgeAhead(PLOUGH_SPEED, 1, 3);
        if (PLOUGH.isActive(tick) && !isStopped) {
            dash(PLOUGH_SPEED);
            if (run % STEP_EVERY == 0) {
                playSound(MotherShellModule.PLOUGHS, 2, 1);
            }
            throwUpGround(level, position().add(aim().scale(2)), 12, 0.8);
            if (run % SLAB_EVERY == 0) {
                for (int side = -1; side <= 1; side += 2) {
                    Vec3 out = aim().yRot(side * Mth.HALF_PI);
                    spike(position().add(aim().scale(1.4)).add(out.scale(1.9)), yawOf(out), 1.6 + random.nextFloat() * 0.8, 40);
                }
            }
            strikeAround(position().add(aim()), PLOUGH_WIDTH + 0.4, PLOUGH);
            return;
        }
        if (run <= PLOUGH.active()) {
            dash(0);
            if (lane != null) {
                lane.discard();
            }
            if (!hasHit) {
                startAttack(STUCK);
            } else if (isStopped) {
                stopAttack();
            }
        }
    }

    private void tickStuck(ServerLevel level, int tick) {
        Vec3 tusks = position().add(aim().scale(2.6));
        if (tick == 0) {
            playSound(MotherShellModule.STUCK_SOUND, 2, 1);
            throwUpGround(level, tusks, 50, 0.6);
            // Her whole weight goes on through the ground in front of her.
            wave(tusks, yawOf(aim()), 75, 8, 13, PLOUGH).appear();
            for (int i = -2; i <= 2; i++) {
                Vec3 out = aim().yRot(-i * 0.6F);
                spike(tusks.add(out.scale(1.8)), yawOf(out), 2.8 - 0.5 * Math.abs(i), STUCK.windUp());
            }
        } else if (tick % 20 == 5 && tick < STUCK.windUp()) {
            playSound(MotherShellModule.PULL, 1.5F, 1);
            throwUpGround(level, tusks, 14, 0.5);
        } else if (tick == STUCK.windUp()) {
            playSound(MotherShellModule.HEAVE, 1.5F, 1);
            throwUpGround(level, tusks, 40, 0.6);
        }
    }

    private void tickStamp(ServerLevel level, int tick) {
        int since = tick - STAMP.windUp();
        if (tick == 0) {
            playSound(MotherShellModule.VOICE, 2, 1);
            raisesRows = random.nextBoolean();
        } else if (since == -ROWS_WARN && raisesRows) {
            for (int i = 0; i < ROWS; i++) {
                row(aim().yRot(i * Mth.TWO_PI / ROWS));
            }
        } else if (since == 0) {
            playSound(MotherShellModule.STAMP_SOUND, 3, 1);
            stand(position().add(aim().scale(1.2)), 1.8, 7, 1.3, false);
        } else if (tick == STAMP.length() - 1) {
            isSecondStamp = !isSecondStamp && isWeak();
            if (isSecondStamp) {
                startAttack(STAMP);
            }
        }
        if (!raisesRows && since >= 0 && since % WAVE_EVERY == 0 && since / WAVE_EVERY < (isWeak() ? 3 : 2)) {
            wave(position(), 0, 180, STAMP.reach(), STAMP.active(), STAMP).appear();
        }
    }

    /** Standing stones that come up one after another, further and further out, and higher. */
    private void row(Vec3 way) {
        Vec3 from = position();
        double length = wayTo(from, way, ROW).distanceTo(from);
        FloorLine.draw(this, MarkLook.IRON, from, from.add(way.scale(length)), ROW_WIDTH, ROWS_WARN + (int) length);
        for (int i = 2; i <= length; i++) {
            Vec3 at = from.add(way.scale(i));
            double height = 1.6 + 0.24 * i;
            boolean isFirst = i % 4 == 2;
            later(ROWS_WARN + i, () -> {
                spike(at, yawOf(way), height, 34);
                strikeAround(floor(at), ROW_WIDTH, STAMP);
                if (isFirst) {
                    level().playSound(null, BlockPos.containing(at), MotherShellModule.CRASH, getSoundSource(), 1.2F, 1);
                }
            });
        }
    }

    /** She shakes stones out of the ground. They hang round her until she throws them, one after another. */
    private void tickStones(ServerLevel level, int tick) {
        int since = tick - STONES.windUp();
        if (tick == 0) {
            playSound(MotherShellModule.SHAKE, 1.5F, 1);
            stones.clear();
            for (int i = 0; i < STONE_COUNT; i++) {
                Vec3 under = floor(position().add(aim().yRot((i - (STONE_COUNT - 1) / 2F) * 0.85F).scale(3.4)));
                Vec3 up = above(under, new Vec3(0, 3.4 + 0.5 * (i % 2), 0));
                stones.add(under.add(up));
                Show.of(this, Show.Kind.HOVER, under.add(up), 0, STONES.windUp() + i * STONE_EVERY).size(1.5).block(ground(under)).from(up.scale(-1).subtract(0, 1, 0)).appear();
                throwUpGround(level, under, 14, 0.5);
            }
        } else if (since == 0) {
            playSound(MotherShellModule.VOICE, 2, 1);
        }
        if (since < 0 || since % STONE_EVERY != 0 || since / STONE_EVERY >= STONE_COUNT || getTarget() == null) {
            return;
        }
        playSound(MotherShellModule.SWING, 1.5F, 1);
        Vec3 at = floor(aimedPlace(STONES, getTarget()));
        Vec3 from = stones.get(since / STONE_EVERY);
        GroundMark.place(this, STONES, GroundMark.Style.EARTH, at, STONE_RADIUS, STONE_FLIES);
        Show.of(this, Show.Kind.FALL, at, 0, STONE_FLIES).size(1.5).block(ground(from)).from(from.subtract(at)).appear();
        later(STONE_FLIES, () -> {
            level.playSound(null, BlockPos.containing(at), MotherShellModule.CRASH, getSoundSource(), 2, 1);
            nextStrike();
            strikeAround(at, STONE_RADIUS, STONES);
            throwUpGround(level, at, 30, 0.8);
            wave(at, 0, 180, STONE_RADIUS + 1, 6, STONES).hits(null).appear();
            stand(at, 1.1, 5, 1.6, false);
        });
    }

    /** A ring of stones that lean outwards. */
    private void stand(Vec3 middle, double radius, int count, double height, boolean strikes) {
        for (int i = 0; i < count; i++) {
            Vec3 out = Vec3.directionFromRotation(0, i * 360F / count + random.nextFloat() * 10);
            Vec3 at = middle.add(out.scale(radius));
            spike(at, yawOf(out), height * (0.8 + 0.4 * random.nextFloat()), 26);
            if (strikes) {
                strikeAround(floor(at), 1.1, BUCK);
            }
        }
    }

    private void throwUpGround(ServerLevel level, Vec3 at, int count, double wide) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()), at.x, at.y + 0.2, at.z, count, wide, 0.1, wide, 0.1);
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        hasHit |= attack == PLOUGH;
        if (attack == PLOUGH || attack == BUCK || attack == TAIL) {
            toss(victim, victim.position().subtract(position()), 0.9);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) {
            return;
        }
        // Whoever still stands beside her when she gets up again is shaken off.
        if (wasOpen && !isOpen() && isAlive() && currentAttack() == null) {
            startAttack(BUCK);
        }
        wasOpen = isOpen();
    }
}

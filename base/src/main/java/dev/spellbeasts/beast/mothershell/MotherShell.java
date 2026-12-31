package dev.spellbeasts.beast.mothershell;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.GroundRing;
import dev.spellbeasts.beast.SpellBoss;
import dev.spellbeasts.beast.anvilback.Boulder;
import dev.spellbeasts.boss.FloorLine;
import dev.spellbeasts.boss.MarkLook;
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
    private static final int STONE_COUNT = 3;
    private static final int STONE_EVERY = 13;
    private static final int BUCK_PAUSE = 7 * 20;
    private static final double CLOSE = 4;

    /** How much of a blow gets through the shell. From in front it lands on her head. */
    private static final float SHELL = 0.45F;
    /** Cosine of 60 degrees. */
    private static final double FRONT = 0.5;

    private final GroundRing ring = new GroundRing(this, STAMP);
    private @Nullable FloorLine lane;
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
                .add(distance < CLOSE && hasRested(BUCK, BUCK_PAUSE), BUCK, isCrowded() ? 12 : 2)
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
        // A stone comes up in front of her, so it has a shorter way.
        return attack == STONES ? Boulder.RISES_IN + Boulder.ticksFor(Math.max(0, distance - getBbWidth() / 2 - Boulder.SIZE)) : 0;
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
            } else if (tick == BUCK.windUp()) {
                playSound(MotherShellModule.HEAVE, 2, 1);
                throwUpGround(level, position(), 60, 1.6);
            }
            if (BUCK.isActive(tick)) {
                strikeInFront(BUCK, 360);
            }
        } else {
            if (tick == 0) {
                playSound(MotherShellModule.VOICE, 1.5F, 1);
            } else if (tick == attack.windUp()) {
                playSound(MotherShellModule.SWING, 2, 1);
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
        } else if (tick % 20 == 5 && tick < STUCK.windUp()) {
            playSound(MotherShellModule.PULL, 1.5F, 1);
            throwUpGround(level, tusks, 14, 0.5);
        } else if (tick == STUCK.windUp()) {
            playSound(MotherShellModule.HEAVE, 1.5F, 1);
            throwUpGround(level, tusks, 40, 0.6);
        }
    }

    private void tickStamp(ServerLevel level, int tick) {
        ring.tick(level, tick);
        if (tick == 0) {
            playSound(MotherShellModule.VOICE, 2, 1);
        } else if (tick == STAMP.windUp()) {
            playSound(MotherShellModule.STAMP_SOUND, 3, 1);
        } else if (tick == STAMP.length() - 1) {
            isSecondStamp = !isSecondStamp && isWeak();
            if (isSecondStamp) {
                startAttack(STAMP);
            }
        }
    }

    private void tickStones(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(MotherShellModule.SHAKE, 1.5F, 1);
        }
        int since = tick - STONES.windUp() + Boulder.RISES_IN;
        if (since < 0 || since >= STONE_COUNT * STONE_EVERY) {
            return;
        }
        if (since % STONE_EVERY == 0) {
            // Each of them may hit the same one.
            nextStrike();
            Boulder.raise(level, this, aim(), victim -> strike(victim, STONES) || victim.isBlocking());
        } else if (since % STONE_EVERY > Boulder.RISES_IN && getTarget() != null) {
            // Between two stones she turns after them. The next one comes up where it will roll.
            turnAim(aimedPlace(STONES, getTarget()), 8);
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
        if (!(level() instanceof ServerLevel)) {
            ring.show();
            return;
        }
        // Whoever still stands beside her when she gets up again is shaken off.
        if (wasOpen && !isOpen() && isAlive() && currentAttack() == null) {
            startAttack(BUCK);
        }
        wasOpen = isOpen();
    }
}

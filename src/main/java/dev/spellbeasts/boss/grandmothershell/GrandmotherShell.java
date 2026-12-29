package dev.spellbeasts.boss.grandmothershell;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.GroundRing;
import dev.spellbeasts.beast.anvilback.Boulder;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.power.Targets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * An ancient Anvilback. Lead her onto a bronze plate: it clamps her feet and she goes down on her knees. Then climb on
 * her back, because only blows from up there reach the crack in her shell.
 */
public final class GrandmotherShell extends Boss {
    static final Attack STAMP = new Attack("stamp", 30, 20, 24, 10, 12);
    static final Attack HEAD_SWEEP = new Attack("head_sweep", 18, 6, 16, 4, 10);
    static final Attack PLOUGH = new Attack("plough", 28, 40, 24, 0, 13);
    static final Attack STONES = new Attack("stones", 24, 40, 16, 16, 8);
    static final Attack BUCK = new Attack("buck", 24, 6, 20, 3, 4);
    /** A plate has caught her and she sinks to her knees. At its end she is open. */
    static final Attack KNEEL = new Attack("kneel", 20, 0, 0, 0, 0);

    /** How long a plate rests after it has caught her, counted from then. */
    static final int PLATE_RESTS = 20 * 20;
    /** How near its middle she has to be. She may still stand on the kerb then, so the plate pulls her in. */
    private static final double ON_PLATE = 1.5;
    /** From phase 2 on a path over a plate counts as this many blocks more. */
    private static final float DETOUR = 8;

    private static final float HEIGHT = 2.6F;
    private static final float KNEELING_HEIGHT = 1.9F;
    private static final double PLOUGH_SPEED = 0.5;
    /** How near someone has to be for a stamp. A little less than its ring reaches. */
    private static final double STAMP_FROM = 9;
    /** Ticks from one stone to the next, as in the animation. */
    private static final int STONE_EVERY = 13;
    private static final int STONE_COUNT = 3;

    /** For each plate, how long it still rests; 0 when it is ready. */
    private final int[] resting = new int[GrandmotherShellArena.PLATES.size()];
    private final GroundRing ring = new GroundRing(this, STAMP);
    private boolean wasOpen;
    /** Whether her size is that of the floor she is while clamped. */
    private boolean isFloor;
    /** The middle of the plate that has caught her. Null before the first one. */
    private @Nullable Vec3 clampedAt;
    /** The ready plate under her that doesn't catch her, or -1. */
    private int steppingOver = -1;
    private boolean isSecondStamp;
    /** Only those that a player can sit out behind a plate. */
    private int attacksSinceStamp;

    GrandmotherShell(EntityType<? extends GrandmotherShell> entityType, Level level) {
        super(entityType, level);
    }

    // The shell

    @Override
    protected float share(DamageSource source) {
        Entity attacker = source.getEntity();
        if (attacker == null) {
            return 0.1F;
        }
        if (isOpen() && isOnHerBack(attacker)) {
            return 1.5F;
        }
        Vec3 from = attacker.position().subtract(position()).multiply(1, 0, 1).normalize();
        return from.dot(Vec3.directionFromRotation(0, yBodyRot)) > 0.5 ? 0.4F : 0.1F;
    }

    /** Shows how much a blow was worth, and keeps those that miss the crack from protecting it. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        // Asked first, because the blow itself can end the opening.
        float share = share(source);
        boolean isOpen = isOpen();
        boolean hurt = super.hurtServer(level, source, damage);
        if (!hurt || source.getEntity() == null) {
            return hurt;
        }
        if (share > 1) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SHROOMLIGHT.defaultBlockState()),
                    getX(), getY(1), getZ(), 25, 0.4, 0.1, 0.4, 0.2);
            return true;
        }
        if (share < 0.2F || isOpen) {
            // The game compares two blows before the shell has weakened them. A friend's blow from the ground would
            // swallow the next one of the player on her back.
            damageCooldownTime = 0;
        }
        if (share < 0.2F && source.getSourcePosition() != null) {
            Vec3 from = source.getSourcePosition().subtract(position()).multiply(1, 0, 1).normalize().scale(getBbWidth() * 0.55);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX() + from.x, getY(0.6), getZ() + from.z, 10, 0.1, 0.1, 0.1, 0.6);
        }
        return true;
    }

    private boolean isOnHerBack(Entity entity) {
        double reach = (getBbWidth() + entity.getBbWidth()) / 2;
        return entity.getY() >= getY() + KNEELING_HEIGHT - 0.2
                && Math.abs(entity.getX() - getX()) < reach && Math.abs(entity.getZ() - getZ()) < reach;
    }

    /** While she is clamped, her shell is a floor. It stays one until she bucks. Works on both sides. */
    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        if (isOpen()) {
            return true;
        }
        return shownAttack() == BUCK && attackTicks() < BUCK.windUp();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions standing = super.getDefaultDimensions(pose);
        return canBeCollidedWith(null) ? standing.scale(1, KNEELING_HEIGHT / HEIGHT) : standing;
    }

    /** Someone standing on her must not slide off. */
    @Override
    protected void pushEntities() {
        if (!canBeCollidedWith(null)) {
            super.pushEntities();
        }
    }

    // The plates

    @Override
    public void aiStep() {
        super.aiStep();
        if (isFloor != canBeCollidedWith(null)) {
            isFloor = !isFloor;
            refreshDimensions();
        }
        if (!(level() instanceof ServerLevel level)) {
            ring.show();
            return;
        }
        if (!isAlive()) {
            return;
        }
        if (wasOpen && !isOpen() && currentAttack() == null) {
            startAttack(BUCK);
        }
        wasOpen = isOpen();
        if (arena() != null) {
            for (int i = 0; i < resting.length; i++) {
                tickPlate(level, i);
            }
        }
    }

    private void tickPlate(ServerLevel level, int index) {
        BlockPos plate = GrandmotherShellArena.PLATES.get(index);
        if (resting[index] > 0) {
            if (--resting[index] == 0) {
                setPlate(level, plate, false);
            }
            return;
        }
        Vec3 middle = arena().standAt(plate.getX(), 1, plate.getZ());
        Vec3 away = middle.subtract(position());
        if (Math.abs(away.x) > ON_PLATE || Math.abs(away.z) > ON_PLATE) {
            if (steppingOver == index) {
                steppingOver = -1;
            }
        } else if (canBeCaught()) {
            resting[index] = PLATE_RESTS;
            clampedAt = middle;
            setPlate(level, plate, true);
            startAttack(KNEEL);
        } else if (steppingOver != index && getY() < middle.y + 0.5) {
            // Off its kerb, she really stands on it. She goes round them where she can. Where she can't, everyone hears
            // and sees that this one didn't catch her.
            steppingOver = index;
            level.playSound(null, arena().at(plate.getX(), 1, plate.getZ()), GrandmotherShellModule.PLATE_MOVES, SoundSource.BLOCKS, 1.5F, 0.5F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, GrandmotherShellModule.PLATE.defaultBlockState()),
                    middle.x, middle.y + 0.1, middle.z, 40, 1.2, 0, 1.2, 0.1);
        }
    }

    /** From phase 2 on she goes round the plates, see {@link #onPhase}, and only the plough takes her onto one. */
    private boolean canBeCaught() {
        boolean isBusy = isOpen() || currentAttack() == KNEEL || currentAttack() == BUCK || currentAttack() == PHASE_CHANGE;
        return !isBusy && (phase() == 1 || currentAttack() == PLOUGH && attackTicks() >= PLOUGH.windUp());
    }

    @Override
    protected void onPhase(ServerLevel level, int phase) {
        super.onPhase(level, phase);
        if (phase > 1) {
            // The plates are in the tag of this path type.
            setPathfindingMalus(PathType.DAMAGE_CAUTIOUS, DETOUR);
        }
    }

    private void setPlate(ServerLevel level, BlockPos plate, boolean sunk) {
        BlockState state = GrandmotherShellModule.PLATE.defaultBlockState().setValue(PlateBlock.SUNK, sunk);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                BlockPos pos = arena().at(plate.getX() + x, 0, plate.getZ() + z);
                // Whoever stands on it when it comes up would otherwise be inside it and fall through the floor.
                level.setBlockAndUpdate(pos, Block.pushEntitiesUp(level.getBlockState(pos), state, level, pos));
            }
        }
        level.playSound(null, arena().at(plate.getX(), 1, plate.getZ()), GrandmotherShellModule.PLATE_MOVES, SoundSource.BLOCKS, 2, sunk ? 0.8F : 1.2F);
    }

    // Attacks

    @Override
    protected List<Attack> options(LivingEntity target, double distance) {
        boolean isStampNear = distance < STAMP_FROM;
        if (isStampNear && attacksSinceStamp >= 2) {
            // Behind a plate the player is safe from her charge. Every third attack is a stamp, so nobody can rest there.
            return List.of(STAMP);
        }
        List<Attack> options = new ArrayList<>();
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        boolean isInFront = to.dot(Vec3.directionFromRotation(0, yBodyRot)) > 0.3;
        if (distance < 5.5 && isInFront) {
            options.add(HEAD_SWEEP);
        }
        if (distance > 4) {
            options.add(PLOUGH);
            options.add(STONES);
        }
        // Nothing else reaches someone close behind her.
        return options.isEmpty() && isStampNear ? List.of(STAMP) : options;
    }

    @Override
    protected float turnSpeed() {
        return currentAttack() == KNEEL || currentAttack() == BUCK ? 0 : 8;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        if (attack == PLOUGH) {
            return AIM_LOCK + distance / PLOUGH_SPEED;
        }
        // A stone comes up in front of her, so it has a shorter way.
        return attack == STONES ? Boulder.RISES_IN + Boulder.ticksFor(Math.max(0, distance - getBbWidth() / 2 - Boulder.SIZE)) : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        super.tickAttack(level, attack, tick);
        if (tick == 0 && attack != KNEEL) {
            playSound(GrandmotherShellModule.VOICE, 2, 1);
        }
        if (tick == 0) {
            if (attack == STAMP) {
                attacksSinceStamp = 0;
            } else if (attack == HEAD_SWEEP || attack == PLOUGH || attack == STONES) {
                attacksSinceStamp++;
            }
        }
        if (attack == STAMP) {
            tickStamp(level, tick);
        } else if (attack == HEAD_SWEEP) {
            if (tick == attack.windUp()) {
                playSound(GrandmotherShellModule.SWING, 2, 1);
            }
            if (attack.isActive(tick)) {
                // It comes from her right and ends in front of her, so her left is safe.
                strikeToward(aim().yRot(-Mth.PI / 4), attack, 130);
            }
        } else if (attack == PLOUGH) {
            tickPlough(level, tick);
        } else if (attack == STONES) {
            tickStones(level, tick);
        } else if (attack == BUCK) {
            if (tick == attack.windUp()) {
                playSound(GrandmotherShellModule.SLAM, 2, 1.3F);
                strikeAround(position(), attack.reach(), attack);
            }
        } else if (attack == KNEEL) {
            tickKneel(tick);
        }
    }

    /** The plate pulls her off its kerb and into its middle. Up there her back would be out of reach. */
    private void tickKneel(int tick) {
        if (clampedAt != null) {
            Vec3 way = clampedAt.subtract(position()).scale(0.25);
            setDeltaMovement(way.x, getDeltaMovement().y, way.z);
        }
        if (tick == KNEEL.windUp() - 1) {
            open(OPEN);
        }
    }

    private void tickStamp(ServerLevel level, int tick) {
        if (tick == STAMP.windUp()) {
            playSound(GrandmotherShellModule.SLAM, 3, 1);
        }
        ring.tick(level, tick);
        if (tick == STAMP.length() - 1) {
            isSecondStamp = !isSecondStamp && phase() == LAST_PHASE;
            if (isSecondStamp) {
                startAttack(STAMP);
            }
        }
    }

    private void tickPlough(ServerLevel level, int tick) {
        if (!PLOUGH.isActive(tick)) {
            return;
        }
        if (tick > PLOUGH.windUp() && horizontalCollision) {
            // The wall.
            playSound(GrandmotherShellModule.SLAM, 2, 1);
            stopAttack();
            return;
        }
        dash(PLOUGH_SPEED);
        if (tick % 5 == 0) {
            playSound(GrandmotherShellModule.STEP, 2, 1);
        }
        Vec3 nose = position().add(aim().scale(2));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()), nose.x, nose.y + 0.2, nose.z, 12, 0.8, 0.1, 0.8, 0.1);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().move(aim().scale(0.6)))) {
            strike(victim, PLOUGH);
        }
    }

    private void tickStones(ServerLevel level, int tick) {
        int sinceFirst = tick - STONES.windUp() + Boulder.RISES_IN;
        if (sinceFirst < 0) {
            return;
        }
        int stone = sinceFirst / STONE_EVERY;
        int since = sinceFirst % STONE_EVERY;
        if (stone < STONE_COUNT && since == 0) {
            // Each of them may hit the same player.
            nextStrike();
            Boulder.raise(level, this, aim(), this::onStone);
        } else if (stone < STONE_COUNT && since > Boulder.RISES_IN && getTarget() != null) {
            // Between two stones she turns after the player. The next one comes up where it will roll.
            turnAim(aimedPlace(STONES, getTarget()), turnSpeed());
        }
    }

    /** One of her stones rolls into someone. @return whether that stops it */
    private boolean onStone(LivingEntity victim) {
        return strike(victim, STONES, strikeSource()) || victim.isBlocking();
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == BUCK) {
            Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
            Targets.toss(victim, away.lengthSqr() < 0.01 ? aim().scale(-1) : away, 1);
        }
    }

    // Sounds

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(GrandmotherShellModule.STEP, 1, 1);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return GrandmotherShellModule.AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        float share = share(source);
        if (share > 1) {
            return GrandmotherShellModule.CRACK;
        }
        return share < 0.2F ? GrandmotherShellModule.CLANG : GrandmotherShellModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return GrandmotherShellModule.DEATH;
    }
}

package dev.spellbeasts.beast.switchtail;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.GroundRing;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Lays rings on the ground that hold whoever steps into them, and trades places with its target. Walking about it never touches
 * its own rings, but a trade takes it blindly to where its target stands. So whoever waits right next to a ring, or jumps over
 * one at the right moment, lets it catch itself.
 */
public final class Switchtail extends BeastEntity {
    static final Attack SNARE = new Attack("snare", 16, 20, 10, 14, 12);
    /** The damage is that of the ring it leaves behind. */
    static final Attack SWAP = new Attack("swap", 28, 1, 20, 16, 13);
    /** With a leap forward, so a step back isn't enough. */
    static final Attack SCRATCH = new Attack("scratch", 12, 3, 10, 2.2F, 10);

    // Only a rare one has these.

    static final Attack CAGE = new Attack("cage", 24, 30, 14, 14, 12);
    static final Attack LASH = new Attack("lash", 18, 14, 16, 7, 12);
    /** Three trades, one after the other. */
    static final Attack JUGGLE = new Attack("juggle", 28, 37, 20, 16, 13);

    private static final DustParticleOptions LIGHT = new DustParticleOptions(0xCB94F2, 1.2F);

    // Moving

    /** How far it likes to be from its target: too far for a sword, and near enough to be caught by a sprint. */
    private static final double CIRCLE = 7.5;
    /** The place it walks to lies this far ahead on the circle, in radians. */
    private static final float ROUND = 0.6F;
    /** Any closer and it bounds away at full speed instead of stalking. */
    private static final double TOO_CLOSE = 5;
    private static final double STRUT = 0.75;
    /** Less than the reach of the lash, or a step back would be enough. */
    private static final double LASHES_WITHIN = 5.5;

    /** It leaps at who is this near with its claws. */
    private static final double SCRATCHES_WITHIN = 4;
    private static final double SPRING = 0.45;
    /** So many ticks before its claws come down. */
    private static final int SPRINGS_BEFORE = 2;

    // The rings

    /** Ticks in which a ring is seen but does nothing yet. */
    private static final int DULL = 12;
    private static final int LIT = 220;
    /** After this many rings it trades places. By then the first one still lies there for a while. */
    private static final int SNARES_BEFORE_SWAP = 2;
    private static final int HELD = 25;
    /** Someone who is held doesn't get much time to think. */
    private static final int REST_AFTER_CATCH = 10;

    // The cage of a rare one: a hexagon of rings with one missing, and later one more in the middle

    private static final int SIDES = 6;
    private static final double CAGE_RADIUS = TailRing.RADIUS * 2;
    private static final int CAGE_DULL = 20;
    private static final int CAGE_LIT = 100;
    private static final int CAGE_MIDDLE = 34;

    // Trading places

    private static final int BETWEEN_TRADES = 18;
    /** The sign of a trade is a circle of light round its target's feet, with this many points. */
    private static final int SIGN_POINTS = 6;
    /**
     * It gets caught if it arrives this near to the middle of one of its rings. That is more than the ring itself, so that its
     * target can stand beside a ring without being caught too.
     */
    private static final double STUMBLES_WITHIN = 2.4;
    /** Time for about four blows of a diamond sword. */
    private static final int TANGLED = 50;
    /** At low health it does it again this soon after it has arrived. */
    private static final int TRADES_AGAIN_AFTER = 10;

    /** How many of the rings of its tail are lit, from 0 to {@link #TRADES_NOW}. */
    private static final EntityDataAccessor<Integer> DATA_CHARGE = SynchedEntityData.defineId(Switchtail.class, EntityDataSerializers.INT);
    /** The charge with which its next attack is a trade, if it sees its target. */
    private static final int READY = 2;
    /** The charge while a trade winds up. */
    private static final int TRADES_NOW = 3;

    /** Client and server: the shock of {@link #LASH}. */
    private final GroundRing lash = new GroundRing(this, LASH);
    private final List<TailRing> rings = new ArrayList<>();
    /** Which way round it circles: 1 or -1. */
    private int side = 1;
    private int snaresSinceSwap;
    /** Whether a ring has caught someone since the current attack began. */
    private boolean hasCaught;
    private boolean isSecondSwap;
    /** Of a rare one: every second trade is three of them, and it never lashes twice in a row. */
    private boolean isJuggleNext;
    private boolean isLashNext = true;
    /** The middle of the current cage. */
    private @Nullable Vec3 cage;

    public Switchtail(EntityType<? extends Switchtail> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CHARGE, 0);
    }

    /** How many of the rings of its tail are lit: one more for each ring on the ground, and the last one means a trade. */
    public int charge() {
        return entityData.get(DATA_CHARGE);
    }

    private boolean isReadyToTrade() {
        return snaresSinceSwap >= (isWeak() ? 1 : SNARES_BEFORE_SWAP);
    }

    // Moving

    /** Stalks round its target, and skips off when that comes near. */
    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (distance > SNARE.reach() || !getSensing().hasLineOfSight(target)) {
            walkTo(target, 1);
        } else if (tickCount % 10 == 0) {
            Vec3 out = position().subtract(target.position()).multiply(1, 0, 1).normalize();
            Vec3 place = target.position().add(out.yRot(side * ROUND).scale(CIRCLE));
            if (!getNavigation().moveTo(place.x, place.y, place.z, distance < TOO_CLOSE ? 1 : STRUT) || horizontalCollision) {
                // Something is in the way on this side.
                side = -side;
            }
        }
    }

    /** It needs no way to its target: rings and trades get there without one. */
    @Override
    protected boolean canReach(LivingEntity target) {
        return distanceTo(target) < SNARE.reach() && hasLineOfSight(target) || super.canReach(target);
    }

    /** It always lands on its feet. A trade with someone in mid-jump would hurt it otherwise. */
    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {
    }

    // Choosing

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (distance > SNARE.reach() || !getSensing().hasLineOfSight(target)) {
            return null;
        }
        if (isRare() && isLashNext && distance < LASHES_WITHIN) {
            return LASH;
        }
        if (distance < SCRATCHES_WITHIN) {
            return SCRATCH;
        }
        if (isReadyToTrade() && canTrade(target)) {
            boolean juggles = isRare() && isJuggleNext;
            isJuggleNext = !isJuggleNext;
            return juggles ? JUGGLE : SWAP;
        }
        return isRare() && snaresSinceSwap == 1 ? CAGE : SNARE;
    }

    /** Whoever just keeps running arrives in the ring when it lights up. */
    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == SNARE ? DULL : attack == CAGE || attack == SCRATCH ? AIM_LOCK : 0;
    }

    @Override
    protected int restAfter(Attack attack) {
        return hasCaught ? REST_AFTER_CATCH : super.restAfter(attack);
    }

    // Attacking

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (tick == 0) {
            hasCaught = false;
            side = -side;
            isLashNext = attack != LASH;
            rings.removeIf(ring -> !ring.isWhole());
        }
        if (attack == SNARE) {
            tickSnare(level, tick);
        } else if (attack == CAGE) {
            tickCage(level, tick);
        } else if (attack == LASH) {
            tickLash(level, tick);
        } else if (attack == SCRATCH) {
            tickScratch(tick);
        } else {
            tickTrades(level, attack, tick);
        }
    }

    private void tickScratch(int tick) {
        if (tick == 0) {
            playSound(SwitchtailModule.SCREECH, 1, getVoicePitch());
        }
        if (tick >= SCRATCH.windUp() - SPRINGS_BEFORE && tick < SCRATCH.windUp() + SCRATCH.active()) {
            dash(SPRING);
        }
        if (SCRATCH.isActive(tick)) {
            strikeInFront(SCRATCH, 110);
        } else if (tick == SCRATCH.windUp() + SCRATCH.active()) {
            dash(0);
        }
    }

    private void tickLash(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(SwitchtailModule.SCREECH, 1, 0.8F);
        } else if (tick == LASH.windUp()) {
            playSound(SwitchtailModule.CRACK, 1.5F, 0.8F);
        }
        lash.tick(level, tick);
    }

    // Rings

    private void tickSnare(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            snaresSinceSwap++;
        }
        if (tick == SNARE.windUp() - AIM_LOCK && target != null) {
            lay(level, aimedPlace(SNARE, target), SNARE, DULL, LIT);
        }
        if (tick == SNARE.windUp() + 2) {
            // The tip touches the ground, see the animation.
            playSound(SwitchtailModule.CRACK, 1.2F, 1);
        }
    }

    private void tickCage(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            snaresSinceSwap++;
            cage = null;
            playSound(SwitchtailModule.SCREECH, 1.2F, 0.7F);
        }
        if (tick == CAGE.windUp() - AIM_LOCK && target != null) {
            cage = aimedPlace(CAGE, target);
            float gap = getRandom().nextInt(360);
            for (int i = 1; i < SIDES; i++) {
                Vec3 out = Vec3.directionFromRotation(0, gap + i * 360F / SIDES);
                lay(level, cage.add(out.scale(CAGE_RADIUS)), CAGE, CAGE_DULL, CAGE_LIT);
            }
        }
        if (tick == CAGE.windUp()) {
            playSound(SwitchtailModule.CRACK, 1.5F, 0.8F);
        }
        if (tick == CAGE_MIDDLE && cage != null) {
            lay(level, cage, CAGE, CAGE_DULL, CAGE_LIT);
        }
    }

    /** Puts a ring on the ground at or below this place. Nothing happens if there is none. */
    private void lay(ServerLevel level, Vec3 place, Attack attack, int dullFor, int litFor) {
        Vec3 ground = groundAt(level, place);
        if (ground == null) {
            return;
        }
        remember(TailRing.lay(level, this, ground, attack, dullFor, litFor));
    }

    /** From now on this ring can catch it when it trades places. */
    void remember(TailRing ring) {
        rings.add(ring);
    }

    /** From a step above this place to a few blocks below, because its target may be in the air. */
    private static @Nullable Vec3 groundAt(ServerLevel level, Vec3 place) {
        for (int down = 0; down <= 5; down++) {
            BlockPos pos = BlockPos.containing(place.x, place.y + 1 - down, place.z);
            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (!shape.isEmpty()) {
                // The top one of these blocks may be a ceiling or a wall.
                return down == 0 && !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty() ? null
                        : new Vec3(place.x, pos.getY() + shape.max(Direction.Axis.Y), place.z);
            }
        }
        return null;
    }

    /**
     * One of its rings has closed round this creature.
     *
     * @return false if it isn't meant for them. Then the ring stays open
     */
    boolean snatch(LivingEntity victim, Attack attack) {
        boolean isMeant = victim == getTarget() || victim instanceof Player player && !player.isCreative() && !player.isSpectator();
        if (!isMeant || !mayStrike(victim)) {
            return false;
        }
        // A ring is a blow of its own, whatever its maker is doing at the moment.
        nextStrike();
        if (strike(victim, attack, strikeSource())) {
            hasCaught = true;
            hold(victim);
        }
        return true;
    }

    private static void hold(LivingEntity victim) {
        victim.setDeltaMovement(Vec3.ZERO);
        victim.syncVelocity = true;
        if (victim instanceof Player) {
            // Nearly all of a player's speed. A jump still gets away, but not far.
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, HELD, 5, false, false));
        } else {
            Targets.hold(victim, HELD);
        }
    }

    // Trading places

    private void tickTrades(ServerLevel level, Attack attack, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            snaresSinceSwap = 0;
            playSound(SwitchtailModule.TREMBLE, 1.5F, 1);
        }
        int since = tick - attack.windUp();
        boolean isBefore = since < 0 || attack == JUGGLE && since < attack.active() - 1;
        if (target != null && isBefore && tick % 3 == 0) {
            showSign(level, target, tick);
        }
        if (target != null && attack.isActive(tick) && since % BETWEEN_TRADES == 0 && canTrade(target)) {
            trade(level, attack, target);
        }
        if (attack == SWAP && since == TRADES_AGAIN_AFTER) {
            isSecondSwap = isWeak() && !isSecondSwap;
            if (isSecondSwap && target != null && canTrade(target)) {
                startAttack(SWAP);
            }
        }
    }

    /** Light runs round the feet of its target, the same colour as the tip of the tail that points there. */
    private static void showSign(ServerLevel level, LivingEntity target, int tick) {
        for (int i = 0; i < SIGN_POINTS; i++) {
            Vec3 at = target.position().add(Vec3.directionFromRotation(0, tick * 7 + i * 360F / SIGN_POINTS).scale(0.8));
            WarningParticles.send(level, LIGHT, at.x, at.y + 0.15, at.z, 1, 0, 0, 0, 0);
        }
    }

    /**
     * Whether both would arrive safely. It only trades with what it sees, so a tree in between is an answer too. A helper never
     * does, because it would put its owner's enemy next to its owner.
     */
    private boolean canTrade(LivingEntity target) {
        return !isHelper() && mayStrike(target) && (target instanceof Player || Targets.canControl(target))
                && distanceTo(target) <= SWAP.reach() && hasLineOfSight(target)
                && !Abyss.isBelow(level(), target.position()) && !Abyss.isBelow(level(), position())
                && hasRoom(this, target.position()) && hasRoom(target, position());
    }

    private static boolean hasRoom(LivingEntity creature, Vec3 place) {
        // A hair smaller, or the floor would count.
        return creature.level().noCollision(creature, creature.getDimensions(creature.getPose()).makeBoundingBox(place).deflate(0.01));
    }

    /** It is where its target was, and its target stands in a new ring that will light up in a moment. */
    private void trade(ServerLevel level, Attack attack, LivingEntity target) {
        Vec3 from = position();
        Vec3 to = target.position();
        target.stopRiding();
        target.teleportTo(from.x, from.y, from.z);
        target.resetFallDistance();
        teleportTo(to.x, to.y, to.z);
        for (LivingEntity creature : List.of(this, target)) {
            level.sendParticles(LIGHT, creature.getX(), creature.getY(0.5), creature.getZ(), 25, 0.3, 0.4, 0.3, 0);
            level.playSound(null, creature.getX(), creature.getY(), creature.getZ(), SwitchtailModule.TRADE, getSoundSource(), 1, 1);
        }
        TailRing trap = rings.stream().filter(ring -> isAtFeet(ring, to)).findFirst().orElse(null);
        if (trap != null) {
            tangle(trap);
        } else {
            lay(level, from, attack, DULL, LIT / 2);
        }
    }

    private static boolean isAtFeet(TailRing ring, Vec3 place) {
        Vec3 way = place.subtract(ring.position());
        // As high as its target can jump, because it falls down into the ring from there.
        return ring.isWhole() && way.horizontalDistance() <= STUMBLES_WITHIN && way.y > -1 && way.y < 2;
    }

    /** Its trick: caught in its own ring. All the others go out, so that everyone can run to it. */
    private void tangle(TailRing trap) {
        if (open(TANGLED)) {
            trap.playSound(SwitchtailModule.RING_SNAP, 1, 0.8F);
            rings.forEach(TailRing::snap);
            rings.clear();
        }
    }

    @Override
    public boolean open(int ticks) {
        boolean opened = super.open(ticks);
        if (opened) {
            isSecondSwap = false;
            snaresSinceSwap = 0;
        }
        return opened;
    }

    // What clients see

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel) {
            boolean trades = (currentAttack() == SWAP || currentAttack() == JUGGLE) && attackTicks() <= currentAttack().windUp() + currentAttack().active();
            entityData.set(DATA_CHARGE, trades ? TRADES_NOW : isReadyToTrade() ? READY : Math.min(snaresSinceSwap, READY));
        }
        if (level().isClientSide()) {
            lash.show();
        }
    }

    // Sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return SwitchtailModule.AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SwitchtailModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SwitchtailModule.DEATH;
    }
}

package dev.spellbeasts.beast.rockbeetle;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.boss.Show;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.Abyss;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Heaves whoever it bites over its back, as stag beetles do, rushes at its target on short wings, and every now and then tears a
 * mouthful out of the floor, chews it and spits it. A blow in the face while it chews makes it choke. It brings down the ceiling
 * with its fists, and shoves a heap of stone at people that no arrow gets through. The rare one also rushes three times in a row and bursts the crystals on its back. New ones only grow out of a
 * meal, so whoever makes it choke keeps it bare.
 */
public class RockBeetle extends BeastEntity {
    static final Attack BITE = new Attack("bite", 14, 4, 14, 2.4F, 11);
    static final Attack SPEW = new Attack("spew", 34, 10, 20, 12, 10);
    static final Attack RUSH = new Attack("rush", 18, 10, 20, 8, 12);
    static final Attack ROCKFALL = new Attack("rockfall", 24, 40, 20, 14, 10);
    /** Its own: digs its jaws into the ground and shoves a heap of it ahead. */
    static final Attack BULLDOZE = new Attack("bulldoze", 20, 40, 20, 12, 12);
    /** Three rushes of 10 ticks with 12 between them. */
    static final Attack RAMPAGE = new Attack("rampage", 20, 54, 26, 10, 12);
    static final Attack SHATTER = new Attack("shatter", 26, 3, 25, 8, 11);
    private static final List<Attack> RARE = List.of(RAMPAGE, SHATTER);

    /** The mouth is full from here on, until it spits. */
    static final int MOUTHFUL = 8;
    /** Long enough for about four blows of a diamond sword. */
    static final int CHOKES = 50;
    /** After choking it keeps its mouth shut until it could choke again, or the blow that worked before would do nothing. */
    private static final int LOST_ITS_APPETITE = CHOKES + 60;
    /** How far to the side of its nose a blow still counts as one in the face: the cosine of 70 degrees. */
    private static final double IN_THE_FACE = 0.34;
    /** It eats after this many other attacks, however near its target is, so whoever fights it hand to hand gets the chance too. */
    private static final int HUNGRY_AFTER = 2;

    private static final int STONES = 5;
    /** Degrees between two stones that it spits. */
    private static final double SPREAD = 7;
    /** Degrees between two of the crystals. The gaps are wide enough for a player from about 3 blocks on. */
    private static final double CRYSTALS_APART = 36;

    /** Over its back: how fast it throws whoever it has bitten, in blocks a tick, and how high, in blocks. */
    private static final double HEAVE = 0.6;
    private static final double HEAVE_HEIGHT = 2.2;

    /** Blocks a tick. */
    private static final double RUSH_SPEED = 0.75;
    private static final double THROW = 0.8;
    /** From here on it rushes; nearer, a player couldn't get out of the way. */
    private static final double RUSH_FROM = 3.5;
    private static final int LEG = 10;
    private static final int LEG_AND_TURN = 22;

    private static final int WAVE_EVERY = 8;
    private static final double HIGHEST_CEILING = 10;
    /** Around this much of its target the ceiling comes down as well. */
    private static final double SCATTER = 5;

    private static final int BULLDOZE_INTERVAL = 200;
    /** A sprinting player is faster. */
    private static final double SHOVE_SPEED = 0.24;
    /** Degrees a tick: whoever runs round it is soon out of its way. */
    private static final float SHOVE_TURN = 2;
    private static final double HEAP_AHEAD = 1.5;
    private static final double HEAP_RADIUS = 1.3;
    private static final int RAMMED = 40;

    private static final int REST = 30;
    private static final int REST_WHEN_WEAK = 16;

    /** From this tick of {@link #SHATTER} on its crystals blaze. */
    private static final int BLAZES = 8;
    /** Ticks in which its crystals grow. */
    private static final int GROWS_FOR = 15;

    /** Whether it has burst its crystals and not eaten since. */
    private static final EntityDataAccessor<Boolean> DATA_BARE = SynchedEntityData.defineId(RockBeetle.class, EntityDataSerializers.BOOLEAN);

    /** Client: how far its crystals have grown. They are there from the start, and gone at once. */
    private int crystals = GROWS_FOR;

    private int attacksSinceMeal;
    private int noMealBefore;
    private boolean hasLanded;
    /** What it has in its mouth. */
    private BlockState mouthful = Blocks.COBBLED_DEEPSLATE.defaultBlockState();

    public RockBeetle(EntityType<? extends RockBeetle> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BARE, false);
    }

    // Choosing

    /**
     * Whoever is near is heaved over its back, and it rushes after them. It rather eats when nobody stands at its mouth, but
     * it has to do so sometimes. Of what only a rare one can do, the crystals are for those who crowd it, the ceiling and
     * the three rushes for those who don't, and never two of them in a row.
     */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        // A look at the target costs little, but not in every tick.
        if (distance > ROCKFALL.reach() || tickCount % 2 != 0 || !hasLineOfSight(target)) {
            return null;
        }
        boolean isNear = distance < BITE.reach() + getBbWidth() / 2;
        boolean isHungry = tickCount >= noMealBefore && attacksSinceMeal >= HUNGRY_AFTER && onGround();
        boolean canDoMore = isRare() && lastAttack() != null && !RARE.contains(lastAttack());
        Attack next = choose()
                .add(isNear, BITE, 3)
                .add(isHungry && distance <= SPEW.reach(), SPEW, isNear ? 1.5 * (attacksSinceMeal - 1) : 5)
                .add(distance >= RUSH_FROM && distance <= RUSH.reach() + 1, RUSH, 4)
                .add(canDoMore && distance < 5 && !isBare(), SHATTER, isCrowded() ? 8 : 3)
                .add(canDoMore && distance >= RUSH_FROM && distance <= RAMPAGE.reach(), RAMPAGE, 5)
                .add(lastAttack() != null && lastAttack() != ROCKFALL, ROCKFALL, isNear ? 1 : isKeptAway() ? 7 : 3)
                .add(distance >= RUSH_FROM && hasRested(BULLDOZE, BULLDOZE_INTERVAL), BULLDOZE, 5)
                .pick();
        if (next != null) {
            attacksSinceMeal = next == SPEW ? 0 : attacksSinceMeal + 1;
        }
        return next;
    }

    @Override
    protected int restAfter(Attack attack) {
        return isWeak() ? REST_WHEN_WEAK : REST;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == SPEW ? AIM_LOCK + distance / BeetleStone.SPEED : attack == RUSH || attack == RAMPAGE ? AIM_LOCK + distance / RUSH_SPEED : 0;
    }

    // Attacking

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == BITE) {
            tickBite(tick);
        } else if (attack == SPEW) {
            tickSpew(level, tick);
        } else if (attack == RUSH) {
            if (tick == 5) {
                playSound(RockBeetleModule.WINGS, 1, 1);
            }
            if (tick == RUSH.windUp()) {
                hasLanded = false;
            }
            if (RUSH.isActive(tick)) {
                fly(level, RUSH);
            } else if (tick == RUSH.windUp() + RUSH.active()) {
                playSound(RockBeetleModule.SNAP, 1, 0.9F);
            }
            stopAfter(tick == RUSH.windUp() + RUSH.active());
        } else if (attack == BULLDOZE) {
            tickBulldoze(level, tick);
        } else if (attack == RAMPAGE) {
            tickRampage(level, tick);
        } else if (attack == ROCKFALL) {
            tickRockfall(level, tick);
        } else if (attack == SHATTER) {
            tickShatter(level, tick);
        }
    }

    private void tickBite(int tick) {
        if (tick == BITE.windUp()) {
            playSound(RockBeetleModule.SNAP, 1, getVoicePitch());
        }
        if (BITE.isActive(tick)) {
            strikeInFront(BITE, 100);
        }
    }

    private void tickSpew(ServerLevel level, int tick) {
        if (tick == 5) {
            BlockPos floor = getBlockPosBelowThatAffectsMyMovement();
            mouthful = BeetleStone.lookOf(level, floor);
            playSound(RockBeetleModule.TEAR, 1, 1);
            crumbs(level, 25);
        } else if (hasMouthFull(tick) && tick % 6 == 2) {
            playSound(RockBeetleModule.CHEW, 1, 0.9F + 0.01F * tick);
            crumbs(level, 6);
        } else if (tick == SPEW.windUp()) {
            playSound(RockBeetleModule.SPEW, 1.2F, getVoicePitch());
            for (int i = 0; i < STONES; i++) {
                fling(level, SPEW, mouthful, Math.toRadians((i - (STONES - 1) / 2.0) * SPREAD), 1.1);
            }
            if (isRare() && isBare()) {
                // It has swallowed enough of it.
                entityData.set(DATA_BARE, false);
                playSound(RockBeetleModule.STRAIN, 1, 1.4F);
            }
        }
    }

    /** Whether it is chewing at this tick of {@link #SPEW}. */
    private static boolean hasMouthFull(int tick) {
        return tick >= MOUTHFUL && tick < SPEW.windUp();
    }

    /** Whether its belly glows with what it has just eaten. Works on both sides. */
    public boolean isFull() {
        return shownAttack() == SPEW && hasMouthFull(attackTicks());
    }

    /** Whether its back is bare, because it has burst its crystals. Works on both sides. */
    public boolean isBare() {
        return entityData.get(DATA_BARE);
    }

    /** Whether its crystals blaze, just before they burst or while it beats the ground with them. Works on both sides. */
    public boolean blazes() {
        return shownAttack() == SHATTER && attackTicks() >= BLAZES && attackTicks() < SHATTER.windUp()
                || shownAttack() == ROCKFALL && attackTicks() >= BLAZES && attackTicks() < ROCKFALL.windUp() + ROCKFALL.active();
    }

    /** Client: how large its crystals are, from 0 to 1. */
    public float crystals(float partialTicks) {
        return isBare() ? 0 : Math.min(1, (crystals + partialTicks) / GROWS_FOR);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) {
            crystals = isBare() ? 0 : Math.min(crystals + 1, GROWS_FOR);
        }
    }

    /** Sends a stone off from in front of it. @param angle to the left of its aim, in radians */
    private void fling(ServerLevel level, Attack attack, BlockState look, double angle, double startsAt) {
        Vec3 way = aim().yRot((float) angle);
        BeetleStone.fling(level, this, attack, look, position().add(way.scale(startsAt)).add(0, 0.45, 0), way);
    }

    private void crumbs(ServerLevel level, int amount) {
        Vec3 mouth = position().add(aim().scale(getBbWidth() / 2 + 0.4));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, mouthful), mouth.x, getY(0.4), mouth.z, amount, 0.25, 0.15, 0.25, 0.1);
    }

    /** One tick of a flight just above the ground. It ends at a wall, and before lava and the void. */
    private void fly(ServerLevel level, Attack attack) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().move(aim().scale(0.7)).inflate(0.1, 0, 0.1))) {
            strike(victim, attack);
        }
        if (hasLanded || horizontalCollision && getDeltaMovement().horizontalDistance() < RUSH_SPEED / 2
                || Abyss.isBelow(level, position().add(aim().scale(getBbWidth() / 2 + RUSH_SPEED * 2)))) {
            hasLanded = true;
            stopAfter(true);
            return;
        }
        dash(RUSH_SPEED);
    }

    /** It doesn't slide on after a flight, which would carry it over an edge. */
    private void stopAfter(boolean isOver) {
        if (isOver) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
        }
    }

    /** The heap is what the ground is made of. If it ends up against a wall, the beetle runs into its own stones. */
    private void tickBulldoze(ServerLevel level, int tick) {
        if (tick == 5) {
            mouthful = BeetleStone.lookOf(level, getBlockPosBelowThatAffectsMyMovement());
            playSound(RockBeetleModule.TEAR, 1.2F, 0.7F);
            crumbs(level, 25);
        }
        if (!BULLDOZE.isActive(tick)) {
            stopAfter(tick == BULLDOZE.windUp() + BULLDOZE.active());
            return;
        }
        LivingEntity target = getTarget();
        if (target != null) {
            turnAim(target.position(), SHOVE_TURN);
        }
        Vec3 heap = position().add(aim().scale(HEAP_AHEAD));
        if (tick % 2 == 0 && onGround()) {
            for (int i = -1; i <= 1; i++) {
                Vec3 at = heap.add(aim().yRot(Mth.HALF_PI).scale(i * 0.75)).add(aim().scale(i == 0 ? 0.3 : 0));
                Show.of(this, Show.Kind.SPIKE, at, random.nextInt(360), 9).size(1.5 + random.nextFloat() * 0.4).wide(random.nextInt(20)).block(mouthful).appear();
            }
        }
        if (tick % 5 == 0) {
            playSound(RockBeetleModule.POUND, 0.8F, 0.6F);
            crumbs(level, 10);
        }
        strikeAround(heap, HEAP_RADIUS, BULLDOZE);
        boolean isRammed = horizontalCollision && getDeltaMovement().horizontalDistance() < SHOVE_SPEED / 2;
        if (isRammed && openByChance(RAMMED)) {
            playSound(RockBeetleModule.CHOKE, 1.2F, 1);
        } else if (isRammed || Abyss.isBelow(level, heap.add(aim()))) {
            stopAfter(true);
            endEarly();
        } else {
            dash(SHOVE_SPEED);
        }
    }

    private void tickRampage(ServerLevel level, int tick) {
        if (tick == 4 || tick == 34 || tick == 56) {
            playSound(RockBeetleModule.WINGS, 1.2F, 0.85F);
        }
        int since = tick - RAMPAGE.windUp();
        if (since < 0 || since > RAMPAGE.active()) {
            return;
        }
        int inLeg = since % LEG_AND_TURN;
        if (inLeg == 0) {
            hasLanded = false;
            // Whoever was hit by the last one can be hit by this one too.
            nextStrike();
        }
        if (inLeg < LEG && since < RAMPAGE.active()) {
            fly(level, RAMPAGE);
            return;
        }
        stopAfter(inLeg == LEG);
        LivingEntity target = getTarget();
        // The same fixed aim before each of them as before the first.
        if (target != null && inLeg < LEG_AND_TURN - AIM_LOCK) {
            turnAim(aimedPlace(RAMPAGE, target), turnSpeed() * 1.5F);
        }
        if (inLeg == LEG) {
            playSound(RockBeetleModule.SNAP, 1, 0.9F);
        }
    }

    private void tickRockfall(ServerLevel level, int tick) {
        int since = tick - ROCKFALL.windUp();
        if (tick == 4) {
            playSound(RockBeetleModule.STRAIN, 1.2F, 0.8F);
        }
        if (!ROCKFALL.isActive(tick) || since % WAVE_EVERY != 0) {
            return;
        }
        playSound(RockBeetleModule.POUND, 1.5F, 0.9F);
        Vec3 fists = position().add(aim().scale(1.2));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()), fists.x, getY() + 0.1, fists.z, 25, 0.5, 0.05, 0.5, 0.1);
        LivingEntity target = getTarget();
        if (target == null) {
            return;
        }
        nextStrike();
        // By turns where the target is and where it is going, so neither standing still nor running straight on is safe.
        loosen(level, since / WAVE_EVERY % 2 == 0 ? target.position() : ahead(target, BeetleStone.HANGS + 8));
        float angle = random.nextFloat() * Mth.TWO_PI;
        loosen(level, target.position().add(new Vec3(2.5 + random.nextDouble() * (SCATTER - 2.5), 0, 0).yRot(angle)));
    }

    /** Lets a stone fall on this place from the ceiling, or from high up if there is none. */
    private void loosen(ServerLevel level, Vec3 place) {
        Vec3 from = place.add(0, 1, 0);
        BlockHitResult floor = clip(level, from, from.add(0, -5, 0));
        if (floor.getType() == HitResult.Type.MISS || floor.isInside()) {
            // A drop, or the inside of a wall.
            return;
        }
        Vec3 ground = floor.getLocation();
        BlockHitResult ceiling = clip(level, from, ground.add(0, HIGHEST_CEILING, 0));
        boolean hasCeiling = ceiling.getType() == HitResult.Type.BLOCK;
        double height = (hasCeiling ? ceiling.getLocation().y - ground.y : HIGHEST_CEILING) - BeetleStone.BIG;
        BlockState look = hasCeiling ? BeetleStone.lookOf(level, ceiling.getBlockPos()) : BeetleStone.lookOf(level, floor.getBlockPos());
        BeetleStone.drop(level, this, ROCKFALL, look, ground, Math.max(1, height));
    }

    private BlockHitResult clip(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
    }

    private void tickShatter(ServerLevel level, int tick) {
        if (tick == 8) {
            playSound(RockBeetleModule.STRAIN, 1.2F, 1.2F);
        } else if (tick == SHATTER.windUp()) {
            playSound(RockBeetleModule.SHATTER, 1.5F, 1);
            entityData.set(DATA_BARE, true);
            for (double angle = 0; angle < 360; angle += CRYSTALS_APART) {
                fling(level, SHATTER, Blocks.DIAMOND_BLOCK.defaultBlockState(), Math.toRadians(angle), 0.8);
            }
        }
    }

    /** A flying stone has reached somebody. @return whether that stops it */
    boolean stoneHits(LivingEntity victim, BeetleStone stone, Attack attack) {
        if (!mayStrike(victim)) {
            return false;
        }
        strike(victim, attack, stoneSource(stone));
        return true;
    }

    /** One from the ceiling has reached the ground. */
    void stoneLands(BeetleStone stone, Attack attack) {
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, stone.getBoundingBox().inflate(BeetleStone.LANDS_WITHIN, 1, BeetleStone.LANDS_WITHIN))) {
            Vec3 to = victim.position().subtract(stone.position());
            if (to.horizontalDistance() <= BeetleStone.LANDS_WITHIN + victim.getBbWidth() / 2) {
                strike(victim, attack, stoneSource(stone));
            }
        }
    }

    private DamageSource stoneSource(BeetleStone stone) {
        return isHelper() ? strikeSource() : damageSources().mobProjectile(stone, this);
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == RUSH || attack == RAMPAGE || attack == BULLDOZE) {
            toss(victim, aim(), THROW);
        } else if (attack == BITE) {
            // Not into lava behind it either: then it only goes up and comes down again.
            toss(victim, aim().scale(-1), HEAVE);
            Targets.lift(victim, HEAVE_HEIGHT);
        }
    }

    // The trick

    /** Hit in the face with its mouth full, it swallows the wrong way. No arrow gets through the heap that it shoves. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (currentAttack() == BULLDOZE && BULLDOZE.isActive(attackTicks()) && source.getDirectEntity() instanceof Projectile && isInTheFace(source)) {
            // It is stuck in the heap.
            playSound(RockBeetleModule.POUND, 0.6F, 1.4F);
            return false;
        }
        boolean chews = currentAttack() == SPEW && hasMouthFull(attackTicks());
        boolean isHurt = super.hurtServer(level, source, damage);
        if (isHurt && chews && isInTheFace(source) && open(CHOKES)) {
            noMealBefore = tickCount + LOST_ITS_APPETITE;
            playSound(RockBeetleModule.CHOKE, 1.2F, 1);
            crumbs(level, 40);
        }
        return isHurt;
    }

    private boolean isInTheFace(DamageSource source) {
        Vec3 from = source.getSourcePosition();
        if (from == null || source.getEntity() == null) {
            return false;
        }
        Vec3 to = from.subtract(position()).multiply(1, 0, 1);
        return to.normalize().dot(aim()) >= IN_THE_FACE;
    }

    /** It has wings, short as they are. */
    @Override
    public boolean causeFallDamage(double distance, float factor, DamageSource source) {
        return false;
    }

    // Sounds

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(RockBeetleModule.STEP, 0.3F, 1);
    }
}

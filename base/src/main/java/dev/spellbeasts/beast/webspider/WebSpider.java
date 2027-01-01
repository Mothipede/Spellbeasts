package dev.spellbeasts.beast.webspider;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.GroundMark;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.Abyss;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Catches its target on a {@link SilkThread} and hauls it in to be bitten. It leans back with all its weight for that, so when
 * the thread is cut it falls on its back and lies open. In between it lays webs and pounces. As soon as its target is stuck in one
 * of the webs, it comes down on that place with all its weight.
 */
public final class WebSpider extends BeastEntity {
    static final Attack BITE = new Attack("bite", 12, 3, 13, 1.9F, 12);
    static final Attack POUNCE = new Attack("pounce", 16, 10, 18, 9, 14);
    /** The damage is that of the bite at the end. Nearly all of the active part is hauling. */
    static final Attack SNARE = new Attack("snare", 18, 70, 16, 15, 18);
    static final Attack WEB = new Attack("web", 14, 2, 14, 14, 0);
    /** A ring of webs that come down all round its target. */
    static final Attack NET = new Attack("net", 20, 4, 16, 14, 0);
    /** Only a rare one has these two: stabs with the hooks on its front legs, and the young out of its eggs. */
    static final Attack FLURRY = new Attack("flurry", 16, 30, 18, 2.7F, 9);
    static final Attack BROOD = new Attack("brood", 26, 4, 20, 16, 0);

    private static final int REST = 24;
    private static final int WEAK_REST = 12;
    private static final double BITE_RANGE = 2.9;
    private static final double POUNCE_FROM = 3;
    private static final double POUNCE_SPEED = POUNCE.reach() / POUNCE.active();
    private static final double POUNCE_RISE = 0.38;
    private static final int POISON_TICKS = 80;

    // The leap onto somebody in a web. A mark shows the place from the first tick on.

    private static final float CRASH_RADIUS = 2.6F;
    private static final double CRASH_FROM = 14;
    private static final int CRASH_TICKS = POUNCE.windUp() + POUNCE.active() - 1;
    /** From one pounce to the next leap of this kind, so that there is time to get out of a whole ring of webs. */
    private static final int CRASH_INTERVAL = 80;
    /** So long after the last touch it still knows that somebody is stuck. */
    private static final int FEELS_FOR = 40;

    // The thread. Speeds are blocks a tick.

    private static final double SNARE_FROM = 4.5;
    private static final int SNARE_INTERVAL = 200;
    private static final double THREAD_SPEED = 1.5;
    /** From the catch until it starts to haul: time to see what has happened. */
    private static final int HAULS_AFTER = 10;
    private static final double HAUL_SPEED = 0.36;
    /** So near to its body it bites. */
    private static final double HAULED_IN = 1.6;
    private static final int CUT_OPEN = 70;

    private static final int WEB_INTERVAL = 130;
    private static final int WEB_FLIES = 16;
    /** Where the balls of the net come down, in blocks from its target. */
    private static final double NET_RADIUS = 2.8;
    private static final int NET_WEBS = 5;
    private static final int NET_INTERVAL = 300;

    private static final double FLURRY_RANGE = 4;
    private static final int FLURRY_INTERVAL = 160;
    /** Ticks from stab to stab. The first one is in the first active tick, as in the animation. */
    private static final int STAB_EVERY = 6;
    private static final double FLURRY_SPEED = 0.16;
    private static final float FLURRY_TURN = 5;
    private static final double FLURRY_STOPS = 2;

    private static final int YOUNG = 3;
    private static final int BROOD_INTERVAL = 500;

    /** Whether its eggs have hatched. It takes until {@link #broodAgainAt} to lay more. */
    private static final EntityDataAccessor<Boolean> DATA_EGGS_HATCHED = SynchedEntityData.defineId(WebSpider.class, EntityDataSerializers.BOOLEAN);

    /** Server only, like everything below. */
    private @Nullable SilkThread thread;
    /** Since when the thread has held someone, as the tick of the attack, or -1. */
    private int caughtAt;
    private long broodAgainAt;
    private final List<Mob> young = new ArrayList<>();
    /** Until when it thinks that its target is stuck in a web. */
    private long stuckUntil;
    /** Where this {@link #POUNCE} comes down with all its weight, or null for a usual one. */
    private @Nullable Vec3 crashesOn;
    /** Which way round it circles: 1 or -1. */
    private int side = 1;

    public WebSpider(EntityType<? extends WebSpider> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_EGGS_HATCHED, false);
    }

    /** Whether it carries eggs. Works on both sides. */
    public boolean hasEggs() {
        return !entityData.get(DATA_EGGS_HATCHED);
    }

    /** Whether there is silk in it on its way out: its mark lights up. Works on both sides. */
    public boolean isSpinning() {
        Attack shown = shownAttack();
        return (shown == SNARE || shown == WEB || shown == NET) && attackTicks() < shown.windUp() + shown.active();
    }

    /** There are new eggs, but they are only seen between two attacks, not in the middle of the one in which they hatch. */
    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (!hasEggs() && currentAttack() == null && level.getGameTime() >= broodAgainAt) {
            entityData.set(DATA_EGGS_HATCHED, false);
        }
        if (getTarget() != null && canCrashOn(getTarget())) {
            stuckUntil = 0;
            crashesOn = getTarget().position();
            startAttack(POUNCE);
        }
    }

    /** One of its webs tells it that this creature is in it. */
    void feel(LivingEntity victim) {
        if (victim == getTarget()) {
            stuckUntil = level().getGameTime() + FEELS_FOR;
        }
    }

    /** Whether its target is stuck, so that this has to be its next attack. It doesn't even rest before it. */
    private boolean canCrashOn(LivingEntity target) {
        return level().getGameTime() < stuckUntil && currentAttack() == null && !isOpen() && onGround() && target.onGround()
                && distanceTo(target) < CRASH_FROM && hasRested(POUNCE, CRASH_INTERVAL) && getSensing().hasLineOfSight(target)
                && !Abyss.isOnTheWay(level(), position(), target.position().subtract(position()), distanceTo(target));
    }

    // Choosing

    /**
     * It bites who is near, a rare one with the hooks of its legs if they stay there. It hauls in, webs or jumps at the
     * others, and sends its young after whoever keeps away.
     */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        crashesOn = null;
        boolean sees = getSensing().hasLineOfSight(target);
        boolean canDoMore = isRare() && !isHelper() && sees;
        boolean canPounce = sees && distance > POUNCE_FROM && distance < POUNCE.reach() && onGround()
                && !Abyss.isOnTheWay(level(), position(), target.position().subtract(position()), POUNCE.reach());
        Attack next = choose()
                .add(distance < BITE_RANGE, BITE, 3)
                .add(canPounce, POUNCE, 3)
                .add(sees && distance > SNARE_FROM && distance < SNARE.reach() - 1 && hasRested(SNARE, SNARE_INTERVAL), SNARE, isKeptAway() ? 8 : 5)
                .add(sees && !isHelper() && distance > 4 && distance < WEB.reach() && hasRested(WEB, WEB_INTERVAL), WEB, 3)
                .add(canDoMore && distance < FLURRY_RANGE && hasRested(FLURRY, FLURRY_INTERVAL), FLURRY, isCrowded() ? 9 : 4)
                .add(sees && !isHelper() && distance > 4 && distance < NET.reach() && hasRested(NET, NET_INTERVAL), NET, 4)
                .add(canDoMore && distance < 14 && hasEggs() && level().getGameTime() >= broodAgainAt && young.stream().noneMatch(Entity::isAlive),
                        BROOD, isKeptAway() ? 6 : 3)
                .pick();
        if (next == BROOD) {
            broodAgainAt = level().getGameTime() + BROOD_INTERVAL;
        }
        return next;
    }

    @Override
    protected int restAfter(Attack attack) {
        return isWeak() ? WEAK_REST : REST;
    }

    /** Someone out of reach on a pillar can still be pulled down. */
    @Override
    protected boolean canReach(LivingEntity target) {
        return distanceTo(target) < SNARE.reach() - 1 && getSensing().hasLineOfSight(target) || super.canReach(target);
    }

    /** Scuttles round its target, now one way and now the other, and comes nearer if it is far or can't see it. */
    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (isHelper() || isWeak() || distance > 8 || !getSensing().hasLineOfSight(target)) {
            walkTo(target, 1.1);
        } else if (getNavigation().isDone() && tickCount % 5 == 0) {
            Vec3 out = position().subtract(target.position()).multiply(1, 0, 1).normalize();
            Vec3 next = target.position().add(out.yRot(side * Mth.PI / 3).scale(5));
            // Whoever won't leave it alone has to run after it.
            if (getRandom().nextInt(3) == 0 || !getNavigation().moveTo(next.x, next.y, next.z, isCrowded() ? 1.4 : 1.1)) {
                side = -side;
            }
        }
    }

    // Attacks

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == BITE) {
            tickBite(tick);
        } else if (attack == POUNCE) {
            tickPounce(level, tick);
        } else if (attack == SNARE) {
            tickSnare(level, tick);
        } else if (attack == WEB) {
            tickWeb(level, tick);
        } else if (attack == FLURRY) {
            tickFlurry(tick);
        } else if (attack == NET) {
            tickNet(level, tick);
        } else {
            tickBrood(level, tick);
        }
    }

    private void tickBite(int tick) {
        if (tick == 0) {
            playSound(WebSpiderModule.HISS, 1, 1.1F);
        } else if (tick == BITE.windUp()) {
            playSound(WebSpiderModule.BITE, 1, 1);
        }
        if (BITE.isActive(tick)) {
            strikeInFront(BITE, 100);
        }
    }

    private void tickPounce(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(WebSpiderModule.CROUCH, 1.2F, 1);
            if (crashesOn != null) {
                GroundMark.place(this, POUNCE, GroundMark.Style.DUST, crashesOn, CRASH_RADIUS, CRASH_TICKS).fillFor(CRASH_TICKS);
            }
        }
        if (crashesOn != null) {
            tickCrash(level, crashesOn, tick);
        } else if (POUNCE.isActive(tick)) {
            if (tick == POUNCE.windUp()) {
                playSound(WebSpiderModule.LEAP, 1.2F, 1);
                setDeltaMovement(0, POUNCE_RISE, 0);
            }
            dash(POUNCE_SPEED);
            boolean hasHit = false;
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox())) {
                hasHit |= strike(victim, POUNCE);
            }
            if (hasHit) {
                setDeltaMovement(getDeltaMovement().multiply(0.2, 1, 0.2));
                endEarly();
            }
        }
    }

    /** It lands on the mark, and hits everyone on it at once. That tears the webs there as well. */
    private void tickCrash(ServerLevel level, Vec3 place, int tick) {
        Vec3 way = place.subtract(position());
        if (tick == POUNCE.windUp()) {
            playSound(WebSpiderModule.LEAP, 1.5F, 0.8F);
            setDeltaMovement(0, POUNCE_RISE + way.y / POUNCE.active(), 0);
        }
        if (POUNCE.isActive(tick)) {
            turnAim(place, 180);
            dash(way.horizontalDistance() / (CRASH_TICKS - tick + 1));
        }
        if (tick == CRASH_TICKS) {
            setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
            // A wall may have stopped it.
            if (way.horizontalDistance() < CRASH_RADIUS) {
                strikeAround(place, CRASH_RADIUS, POUNCE);
                playSound(SoundEvents.MACE_SMASH_GROUND, 1, 0.8F);
                level.sendParticles(ParticleTypes.POOF, place.x, place.y + 0.2, place.z, 30, CRASH_RADIUS / 2, 0.1, CRASH_RADIUS / 2, 0.05);
                level.getEntitiesOfClass(SilkWeb.class, AABB.ofSize(place, 2 * CRASH_RADIUS, 2, 2 * CRASH_RADIUS), SilkWeb::isSpread).forEach(SilkWeb::tear);
            }
        }
    }

    /**
     * The thread goes where its target will be. The webs are thrown there too, see {@link #tickWeb}. The spider is so wide that a
     * pounce aimed just as well could hardly be dodged, so it only half counts its own flight.
     */
    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == POUNCE ? AIM_LOCK + distance / POUNCE_SPEED / 2 : attack == SNARE ? AIM_LOCK + distance / THREAD_SPEED : 0;
    }

    @Override
    protected Vec3 aimedPlace(Attack attack, LivingEntity target) {
        return attack == POUNCE && crashesOn != null ? crashesOn : super.aimedPlace(attack, target);
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == BITE || attack == SNARE) {
            victim.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS), this);
        }
    }

    // The thread

    private void tickSnare(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(WebSpiderModule.REAR, 1.5F, 1);
            caughtAt = -1;
        } else if (tick == SNARE.windUp()) {
            playSound(WebSpiderModule.THREAD, 1.5F, 1);
            thread = SilkThread.shoot(level, this, throwAt(getTarget()), Mth.ceil(SNARE.reach() / THREAD_SPEED));
        } else if (SNARE.isActive(tick)) {
            LivingEntity victim = thread == null || thread.isRemoved() ? null : thread.held();
            if (victim != null) {
                haul(victim, tick);
            } else if (thread == null || thread.isRemoved() || caughtAt >= 0) {
                // It has missed, or whoever it held is gone.
                letGo();
                endEarly();
            }
        } else if (tick == SNARE.windUp() + SNARE.active()) {
            letGo();
        }
    }

    /** Along the aim, which no longer turns, but as steep as it has to be. */
    private Vec3 throwAt(@Nullable LivingEntity target) {
        double rise = 0;
        if (target != null) {
            Vec3 way = SilkThread.chestOf(target, 1).subtract(SilkThread.handOf(this, 1));
            rise = way.y / Math.max(1, way.horizontalDistance());
        }
        return aim().add(0, rise, 0).normalize().scale(THREAD_SPEED);
    }

    /** One tick with someone on the thread. */
    private void haul(LivingEntity victim, int tick) {
        if (caughtAt < 0) {
            caughtAt = tick;
        }
        Vec3 way = position().subtract(victim.position());
        // Round a corner it chafes through. And nobody is hauled through lava or over a cliff: then the bite is lost.
        if (!victim.isAlive() || !hasLineOfSight(victim)
                || (tick - caughtAt) % 5 == 0 && way.horizontalDistance() > 2 && Abyss.isOnTheWay(level(), victim.position(), way, way.horizontalDistance() - 2)) {
            letGo();
            endEarly();
            return;
        }
        turnAim(victim.position(), 10);
        if (tick - caughtAt < HAULS_AFTER) {
            return;
        }
        if ((tick - caughtAt) % 12 == 0) {
            playSound(WebSpiderModule.TAUT, 1, 0.8F + (tick - caughtAt) * 0.008F);
        }
        double gap = way.horizontalDistance() - (getBbWidth() + victim.getBbWidth()) / 2;
        if (gap < HAULED_IN && Math.abs(way.y) < 2.5) {
            playSound(WebSpiderModule.BITE, 1.2F, 0.9F);
            strike(victim, SNARE);
            letGo();
            endEarly();
        } else if (victim instanceof Player || Targets.canControl(victim)) {
            pull(victim, way);
        }
    }

    /** Drags them along the ground, up over whatever they bump into, and out of the air. */
    private static void pull(LivingEntity victim, Vec3 way) {
        Vec3 flat = way.multiply(1, 0, 1).normalize().scale(HAUL_SPEED);
        double up = way.y > 1 ? 0.3 : victim.horizontalCollision && victim.onGround() ? 0.42 : Math.min(victim.getDeltaMovement().y, 0.1);
        victim.setDeltaMovement(flat.x, up, flat.z);
        // Players move themselves, so they have to be told.
        victim.syncVelocity = true;
    }

    private void letGo() {
        if (thread != null) {
            thread.discard();
            thread = null;
        }
    }

    /** Whether it still has this thread in its legs. */
    boolean isHauling(SilkThread other) {
        return isAlive() && !isRemoved() && thread == other && currentAttack() == SNARE;
    }

    /** Somebody has cut the thread that it was pulling at. */
    void threadCut(SilkThread cut) {
        if (thread != cut) {
            return;
        }
        thread = null;
        setDeltaMovement(aim().scale(-0.35).add(0, 0.25, 0));
        if (!open(CUT_OPEN)) {
            // It was open a moment ago. The thread is lost all the same.
            stopAttack();
        }
    }

    /** Whether its silk sticks to this creature. */
    boolean canCatch(Entity entity) {
        return entity instanceof LivingEntity victim && mayStrike(victim) && !young.contains(victim);
    }

    // Webs

    private void tickWeb(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(WebSpiderModule.SPIN, 1, 1);
        } else if (tick == WEB.windUp() && getTarget() != null) {
            playSound(WebSpiderModule.THREAD, 1, 1.3F);
            // One where its target is going, and one at its feet, so that neither running nor standing gets past both.
            SilkWeb.fling(level, this, spinneret(), ahead(getTarget(), WEB_FLIES + 6), WEB_FLIES);
            SilkWeb.fling(level, this, spinneret(), getTarget().position(), WEB_FLIES);
        }
    }

    private void tickNet(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(WebSpiderModule.SPIN, 1.5F, 0.8F);
        } else if (tick == NET.windUp() && getTarget() != null) {
            playSound(WebSpiderModule.THREAD, 1.5F, 0.9F);
            Vec3 middle = getTarget().position();
            float turn = getRandom().nextFloat() * Mth.TWO_PI;
            for (int i = 0; i < NET_WEBS; i++) {
                Vec3 to = middle.add(new Vec3(NET_RADIUS, 0, 0).yRot(turn + i * Mth.TWO_PI / NET_WEBS));
                SilkWeb.fling(level, this, spinneret(), to, WEB_FLIES + 4);
            }
        }
    }

    /** The end of its raised abdomen. */
    private Vec3 spinneret() {
        return position().add(0, getBbHeight() * 1.7, 0);
    }

    // Stabs, nets and young

    private void tickFlurry(int tick) {
        if (tick == 0) {
            playSound(WebSpiderModule.HISS, 1.5F, 0.8F);
        }
        if (!FLURRY.isActive(tick)) {
            return;
        }
        if (getTarget() != null) {
            turnAim(getTarget().position(), FLURRY_TURN);
        }
        // Not right over them, or the last stabs would come down behind them.
        boolean isNear = getTarget() != null && distanceTo(getTarget()) < FLURRY_STOPS;
        if (!isNear && !Abyss.isOnTheWay(level(), position(), aim(), 1)) {
            dash(FLURRY_SPEED);
        }
        // A leg needs two ticks to come down.
        if ((tick - FLURRY.windUp()) % STAB_EVERY == 2) {
            nextStrike();
            playSound(WebSpiderModule.STAB, 1, 0.9F + getRandom().nextFloat() * 0.2F);
            strikeInFront(FLURRY, 80);
        }
    }

    private void tickBrood(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(WebSpiderModule.BROOD, 1.5F, 1);
        } else if (tick == BROOD.windUp()) {
            level.sendParticles(ParticleTypes.POOF, getX(), getY(0.5), getZ(), 20, 0.8, 0.3, 0.8, 0.02);
            young.clear();
            entityData.set(DATA_EGGS_HATCHED, true);
            for (int i = 0; i < YOUNG; i++) {
                hatch(level, i);
            }
        }
    }

    /** One of its young: a cave spider that is there only as long as its mother. */
    private void hatch(ServerLevel level, int number) {
        Mob small = EntityTypes.CAVE_SPIDER.create(level, EntitySpawnReason.REINFORCEMENT);
        if (small == null) {
            return;
        }
        Vec3 out = aim().yRot(Mth.PI + (number - 1) * 0.9F);
        small.snapTo(getX(), getY(0.3), getZ(), (float) Math.toDegrees(Mth.atan2(-out.x, out.z)), 0);
        small.setDeltaMovement(out.x * 0.35, 0.3, out.z * 0.35);
        small.setTarget(getTarget());
        level.addFreshEntity(small);
        young.add(small);
    }

    /** Dead, caught or unloaded: its young go with it. The silk notices by itself. */
    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        young.forEach(Entity::discard);
        young.clear();
    }

    // Moving

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    /** It walks up walls, as spiders do, but not in the middle of an attack. */
    @Override
    public boolean onClimbable() {
        return level() instanceof ServerLevel ? horizontalCollision && currentAttack() == null && !isOpen() : super.onClimbable();
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 speed) {
        if (!state.is(Blocks.COBWEB)) {
            super.makeStuckInBlock(state, speed);
        }
    }

    // Sounds

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(WebSpiderModule.STEP, 0.3F, 0.9F + getRandom().nextFloat() * 0.2F);
    }
}

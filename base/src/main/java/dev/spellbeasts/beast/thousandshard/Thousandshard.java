package dev.spellbeasts.beast.thousandshard;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.GroundMark;
import dev.spellbeasts.beast.SpellBoss;
import dev.spellbeasts.boss.FloorLine;
import dev.spellbeasts.boss.MarkLook;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Thousandshard, the spell boss of the deep caves: a centipede out of whose back crystals grow. They armour it until it shoots
 * them off. Then they stand in the ground, and whoever keeps one of them between the two of them makes it bite into the crystal
 * and get stuck.
 */
public final class Thousandshard extends SpellBoss {
    static final Attack BITE = new Attack("bite", 16, 4, 16, 2, 9);
    static final Attack SLAM = new Attack("slam", 20, 4, 22, 10, 10);
    static final Attack COIL = new Attack("coil", 14, 8, 18, 3.2F, 8);
    /** It stays under the ground until the blow. */
    static final Attack BURROW = new Attack("burrow", 66, 6, 24, 2, 11);
    // These two hit by their own marks, wherever they are, so they have no reach.
    static final Attack VOLLEY = new Attack("volley", 24, 20, 16, 0, 7);
    static final Attack SING = new Attack("sing", 26, 4, 16, 0, 9);

    // The long body
    private static final int PIECES = 6;
    /** In blocks: to the first joint behind its middle, and from each joint to the next. As in the model. */
    private static final double PIECE = 10 / 16.0;
    /** The joints at which it can be hit. */
    private static final int[] HIT_AT = {1, 3, 5};

    // Bite
    private static final double LUNGE = 0.95;
    private static final double FANGS = 1.2;
    private static final int POISON = 80;
    static final int STUCK_FOR = 80;

    // Slam
    private static final int LINES = 5;
    private static final float BETWEEN_LINES = 26;
    private static final float LINE_WIDTH = 0.7F;
    private static final double SPROUTS_EVERY = 2.2;

    // Burrow
    /** From then on only its crystals can be seen, and from then on nothing any more: it is right under its mark. */
    private static final int UNDER_AT = 14;
    private static final int GOES_DEEP = 52;
    /** In blocks a tick, faster than anyone runs. Close to its target it slows down to this part of the way. */
    private static final double PLOUGHS = 0.42;
    private static final double FOLLOWS = 0.35;
    private static final float ERUPTION = 2.2F;

    // Volley
    static final int SHOTS = 6;
    private static final int SHOT_EVERY = 3;
    private static final int FALLS_FOR = 24;
    private static final float SHOT_RADIUS = 1.5F;
    /** Closer to its middle than this none of them stays in the ground, because it stands there itself. */
    private static final double FREE = 1.8;
    /** Its crystals have grown again after this, if it didn't sing before. */
    private static final int REGROWS = 16 * 20;

    // Sing
    private static final float BURST_RADIUS = 2.6F;
    private static final int SONG_PAUSE = 9 * 20;

    private static final double CLOSE = 4.5;
    private static final double BITES_FROM = 7;
    private static final double DIVES_FROM = 8;

    /** Whether the crystals of its back are gone. */
    private static final EntityDataAccessor<Boolean> DATA_BARE = SynchedEntityData.defineId(Thousandshard.class, EntityDataSerializers.BOOLEAN);

    public final Trail trail = new Trail(PIECES);
    private final List<TailPiece> tail = new ArrayList<>();
    private final List<StandingShard> shards = new ArrayList<>();
    /** Those that haven't landed yet. */
    private final List<StandingShard> falling = new ArrayList<>();
    private final List<GroundMark> marks = new ArrayList<>();
    private final List<FloorLine> lines = new ArrayList<>();
    private int bareFor;

    Thousandshard(EntityType<? extends Thousandshard> entityType, Level level) {
        super(entityType, level);
    }

    /** Many small hard feet instead of heavy ones. */
    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        Blocks.POINTED_DRIPSTONE.defaultBlockState().getSounds(level()).stepSound().ifPresent(sound -> playSound(sound.value(), 0.5F, 0.7F + 0.2F * random.nextFloat()));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BARE, false);
    }

    /** Works on both sides. */
    public boolean isBare() {
        return entityData.get(DATA_BARE);
    }

    void setBare(boolean bare) {
        entityData.set(DATA_BARE, bare);
        bareFor = 0;
    }

    /** The crystals that stand in the ground, for the tests. */
    List<StandingShard> shards() {
        shards.removeIf(StandingShard::isRemoved);
        return shards;
    }

    /** Works on both sides. */
    public boolean isUnderground() {
        return shownAttack() == BURROW && attackTicks() >= UNDER_AT && attackTicks() < BURROW.windUp();
    }

    // The long body

    @Override
    public void tick() {
        super.tick();
        double length = PIECE * getScale();
        trail.follow(position().subtract(Vec3.directionFromRotation(0, yBodyRot).scale(length)), yBodyRot, length);
        if (level() instanceof ServerLevel && isAlive()) {
            tail.removeIf(TailPiece::isRemoved);
            while (tail.size() < HIT_AT.length) {
                tail.add(TailPiece.grow(this));
            }
            for (int i = 0; i < HIT_AT.length; i++) {
                // Under the ground nothing of it can be hit.
                tail.get(i).setPos(trail.end(HIT_AT[i] - 1).with(Direction.Axis.Y, getY() - (isUnderground() ? 4 : 0)));
            }
            if (isBare() && ++bareFor >= REGROWS) {
                setBare(false);
            }
        }
    }

    @Override
    public boolean isPickable() {
        return super.isPickable() && !isUnderground();
    }

    @Override
    public boolean isPushable() {
        return super.isPushable() && !isUnderground();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return !isUnderground() && super.hurtServer(level, source, damage);
    }

    /** The crystals of its back take most of a blow. */
    @Override
    protected float damageTaken(DamageSource source, float amount) {
        return super.damageTaken(source, amount) * (isOpen() || isBare() ? 1 : 0.65F);
    }

    // Choosing

    /** Up close it bites, and whips round once it is crowded. Its crystals come first, because the rest of the fight is about them. */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        boolean isSeen = hasLineOfSight(target);
        return choose()
                .add(isSeen && distance < BITES_FROM, BITE, 5)
                .add(distance < CLOSE && (isCrowded() || isAtItsBack(target)), COIL, 9)
                .add(isSeen && distance < SLAM.reach(), SLAM, 3)
                .add(isSeen && !isBare(), VOLLEY, shards().isEmpty() ? 6 : 2)
                .add(shards().size() >= 2 && hasRested(SING, SONG_PAUSE), SING, 5)
                .add(canDive() && (distance > DIVES_FROM || !isSeen || hasRested(BURROW, SONG_PAUSE)), BURROW, isKeptAway() ? 9 : 3)
                .pick();
    }

    private boolean canDive() {
        return onGround();
    }

    @Override
    protected int restAfter(Attack attack) {
        return isWeak() ? 12 : attack == BITE ? 18 : 28;
    }

    @Override
    protected float turnSpeed() {
        Attack attack = currentAttack();
        return attack == COIL || attack == SING || attack == BURROW && (attackTicks() < UNDER_AT || attackTicks() >= GOES_DEEP) ? 0 : 14;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == BITE ? AIM_LOCK + distance / LUNGE : AIM_LOCK;
    }

    // Attacking

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == BITE) {
            tickBite(level, tick);
        } else if (attack == SLAM) {
            tickSlam(level, tick);
        } else if (attack == COIL) {
            tickCoil(tick);
        } else if (attack == BURROW) {
            tickBurrow(level, tick);
        } else if (attack == VOLLEY) {
            tickVolley(level, tick);
        } else {
            tickSong(level, tick);
        }
    }

    private void tickBite(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(ThousandshardModule.HISS, 1.5F, 1);
        } else if (tick == BITE.windUp()) {
            playSound(ThousandshardModule.SNAP, 2, 1);
        }
        if (BITE.isActive(tick)) {
            AABB fangs = getBoundingBox().inflate(0.1, 0, 0.1).expandTowards(aim().scale(FANGS + LUNGE));
            double prey = getTarget() == null ? Double.MAX_VALUE : distanceTo(getTarget());
            for (StandingShard shard : shards()) {
                // Only one that is in its way. Who stands in front of a crystal gets bitten.
                if (distanceTo(shard) < prey && shard.getBoundingBox().intersects(fangs)) {
                    // Its own crystal is the one thing it can't bite through.
                    dash(0);
                    shard.shatter(level);
                    open(STUCK_FOR);
                    return;
                }
            }
            strikeInFront(BITE, 100);
            dash(isEdgeAhead(LUNGE, 1, 3) ? 0 : LUNGE);
        } else if (tick == BITE.windUp() + BITE.active()) {
            dash(0);
        }
    }

    /** Lines of crystal run out from where its head comes down. Between them it is safe. */
    private void tickSlam(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(ThousandshardModule.HISS, 2, 1);
        }
        if (tick == SLAM.windUp() - AIM_LOCK) {
            lines.clear();
            for (int i = 0; i < LINES; i++) {
                Vec3 way = aim().yRot((i - LINES / 2) * BETWEEN_LINES * Mth.DEG_TO_RAD);
                Vec3 from = position().add(way.scale(1.2));
                lines.add(FloorLine.draw(this, MarkLook.CRYSTAL, from, wayTo(from, way, SLAM.reach()), LINE_WIDTH, AIM_LOCK + 2));
            }
        } else if (tick == SLAM.windUp() + 2) {
            playSound(ThousandshardModule.SLAM_SOUND, 2, 1);
            kickUpDust(level, position(), 30);
            for (FloorLine line : lines) {
                Vec3 along = Vec3.directionFromRotation(0, line.getYRot());
                for (double at = 1; at < line.length(); at += SPROUTS_EVERY) {
                    StandingShard.grow(this, floor(line.position().add(along.scale(at))), true);
                }
            }
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SLAM.reach() + 2, 2, SLAM.reach() + 2))) {
                if (lines.stream().anyMatch(line -> line.covers(victim.position()))) {
                    strike(victim, SLAM, strikeSource());
                }
            }
            lines.forEach(FloorLine::discard);
        }
    }

    private void tickCoil(int tick) {
        if (tick == 0) {
            playSound(ThousandshardModule.RATTLE, 2, 1);
        } else if (tick == COIL.windUp()) {
            playSound(ThousandshardModule.WHIP, 2, 1);
        }
        if (COIL.isActive(tick)) {
            strikeInFront(COIL, 360);
        }
    }

    /** Dives in head first, ploughs after its target with only its crystals out of the ground, goes deep, and bursts out where it stopped. */
    private void tickBurrow(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 8) {
            playSound(ThousandshardModule.DIG, 2, 1);
        } else if (tick == UNDER_AT && target == null) {
            stopAttack();
            return;
        } else if (tick == GOES_DEEP) {
            marks.clear();
            marks.add(GroundMark.place(this, BURROW, GroundMark.Style.CRYSTAL, position(), ERUPTION, BURROW.windUp() - tick));
            marks.getFirst().fillFor(BURROW.windUp() - tick);
            playSound(ThousandshardModule.RATTLE, 1.2F, 0.7F);
        } else if (tick == BURROW.windUp()) {
            playSound(ThousandshardModule.ERUPT, 2, 1);
            playSound(ThousandshardModule.SNAP, 2, 1);
            throwUpGround(level);
            strikeAround(position(), ERUPTION, BURROW);
            // The floor bursts open round it, and what is left rolls away. Only the mark hurts.
            for (int i = 0; i < 9; i++) {
                Vec3 out = Vec3.directionFromRotation(0, i * 40);
                spike(position().add(out.scale(ERUPTION)), i * 40, 1.4 + random.nextFloat() * 1.2, 30);
            }
            wave(position(), 0, 180, ERUPTION + 2.5, 8, BURROW).hits(null).appear();
            marks.forEach(GroundMark::discard);
        }
        if (tick >= UNDER_AT && tick < GOES_DEEP) {
            if (target != null) {
                plough(level, target.position());
            }
            if (tick % 9 == 0) {
                playSound(ThousandshardModule.DIG, 1, 1.2F);
            }
            // The ground breaks up along its whole back, not only at its head.
            kickUpDust(level, position(), 10);
            for (int i = 0; i < PIECES && tick > UNDER_AT + 3 * i; i++) {
                kickUpDust(level, trail.end(i).with(Direction.Axis.Y, getY()), 3);
            }
        } else if (tick > 6 && tick < BURROW.windUp()) {
            kickUpDust(level, position(), 12);
        }
    }

    /** One tick of the way under the ground. It slides along walls instead of stopping at them. */
    private void plough(ServerLevel level, Vec3 to) {
        Vec3 way = to.subtract(position()).multiply(1, 0, 1);
        if (way.length() < 0.2) {
            return;
        }
        Vec3 step = way.scale(Math.min(PLOUGHS / way.length(), FOLLOWS));
        for (Vec3 next : List.of(step, new Vec3(step.x, 0, 0), new Vec3(0, 0, step.z))) {
            Vec3 place = floor(position().add(next));
            AABB room = getBoundingBox().move(place.subtract(position())).deflate(0.2, 0, 0.2).move(0, 0.1, 0);
            if (Math.abs(place.y - getY()) < 2.1 && level.noBlockCollision(this, room)) {
                setPos(place);
                return;
            }
        }
    }

    /** The ground it breaks through flies up in a ring round it. */
    private void throwUpGround(ServerLevel level) {
        kickUpDust(level, position(), 60);
        BlockState ground = getBlockStateOn();
        if (!ground.isAir()) {
            for (int i = 0; i < 40; i++) {
                Vec3 out = Vec3.directionFromRotation(0, i * 9);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX() + out.x * ERUPTION, getY() + 0.2, getZ() + out.z * ERUPTION,
                        0, out.x * 0.3, 1.2, out.z * 0.3, 0.6);
            }
        }
    }

    /** Its crystals fly up and come down one after another, the first ones on its target and the others round it. */
    private void tickVolley(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            marks.clear();
            falling.clear();
            playSound(ThousandshardModule.GRIND, 2, 1);
        } else if (tick == VOLLEY.windUp()) {
            playSound(ThousandshardModule.SHOOT, 2, 1);
            setBare(true);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState()),
                    getX(), getY() + 1.4, getZ(), 60, 1, 0.4, 1, 0.3);
        }
        for (int shot = 0; shot < SHOTS; shot++) {
            int falls = VOLLEY.windUp() + 2 + shot * SHOT_EVERY;
            if (tick == falls - FALLS_FOR + 1 && target != null) {
                Vec3 out = Vec3.directionFromRotation(0, random.nextFloat() * 360).scale(shot % 3 == 0 ? 0 : 2.5 + 2 * random.nextDouble());
                Vec3 middle = ahead(target, shot % 3 == 0 ? AIM_LOCK : 0);
                Vec3 at = out.lengthSqr() < 0.01 ? middle : wayTo(middle, out.normalize(), out.length());
                marks.add(GroundMark.place(this, VOLLEY, GroundMark.Style.CRYSTAL, floor(at), SHOT_RADIUS, FALLS_FOR));
            } else if (tick == falls + 1 - StandingShard.FALLS && shot < marks.size() && distanceToSqr(marks.get(shot).position()) > FREE * FREE) {
                falling.add(StandingShard.grow(this, marks.get(shot).position(), false));
            }
            if (tick == falls + 1 && shot < marks.size()) {
                nextStrike();
                GroundMark mark = marks.get(shot);
                strikeAround(mark.position(), mark.radius(), VOLLEY);
                falling.stream().filter(shard -> !shards.contains(shard) && shard.position().distanceToSqr(mark.position()) < 0.01).findFirst().ifPresent(shards::add);
                mark.playSound(ThousandshardModule.LAND, 1.5F, 1);
                mark.discard();
            }
        }
    }

    /** Every crystal in the ground rings and bursts, and those on its back grow again. */
    private void tickSong(ServerLevel level, int tick) {
        if (tick == 0) {
            marks.clear();
            playSound(ThousandshardModule.SING_SOUND, 3, 1);
            for (StandingShard shard : shards()) {
                shard.ring();
                marks.add(GroundMark.place(this, SING, GroundMark.Style.CRYSTAL, shard.position(), BURST_RADIUS, SING.windUp()));
            }
        } else if (tick == SING.windUp()) {
            for (GroundMark mark : marks) {
                // Whoever has smashed the crystal in time is safe there.
                if (shards().stream().anyMatch(shard -> shard.position().distanceToSqr(mark.position()) < 0.01)) {
                    strikeAround(mark.position(), mark.radius(), SING);
                }
                mark.discard();
            }
            List.copyOf(shards()).forEach(shard -> shard.shatter(level));
            setBare(false);
            playSound(ThousandshardModule.GRIND, 2, 1);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == BITE || attack == BURROW) {
            victim.addEffect(new MobEffectInstance(MobEffects.POISON, POISON), this);
        }
        if (attack == BURROW) {
            toss(victim, new Vec3(0, 1, 0), 0.9);
        } else if (attack == COIL) {
            toss(victim, victim.position().subtract(position()), 0.9);
        }
    }

    private void kickUpDust(ServerLevel level, Vec3 at, int amount) {
        BlockState ground = getBlockStateOn();
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.1, at.z, amount, 0.8, 0.1, 0.8, 0.1);
        }
    }
}

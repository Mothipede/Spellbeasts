package dev.spellbeasts.beast.stormheron;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.lightning.BoltRing;
import dev.spellbeasts.lightning.Lightning;
import dev.spellbeasts.lightning.LightningModule;
import dev.spellbeasts.util.Later;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Keeps its distance and calls lightning on its prey. A lightning rod sends the bolt back into it. */
public final class Stormheron extends BeastEntity {
    static final Attack CALL = new Attack("call", 30, 1, 20, 24, 10.5F);
    static final Attack THREE_STEPS = new Attack("call_triple", 24, 25, 24, 24, 6.5F);
    static final Attack SPEAR = new Attack("spear", 14, 4, 20, 4, 6.5F);

    /** Every third call is the three steps, from this level on. */
    private static final int THREE_STEPS_FROM_LEVEL = 3;
    /** The rings of the three steps appear with the three jerks of the crest, and strike with the three stabs of the beak. */
    private static final int FIRST_STEP = 4;
    private static final int BETWEEN_STEPS = 8;
    private static final int BETWEEN_BOLTS = 12;
    /** However fast the target rides or flies, a step is never further ahead than this. */
    private static final double FURTHEST_STEP = 10;

    /** Of a ring. Whoever stands with the middle of the body inside is hit. */
    private static final float RADIUS = 1.8F;

    private static final int CALL_EVERY = 70;
    private static final int WEAK_CALL_EVERY = 45;
    private static final int HELPER_CALL_EVERY = 60;

    private static final double NEAREST = 10;
    private static final double FURTHEST = 14;

    private static final int ROD_RANGE = 6;
    /** How close to the rod the bird must be for the charge to jump back. */
    private static final double JUMP_BACK_RANGE = 12;
    private static final int ROD_PAUSE = 10 * 20;
    private static final int STRUCK_DOWN = 80;

    private final List<BoltRing> rings = new ArrayList<>();
    /** Whether the ring of the current {@link #CALL} has stopped following the target. */
    private boolean ringStands;
    /** When each rod that caught a bolt works again, in game time. */
    private final Map<BlockPos, Long> restingRods = new HashMap<>();
    private int calls;

    public Stormheron(EntityType<? extends Stormheron> type, Level level) {
        super(type, level);
        // A wader: shallow water is as good as land.
        setPathfindingMalus(PathType.WATER, 0);
        setPathfindingMalus(PathType.WATER_BORDER, 0);
    }

    @Override
    public double getFluidJumpThreshold() {
        // It stands in water up to its belly instead of floating.
        return getBbHeight() * 0.45;
    }

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        boolean canCall = canCallOn(target);
        // A helper stays back and calls wherever it can.
        if ((!isHelper() || !canCall) && distance < SPEAR.reach() && hasLineOfSight(target)) {
            return SPEAR;
        }
        if (distance > CALL.reach() || !canCall) {
            return null;
        }
        boolean third = calls % 3 == 2 && beastLevel() >= THREE_STEPS_FROM_LEVEL;
        // Nobody can wade out of the first step in time.
        return third && !isHelper() && !target.isInWater() ? THREE_STEPS : CALL;
    }

    @Override
    protected int restAfter(Attack attack) {
        if (attack == SPEAR) {
            return super.restAfter(attack);
        }
        if (isHelper()) {
            return HELPER_CALL_EVERY - CALL.length();
        }
        return isWeak() ? 0 : CALL_EVERY - CALL.length();
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == SPEAR) {
            tickSpear(tick);
            return;
        }
        if (tick == 0) {
            calls++;
            rings.clear();
            playSound(StormheronModule.CALL_SOUND, 2, 1);
            playSound(StormheronModule.RUMBLE_SOUND, 0.6F, 1);
        }
        if (attack == CALL) {
            tickCall(level, tick);
        } else {
            tickThreeSteps(level, tick);
        }
    }

    private void tickSpear(int tick) {
        if (tick == SPEAR.windUp()) {
            playSound(StormheronModule.SPEAR_SOUND, 1, 1);
        }
        if (SPEAR.isActive(tick)) {
            strikeInFront(SPEAR, 35);
        }
    }

    /** One ring that follows the target, then stops, fills and is struck. */
    private void tickCall(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            if (target == null) {
                stopAttack();
                return;
            }
            rings.add(BoltRing.place(this, CALL, onGround(level, target.position()), RADIUS, CALL.windUp()));
            ringStands = false;
        }
        BoltRing ring = rings.getFirst();
        int left = CALL.windUp() - tick;
        if (left == 0) {
            land(level, ring, CALL);
        } else if (left > 0) {
            // In water it stops at once, because wading is half as fast as walking.
            boolean stops = left <= BoltRing.FILL || !isHelper() && target != null && target.isInWater();
            if (stops && !ringStands) {
                ringStands = true;
                ring.fillFor(left);
                warn(level, ring);
            }
            // Mobs don't step aside for a helper's bolt, but they walk, so its ring follows them to the end.
            if (target != null && (isHelper() || !ringStands)) {
                // A little behind the target, so running always helps.
                ring.setPos(onGround(level, ring.position().lerp(target.position(), 0.4)));
            }
        } else if (isWeak() && !isHelper() && tick == WEAK_CALL_EVERY - 1) {
            stopAttack();
        }
    }

    /** Three rings, each where the target will be if it just keeps going. */
    private void tickThreeSteps(ServerLevel level, int tick) {
        for (int step = 0; step < 3; step++) {
            int strikesAt = THREE_STEPS.windUp() + step * BETWEEN_BOLTS;
            if (tick == FIRST_STEP + step * BETWEEN_STEPS) {
                LivingEntity target = getTarget();
                if (target == null) {
                    // The rings that are there already go away with the attack.
                    stopAttack();
                    return;
                }
                int life = strikesAt - tick;
                BoltRing ring = BoltRing.place(this, THREE_STEPS, onGround(level, ahead(target, life)), RADIUS, life);
                rings.add(ring);
                warn(level, ring);
            } else if (tick == strikesAt) {
                nextStrike();
                land(level, rings.get(step), THREE_STEPS);
            }
        }
    }

    private static Vec3 ahead(LivingEntity target, int ticks) {
        Vec3 way = target.getKnownMovement().multiply(ticks, 0, ticks);
        double length = way.length();
        return target.position().add(length > FURTHEST_STEP ? way.scale(FURTHEST_STEP / length) : way);
    }

    /** What lightning from above would hit in this column: ground, roof or water. Leaves let it through. */
    private static Vec3 onGround(ServerLevel level, Vec3 at) {
        return new Vec3(at.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z)), at.z);
    }

    /** A click when a ring stands still, and sparks to the rod if one is going to catch the bolt. */
    private void warn(ServerLevel level, BoltRing ring) {
        ring.playSound(LightningModule.RING_SOUND, 1, 1);
        BlockPos rod = findRod(level, ring.position());
        if (rod != null) {
            Lightning.arc(level, ring.position(), Vec3.atCenterOf(rod));
        }
    }

    // The bolt

    private void land(ServerLevel level, BoltRing ring, Attack attack) {
        Vec3 at = ring.position();
        BlockPos rod = findRod(level, at);
        if (rod != null) {
            strikeRod(level, rod);
        } else {
            Lightning.strike(level, at);
            // A helper strikes in its owner's name.
            DamageSource source = isHelper() ? strikeSource() : ring.damage();
            AABB box = AABB.ofSize(at, RADIUS * 2, 6, RADIUS * 2);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, Stormheron::canCallOn)) {
                if (Mth.square(victim.getX() - at.x) + Mth.square(victim.getZ() - at.z) < Mth.square(RADIUS)) {
                    strike(victim, attack, source);
                }
            }
        }
        ring.discard();
    }

    /** The bolt goes into the rod instead, and from there into the bird if it stands too close. */
    private void strikeRod(ServerLevel level, BlockPos rod) {
        Vec3 tip = Vec3.atCenterOf(rod);
        Lightning.strike(level, tip);
        BlockState state = level.getBlockState(rod);
        if (state.getBlock() instanceof LightningRodBlock block) {
            // A redstone pulse, as from real lightning.
            block.onLightningStrike(state, level, rod);
        }
        restingRods.put(rod, level.getGameTime() + ROD_PAUSE);
        Later.run(ROD_PAUSE, () -> level.sendParticles(ParticleTypes.ELECTRIC_SPARK, tip.x, tip.y, tip.z, 12, 0.2, 0.4, 0.2, 0.05));
        if (position().distanceTo(tip) <= JUMP_BACK_RANGE) {
            Lightning.arc(level, tip, getEyePosition());
            open(STRUCK_DOWN);
        }
    }

    /** The nearest rod that would catch a bolt falling here, or null. */
    private @Nullable BlockPos findRod(ServerLevel level, Vec3 at) {
        if (isHelper()) {
            return null;
        }
        for (BlockPos pos : BlockPos.withinBoxByManhattanDistance(BlockPos.containing(at), ROD_RANGE, ROD_RANGE, ROD_RANGE)) {
            if (level.getBlockState(pos).is(BlockTags.LIGHTNING_RODS)
                    && Vec3.atCenterOf(pos).distanceTo(at) <= ROD_RANGE
                    && restingRods.getOrDefault(pos, 0L) <= level.getGameTime()
                    && level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) <= pos.getY() + 1) {
                return pos.immutable();
            }
        }
        return null;
    }

    /**
     * Whether a bolt from the sky would reach it. Leaves and up to three blocks of water don't help. High on a ladder or over
     * the edge of a pillar the bolt would land far below, so there it is out of reach like for any other beast.
     */
    private static boolean canCallOn(LivingEntity target) {
        BlockPos sky = target.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, target.blockPosition());
        double above = sky.getY() - target.getY();
        return above >= -2 && (above <= 1 || above <= 3 && !target.level().getFluidState(sky.below()).isEmpty());
    }

    @Override
    protected boolean canReach(LivingEntity target) {
        return canCallOn(target) && distanceTo(target) <= CALL.reach() || super.canReach(target);
    }

    // Moving

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (tickCount % 10 != 0) {
            return;
        }
        if (!canCallOn(target) || distance > CALL.reach()) {
            getNavigation().moveTo(target, 1);
        } else if (!isWeak() || distance > FURTHEST) {
            // Wades along a circle around the target, and hurries when the target comes closer.
            Vec3 out = position().subtract(target.position()).multiply(1, 0, 1).normalize();
            Vec3 next = target.position().add(out.yRot(getId() % 2 == 0 ? 0.35F : -0.35F).scale((NEAREST + FURTHEST) / 2));
            getNavigation().moveTo(next.x, next.y, next.z, distance < NEAREST || distance > FURTHEST ? 1 : 0.6);
        } else {
            // Weak: it stands its ground.
            getNavigation().stop();
        }
    }

    // Voice

    @Override
    protected SoundEvent getAmbientSound() {
        return StormheronModule.AMBIENT_SOUND;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return StormheronModule.HURT_SOUND;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return StormheronModule.DEATH_SOUND;
    }
}
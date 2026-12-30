package dev.spellbeasts.beast.squid;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.GroundRing;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Inkhook, a squid that hunts from the water and never leaves it. It brings one long tentacle down on you, and the hooks at its
 * end stick in the floor for a moment: whoever steps aside and strikes that {@link SquidClub end} opens it. Whoever is hooked
 * instead is reeled in, and there the beak is waiting. A rare one fights with the anchor of a ship.
 */
public final class Squid extends BeastEntity {
    /** The tentacle. Its long recovery is the time in which the hooks are stuck. */
    static final Attack LASH = new Attack("lash", 18, 4, 34, 6.2F, 16);
    static final Attack JET = new Attack("jet", 20, 8, 16, 16, 9);
    /** Squids shoot off backwards. */
    static final Attack DART = new Attack("dart", 18, 10, 16, 10, 14);
    static final Attack WHIRL = new Attack("whirl", 14, 10, 14, 3.4F, 13);
    /** Follows a lash that has hooked someone. The time before it is the chance to get away, or to raise a shield. */
    static final Attack BITE = new Attack("bite", 12, 3, 14, 2.2F, 14);
    // The rare one's
    static final Attack INK_RAIN = new Attack("ink_rain", 24, 61, 14, 16, 10);
    static final Attack GRASP = new Attack("grasp", 26, 20, 0, 5.5F, 8);
    /** Always follows the grasp. */
    static final Attack CRUSH = new Attack("crush", 14, 4, 24, 3.5F, 18);

    // The tentacle
    /** To each side of the line that it comes down on. */
    private static final double LASH_HALF_WIDTH = 0.7;
    /** Up and down. */
    private static final double LASH_HEIGHT = 2.2;
    /** How far out its end lies, as in the animation. */
    private static final double CLUB_AT = 5.2;
    /** The tick of the attack in which the hooks come loose, as in the animation. */
    static final int COMES_LOOSE = 48;
    static final int CLUB_HURT = 80;
    /** How far from it someone lands whom it reels in. */
    private static final double REELED_TO = 1.5;
    /** To both sides taken together, in degrees. */
    private static final float BITE_WIDTH = 100;
    /** After so many other attacks it uses the tentacle, so that nobody waits for it in vain. */
    private static final int LASH_AT_LEAST_EVERY = 3;

    // Blocks a tick, unless they say otherwise
    private static final double JET_SPEED = 2.3;
    private static final double JET_WIDE = 0.35;
    private static final int BLIND_FOR = 40;
    private static final double DART_WIDTH = 1.3;
    private static final int SHIELDED = 30;
    private static final double SWIM_SPEED = 0.28;
    /** Deeper than this it swims, and in less it walks. In blocks. */
    private static final double DEEP = 1.1;
    /** From how far it finds back to the water, and how often it looks for it. */
    private static final int WATER_WITHIN = 10;
    private static final int LOOKS_EVERY = 20;
    /** So far above and below itself its arms reach in the water. */
    private static final double GRASP_HEIGHT = 2.5;
    /** This near its target it stays where it is. */
    private static final double NEAR = 2.6;

    // The anchor
    /** What a rare one's whirl reaches, because the anchor swings round with it. */
    private static final double ANCHOR_REACH = 4.6;
    /** Where the anchor comes down in the crush, ahead of it, and how wide it hits there. */
    private static final double ANCHOR_AT = 4.6;
    private static final double ANCHOR_RADIUS = 1.5;

    // Ink rain
    private static final int DROPS = 6;
    private static final int DROP_EVERY = 12;
    private static final int DROP_FALLS = 18;
    private static final double DROP_RADIUS = 1.7;

    private static final ParticleOptions INK = new DustParticleOptions(0x141826, 1.8F);

    private final GroundRing ring = GroundRing.closingIn(this, GRASP);

    // Server only, all of it.
    private @Nullable Attack lastAttack;
    private int sinceLash;
    /** Whether its current lash has hooked someone. */
    private boolean hasHooked;
    /** The nearest water while it is on land, or null, and its age when it looks for it again. */
    private @Nullable BlockPos water;
    private int looksForWaterAt;
    /** How steeply up or down the jet, and in deep water the dart, goes: blocks up for each block ahead. */
    private double slope;
    /** Where the drops of the rain fall, in their order. */
    private final List<Vec3> drops = new ArrayList<>();

    public Squid(EntityType<? extends Squid> type, Level level) {
        super(type, level);
        setPathfindingMalus(PathType.WATER, 0);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // It is at home on the ground of the water, and must not bob up from there or avoid it.
        goalSelector.removeAllGoals(goal -> goal instanceof FloatGoal || goal instanceof WaterAvoidingRandomStrollGoal);
        goalSelector.addGoal(6, new SquidSwimGoal(this));
    }

    /** Whether the water is deep enough to swim. Works on both sides. */
    public boolean isAfloat() {
        return getFluidHeight(FluidTags.WATER) > DEEP;
    }

    // Choosing

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        boolean sees = getSensing().hasLineOfSight(target);
        List<Attack> usable = new ArrayList<>();
        if (sees && distance < LASH.reach() && !isHelper()) {
            usable.add(LASH);
        }
        if (distance < WHIRL.reach()) {
            usable.add(WHIRL);
        }
        if (sees && distance > NEAR && distance < JET.reach()) {
            usable.add(JET);
        }
        if (sees && distance > 4 && distance < DART.reach()) {
            usable.add(DART);
        }
        if (isRare() && sees && distance < INK_RAIN.reach()) {
            usable.add(INK_RAIN);
        }
        if (isRare() && distance < GRASP.reach()) {
            usable.add(GRASP);
        }
        if (usable.contains(LASH) && sinceLash >= LASH_AT_LEAST_EVERY) {
            return LASH;
        }
        if (usable.size() > 1) {
            // Never the same twice in a row while there is something else to do.
            usable.remove(lastAttack);
        }
        return usable.isEmpty() ? null : usable.get(getRandom().nextInt(usable.size()));
    }

    @Override
    protected int restAfter(Attack attack) {
        return isWeak() ? 16 : isRare() ? 24 : 30;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        if (attack == LASH) {
            return AIM_LOCK;
        }
        return attack == JET ? AIM_LOCK + distance / JET_SPEED : attack == DART ? AIM_LOCK + distance / dartSpeed() : 0;
    }

    @Override
    protected float facing(Attack attack) {
        return attack == DART ? 180 : 0;
    }

    // Attacks

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (tick == 0) {
            lastAttack = attack;
            sinceLash = attack == LASH ? 0 : sinceLash + 1;
            playSound(attack == JET || attack == INK_RAIN ? SquidModule.SWELL : SquidModule.WARN, 1.6F, 1);
        }
        if (attack == LASH) {
            tickLash(level, tick);
        } else if (attack == JET) {
            tickJet(level, tick);
        } else if (attack == DART) {
            tickDart(level, tick);
        } else if (attack == WHIRL) {
            tickWhirl(level, tick);
        } else if (attack == INK_RAIN) {
            tickRain(level, tick);
        } else if (attack == BITE) {
            tickBite(tick);
        } else if (attack == GRASP) {
            tickGrasp(level, tick);
        } else {
            tickCrush(level, tick);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
        if (attack == LASH) {
            // The hooks pull, from however far, and there the beak is waiting.
            hasHooked = true;
            toss(victim, away.scale(-1), Math.max(0.1, (away.length() - REELED_TO) / Targets.THROW_LENGTH));
        } else if (attack == GRASP) {
            toss(victim, away.scale(-1), 0.45);
        } else if (attack == WHIRL) {
            toss(victim, away, 0.6);
        } else if (attack == DART) {
            toss(victim, aim(), 0.8);
        } else if (attack == JET) {
            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND_FOR), this);
        }
    }

    /** Ink on the floor, where something is about to hurt. */
    private static void showInk(ServerLevel level, Vec3 at) {
        WarningParticles.send(level, INK, at.x, at.y + 0.1, at.z, 1, 0.08, 0, 0.08, 0);
    }

    private void showCircle(ServerLevel level, Vec3 centre, double radius, int points) {
        double turn = getRandom().nextDouble();
        for (int i = 0; i < points; i++) {
            showInk(level, centre.add(new Vec3(radius, 0, 0).yRot((float) ((i + turn) * Math.TAU / points))));
        }
    }

    /** Remembers how much higher or lower its target is, until the aim is fixed. */
    private void aimUpOrDown(Attack attack, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            slope = 0;
        }
        if (target != null && tick < attack.windUp() - AIM_LOCK) {
            double height = target.getY(0.5) - (attack == JET ? mouth().y : getY(0.5));
            slope = Math.clamp(height / Math.max(1, target.position().subtract(position()).horizontalDistance()), -1.5, 1.5);
        }
    }

    // The tentacle

    private void tickLash(ServerLevel level, int tick) {
        int left = LASH.windUp() - tick;
        if (left > 0) {
            if (tick >= 6 && tick % 2 == 0) {
                Vec3 side = aim().yRot(Mth.HALF_PI).scale(LASH_HALF_WIDTH);
                for (double at = 1; at < LASH.reach(); at += 0.7) {
                    showInk(level, position().add(aim().scale(at)).add(side));
                    showInk(level, position().add(aim().scale(at)).subtract(side));
                }
            }
            return;
        }
        if (left == 0) {
            hasHooked = false;
            playSound(SquidModule.SLAM, 2, 1);
            if (!isHelper()) {
                level.addFreshEntity(new SquidClub(level, this, clubPlace()));
            }
        }
        if (LASH.isActive(tick)) {
            double reach = LASH.reach() * getScale();
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, LASH_HEIGHT, reach))) {
                Vec3 to = victim.position().subtract(position());
                double along = to.dot(aim());
                double beside = to.multiply(1, 0, 1).subtract(aim().scale(along)).length();
                double wide = victim.getBbWidth() / 2;
                if (along > 0 && along < reach + wide && beside < LASH_HALF_WIDTH + wide && Math.abs(to.y) < LASH_HEIGHT) {
                    strike(victim, LASH);
                }
            }
        } else if (hasHooked && !isHelper()) {
            startAttack(BITE);
        }
    }

    /** The beak comes down on whoever is still there. */
    private void tickBite(int tick) {
        if (tick == BITE.windUp()) {
            playSound(SquidModule.BITE, 2, 1);
        }
        if (BITE.isActive(tick)) {
            strikeInFront(BITE, BITE_WIDTH);
        }
    }

    /** Where the end of the tentacle lies: on the ground if there is some, and this side of any wall. */
    private Vec3 clubPlace() {
        Vec3 from = position().add(0, 0.6, 0);
        Vec3 out = level().clip(new ClipContext(from, from.add(aim().scale(CLUB_AT * getScale())), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this)).getLocation().subtract(aim().scale(0.2));
        Vec3 ground = level().clip(new ClipContext(out.add(0, 0.8, 0), out.subtract(0, 1.6, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this)).getLocation();
        // Over a drop, or in open water, it lies as high as the squid.
        return ground.y > out.y - 1.5 ? ground : out.subtract(0, 0.6, 0);
    }

    /** Whether the hooks are still stuck. */
    boolean isHooked() {
        return isAlive() && !isRemoved() && currentAttack() == LASH && attackTicks() < COMES_LOOSE;
    }

    /** Someone has struck the end of its tentacle. The blow goes on to the squid. */
    boolean clubStruck(ServerLevel level, DamageSource source, float damage) {
        if (open(CLUB_HURT)) {
            playSound(SquidModule.SHRIEK, 2, 1);
        }
        return hurtServer(level, source, damage);
    }

    // The jet

    private Vec3 mouth() {
        return position().add(aim().scale(0.8 * getScale())).add(0, 0.5 * getScale(), 0);
    }

    private void tickJet(ServerLevel level, int tick) {
        aimUpOrDown(JET, tick);
        int left = JET.windUp() - tick;
        Vec3 from = mouth();
        Vec3 way = aim().add(0, slope, 0).normalize();
        Vec3 end = level.clip(new ClipContext(from, from.add(way.scale(JET.reach())), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
        double length = from.distanceTo(end);
        if (left > 0) {
            if (tick >= 6 && tick % 2 == 0) {
                for (double at = 0.5; at < length; at += 0.8) {
                    showInk(level, from.add(way.scale(at)));
                }
            }
            return;
        }
        if (left == 0) {
            playSound(SquidModule.JET, 2, 1);
        }
        if (!JET.isActive(tick)) {
            return;
        }
        Vec3 head = from.add(way.scale(Math.min(length, JET_SPEED * (1 - left))));
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, head).inflate(1))) {
            AABB box = victim.getBoundingBox().inflate(JET_WIDE);
            if (box.contains(from) || box.clip(from, head).isPresent()) {
                strike(victim, JET);
            }
        }
        for (double at = 0; at < from.distanceTo(head); at += 0.5) {
            Vec3 point = from.add(way.scale(at));
            level.sendParticles(INK, true, false, point.x, point.y, point.z, 2, 0.12, 0.12, 0.12, 0);
        }
        level.sendParticles(ParticleTypes.SQUID_INK, head.x, head.y, head.z, 4, 0.2, 0.2, 0.2, 0.05);
    }

    // The dart

    private static double dartSpeed() {
        return DART.reach() / DART.active();
    }

    private void tickDart(ServerLevel level, int tick) {
        aimUpOrDown(DART, tick);
        if (tick < DART.windUp()) {
            if (tick >= 6 && tick % 2 == 0) {
                Vec3 side = aim().yRot(Mth.HALF_PI).scale(DART_WIDTH);
                for (double at = 1; at < DART.reach(); at += 1) {
                    showInk(level, position().add(aim().scale(at)).add(side));
                    showInk(level, position().add(aim().scale(at)).subtract(side));
                }
            }
            return;
        }
        if (tick == DART.windUp()) {
            playSound(SquidModule.JET, 1.6F, 1.3F);
        }
        if (!DART.isActive(tick)) {
            return;
        }
        dash(dartSpeed());
        if (isAfloat()) {
            setDeltaMovement(getDeltaMovement().x, slope * dartSpeed(), getDeltaMovement().z);
        }
        if (isInWater() && isBankAhead(aim())) {
            // It doesn't strand itself.
            setDeltaMovement(Vec3.ZERO);
        }
        strikeAround(position(), DART_WIDTH, DART);
        // What it shoots itself off with.
        Vec3 behind = position().subtract(aim());
        level.sendParticles(ParticleTypes.SQUID_INK, behind.x, behind.y + 0.6, behind.z, 5, 0.2, 0.2, 0.2, 0.05);
        if (horizontalCollision && tick > DART.windUp() + 1) {
            endEarly();
        }
    }

    @Override
    protected void blockedByItem(LivingEntity defender, DamageSource source, float damage, boolean fullyBlocked) {
        super.blockedByItem(defender, source, damage, fullyBlocked);
        if (currentAttack() == BITE) {
            // It has bitten into the shield, and holds its beak.
            openByChance(SHIELDED);
        } else if (currentAttack() == DART) {
            setDeltaMovement(aim().scale(-0.4).add(0, 0.2, 0));
            openByChance(SHIELDED);
        }
    }

    // Round itself

    private double whirlReach() {
        return isRare() ? ANCHOR_REACH : WHIRL.reach();
    }

    private void tickWhirl(ServerLevel level, int tick) {
        if (tick < WHIRL.windUp()) {
            if (tick % 3 == 0) {
                showCircle(level, position(), whirlReach(), 24);
            }
        } else if (WHIRL.isActive(tick)) {
            if ((tick - WHIRL.windUp()) % 4 == 0) {
                playSound(SquidModule.SWING, 1.5F, 1);
            }
            strikeAround(position(), whirlReach(), WHIRL);
        }
    }

    // Only the rare one

    /** Each drop is aimed when it shows, at the place its target runs to. */
    private void tickRain(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            drops.clear();
        }
        int next = drops.size();
        if (target != null && next < DROPS && tick >= landsAt(next) - DROP_FALLS) {
            drops.add(floorUnder(ahead(target, DROP_FALLS)));
            playSound(SquidModule.JET, 1, 1.5F);
        }
        for (int i = 0; i < drops.size(); i++) {
            Vec3 at = drops.get(i);
            int left = landsAt(i) - tick;
            if (left > 0) {
                if (left % 3 == 0) {
                    showCircle(level, at, DROP_RADIUS, 14);
                }
                level.sendParticles(INK, true, false, at.x, at.y + 6.0 * left / DROP_FALLS, at.z, 6, 0.25, 0.25, 0.25, 0);
            } else if (left == 0) {
                nextStrike();
                strikeAround(at, DROP_RADIUS, INK_RAIN);
                level.playSound(null, at.x, at.y, at.z, SquidModule.SPLAT, getSoundSource(), 1.5F, 1);
                level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.2, at.z, 25, 0.8, 0.1, 0.8, 0.05);
            }
        }
    }

    private static int landsAt(int drop) {
        return INK_RAIN.windUp() + drop * DROP_EVERY;
    }

    /** Onto the floor, also when its target is in the middle of a jump. */
    private Vec3 floorUnder(Vec3 place) {
        return level().clip(new ClipContext(place.add(0, 0.2, 0), place.subtract(0, 3, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this)).getLocation();
    }

    /** On the ground its arms close in under everyone's feet, and one jumps them. In the water one has to be out of their reach by then. */
    private void tickGrasp(ServerLevel level, int tick) {
        if (!isAfloat()) {
            ring.tick(level, tick);
        } else if (GRASP.isActive(tick)) {
            graspInWater(level, tick - GRASP.windUp());
        }
        if (tick < GRASP.windUp() && tick % 3 == 0) {
            showCircle(level, position(), GRASP.reach(), 34);
        } else if (tick == GRASP.windUp()) {
            playSound(SquidModule.SWING, 2, 0.7F);
        }
        if (tick == GRASP.length() - 1) {
            startAttack(CRUSH);
        }
    }

    private void graspInWater(ServerLevel level, int ticks) {
        double radius = GRASP.reach() * (1 - (ticks + 1.0) / GRASP.active());
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(GRASP.reach(), GRASP_HEIGHT, GRASP.reach()))) {
            double distance = victim.position().subtract(position()).horizontalDistance();
            if (distance >= radius && distance <= GRASP.reach() && hasLineOfSight(victim)) {
                strike(victim, GRASP);
            }
        }
        int points = 6 + (int) (radius * 5);
        for (int i = 0; i < points; i++) {
            Vec3 at = position().add(new Vec3(radius, 0.6, 0).yRot((float) (i * Math.TAU / points)));
            level.sendParticles(ParticleTypes.BUBBLE, at.x, at.y, at.z, 2, 0.1, 0.4, 0.1, 0);
        }
    }

    /** Only a rare one crushes, and with its arms the anchor comes down in front of it. */
    private Vec3 anchorPlace() {
        return position().add(aim().scale(ANCHOR_AT * getScale()));
    }

    private void tickCrush(ServerLevel level, int tick) {
        if (tick < CRUSH.windUp()) {
            if (tick % 3 == 0) {
                showCircle(level, position(), CRUSH.reach(), 24);
                showCircle(level, position(), CRUSH.reach() * 0.6, 12);
                showCircle(level, anchorPlace(), ANCHOR_RADIUS, 12);
            }
        } else if (tick == CRUSH.windUp()) {
            playSound(SquidModule.SLAM, 2.5F, 0.8F);
            strikeAround(position(), CRUSH.reach(), CRUSH);
            Vec3 anchor = anchorPlace();
            strikeAround(anchor, ANCHOR_RADIUS, CRUSH);
            level.playSound(null, anchor.x, anchor.y, anchor.z, SquidModule.ANCHOR, getSoundSource(), 1, 1);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()), anchor.x, anchor.y + 0.1, anchor.z, 40, 0.8, 0.1, 0.8, 0.1);
            level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.2, getZ(), 60, 1.5, 0.1, 1.5, 0.05);
        }
    }

    // Moving

    /** It stays in the water, wherever its target goes. On land it looks for the way back first. */
    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (isInWater()) {
            getNavigation().stop();
            face(target.position());
            swim(target.position(), NEAR, SWIM_SPEED);
        } else if (!goBackToWater()) {
            if (distance > NEAR) {
                walkTo(target, 1);
            } else {
                getNavigation().stop();
                face(target.position());
            }
        }
    }

    /** On its way to the nearest water. False if there is none, and then it has to make do with dry land. */
    boolean goBackToWater() {
        if (tickCount >= looksForWaterAt) {
            looksForWaterAt = tickCount + LOOKS_EVERY;
            water = nearestWater();
            if (water != null) {
                getNavigation().moveTo(water.getX() + 0.5, water.getY(), water.getZ() + 0.5, 1);
            }
        }
        if (water != null && onGround() && getNavigation().isDone()) {
            // The path ends at the bank, and the last step is a leap.
            Vec3 way = Vec3.atBottomCenterOf(water).subtract(position()).multiply(1, 0, 1).normalize().scale(SWIM_SPEED);
            setDeltaMovement(way.x, 0.2, way.z);
        }
        return water != null;
    }

    /** The nearest place where it can dive in, at least two blocks deep, or null. */
    private @Nullable BlockPos nearestWater() {
        for (BlockPos pos : BlockPos.withinManhattan(blockPosition(), WATER_WITHIN)) {
            if (isWater(pos) && isWater(pos.above())) {
                return pos.immutable();
            }
        }
        return null;
    }

    private boolean isWater(BlockPos pos) {
        return level().getFluidState(pos).is(FluidTags.WATER);
    }

    /** One tick of swimming, straight there and to the same height, but neither up the bank nor out of the water. */
    void swim(Vec3 to, double near, double speed) {
        Vec3 way = to.subtract(position());
        Vec3 flat = way.multiply(1, 0, 1);
        Vec3 step = flat.length() < near ? Vec3.ZERO : flat.normalize().scale(speed);
        if (isBankAhead(step)) {
            step = Vec3.ZERO;
        }
        double up = horizontalCollision ? 0.2 : Math.clamp(way.y * 0.2, -0.2, 0.2);
        boolean isUnderTheSurface = getFluidHeight(FluidTags.WATER) > getBbHeight() * 0.8;
        setDeltaMovement(step.x, isUnderTheSurface ? up : Math.min(up, 0), step.z);
    }

    /** Whether the water ends this way, also a block higher up. */
    private boolean isBankAhead(Vec3 step) {
        BlockPos ahead = BlockPos.containing(position().add(step.normalize().scale(getBbWidth() / 2 + 0.6)));
        return !step.equals(Vec3.ZERO) && !isWater(ahead) && !isWater(ahead.above());
    }

    /** The game turns a body only along its path, and this one also faces those who come round it. */
    void face(Vec3 place) {
        Vec3 to = place.subtract(position());
        // Adding 0 turns -0 into 0, which the game can't turn to.
        setYRot(Mth.approachDegrees(getYRot() + 0F, (float) Math.toDegrees(Mth.atan2(-to.x, to.z)), 12));
        yBodyRot = getYRot();
    }

    /** The jet gets everywhere that it can see. */
    @Override
    protected boolean canReach(LivingEntity target) {
        return distanceTo(target) < JET.reach() && hasLineOfSight(target) || super.canReach(target);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) {
            ring.show();
        } else if (isAlive() && isAfloat() && (isOpen() || currentAttack() != null && currentAttack() != DART)) {
            // It hangs in the water where it is, or it would sink away from whoever has earned the hits.
            Vec3 speed = getDeltaMovement();
            setDeltaMovement(speed.x * 0.8, Math.max(speed.y * 0.8, 0), speed.z * 0.8);
        }
    }

    // Sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return SquidModule.AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SquidModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SquidModule.DEATH;
    }
}

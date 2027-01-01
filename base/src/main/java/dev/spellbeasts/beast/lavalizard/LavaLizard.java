package dev.spellbeasts.beast.lavalizard;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Slagmaw. It bites in front, lashes its tail at whoever is behind it, and spits molten rock that leaves the ground burning.
 * Before its long breath of fire it holds its head up, with the throat swollen and glowing: a hit right there makes it
 * swallow the fire, and it lies open.
 */
public class LavaLizard extends BeastEntity {
    static final Attack BITE = new Attack("bite", 12, 3, 12, 2.1F, 11);
    static final Attack TAIL = new Attack("tail", 14, 4, 14, 3, 10);
    static final Attack SPIT = new Attack("spit", 16, 6, 14, 18, 10);
    /** Its damage is that of each of the {@link #BLASTS}. */
    static final Attack FURNACE = new Attack("furnace", 30, 33, 16, 7, 6);
    /**
     * Its own: lies down and lets the lava on its back go hard and thick. Hardly a blow gets through, until the crust cracks and
     * bursts off to all sides. What is under it is soft for a while.
     */
    static final Attack CRUST = new Attack("crust", 22, 56, 22, 4, 13);
    // Only a rare one has these two.
    static final Attack POUNCE = new Attack("pounce", 16, 16, 16, 10, 14);
    /**
     * Two press-ups, as lizards threaten each other, and then the columns on its back shoot up and come down where fire
     * marks the ground. Its damage is that of each.
     */
    static final Attack ERUPTION = new Attack("eruption", 22, 64, 14, 20, 9);

    /** It is a big beast, so it leaves less time than others. */
    private static final int WILD_REST = 24;
    private static final int HELPER_REST = 10;

    /** It runs like a lizard: off at once, and then dead still for a moment. In ticks. */
    private static final int DART = 34;
    private static final int DART_AND_PAUSE = 44;

    private static final double BITE_FROM = 2.9;
    private static final double TAIL_FROM = 3.6;
    private static final double SPIT_FROM = 5;
    private static final int SPIT_PAUSE = 4 * 20;
    /** How far the outer two of three globs fly from the middle one, in degrees. */
    private static final float SPREAD = 30;
    private static final double SPLASH = 1.6;

    private static final double FURNACE_FROM = 6;
    private static final int FURNACE_PAUSE = 10 * 20;
    private static final float FURNACE_ANGLE = 45;
    /** Degrees a tick. Someone who runs round it close by is faster. */
    private static final float FURNACE_TURNS = 2.5F;
    private static final int BLASTS = 3;

    /** How close to the middle of the throat a blow has to go, in blocks. */
    private static final double THROAT_SIZE = 0.7;
    /** The throat has to be seen glowing before it counts. */
    private static final int THROAT_SWELLS = 6;
    private static final double LONGEST_BLOW = 6;
    private static final int OPEN = 80;

    private static final int CRUST_PAUSE = 13 * 20;
    /** From so far away it lets its crust grow. */
    private static final double CRUST_FROM = 6;
    private static final float THROUGH_CRUST = 0.15F;
    /** Ticks before it bursts in which it cracks, and small flames show how far the pieces fly. */
    private static final int CRACKS = 24;
    static final int SOFT = 5 * 20;
    private static final float SOFT_SKIN = 1.5F;

    private static final double POUNCE_FROM = 3.5;
    /** Blocks a tick. */
    private static final double POUNCE_SPEED = 0.8;
    private static final double POUNCE_RISE = 0.42;
    private static final double POUNCE_SPLASH = 2;
    private static final int RARE_PAUSE = 8 * 20;

    /** As many as there are columns on its back. The first flies this many ticks after it has slammed down, as in the animation. */
    private static final int VENTS = 6;
    private static final int VENT_EVERY = 8;
    private static final int FIRST_VENT = 2;
    /** How far behind the middle of its body the first column stands, and the way from one to the next. It looks the other way. */
    private static final double FIRST_COLUMN = 0.35;
    private static final double NEXT_COLUMN = -0.2;
    /** Ticks between the mark on the ground, when a column flies up, and the moment it comes down there. */
    private static final int VENT_WARNS = 22;
    /** It marks the place where its target will be after this many ticks if it just runs on. */
    private static final int VENT_AIMS_AHEAD = 12;
    private static final double VENT_RADIUS = 1.7;

    private static final int GROUND_BURNS = 3 * 20;
    /** Short, so that it only hurts for as long as one stays in the fire. */
    private static final float SCORCH_SECONDS = 1;

    /** A round patch of burning ground. The beast remembers it, so no block changes, and it goes out when the beast is gone. */
    private record Patch(Vec3 at, double radius, long until) {
    }

    /** A place where a column will come down and burst, at this tick of the attack. */
    private record Vent(Vec3 at, int erupts) {
    }

    private final List<Patch> patches = new ArrayList<>();
    private final List<Vent> vents = new ArrayList<>();
    /** Where the glob it is about to spit comes down. */
    private @Nullable Vec3 spitAt;
    private boolean landed;
    /** How long its skin is still soft where the crust was. */
    private int softFor;

    public LavaLizard(EntityType<? extends LavaLizard> type, Level level) {
        super(type, level);
        setPathfindingMalus(PathType.FIRE, 0);
        setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, 0);
    }

    /** Lava doesn't hurt it, but there nobody can fight it. So it never walks in, and only finds its way out. */
    @Override
    public float getPathfindingMalus(PathType type) {
        return type == PathType.LAVA && isInLava() ? 0 : super.getPathfindingMalus(type);
    }

    // Choosing

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        return isHelper() ? pickToHelp(distance) : pickWild(target, distance);
    }

    /** From a book it only bites and spits: the others take too long, or hurt whoever stands next to it. */
    private static @Nullable Attack pickToHelp(double distance) {
        return distance < BITE_FROM ? BITE : distance <= SPIT.reach() ? SPIT : null;
    }

    /**
     * It bites whoever is in front of it, and whoever is behind it or won't leave it alone is thrown off with the tail. Then
     * they stand where its fire reaches them. The breath of fire is for those who are a few steps away: they can come and
     * hit its throat, or run. The big attacks never follow each other, and none of them begins the fight.
     */
    private @Nullable Attack pickWild(LivingEntity target, double distance) {
        boolean isAfterSmallOne = lastAttack() == BITE || lastAttack() == TAIL || lastAttack() == SPIT;
        boolean isBehind = isAtItsBack(target);
        boolean canDoMore = isRare() && isAfterSmallOne;
        return choose()
                .add(distance < BITE_FROM && !isBehind, BITE, 3)
                .add(distance < TAIL_FROM && (isBehind || isCrowded()), TAIL, isBehind ? 9 : 5)
                .add(isAfterSmallOne && distance <= FURNACE_FROM && hasRested(FURNACE, FURNACE_PAUSE), FURNACE, distance < BITE_FROM ? 2 : 6)
                .add(distance >= SPIT_FROM && distance <= SPIT.reach() && hasRested(SPIT, SPIT_PAUSE), SPIT, 4)
                .add(isAfterSmallOne && distance <= CRUST_FROM && hasRested(CRUST, CRUST_PAUSE), CRUST, isCrowded() ? 8 : 3)
                .add(canDoMore && distance >= POUNCE_FROM && distance <= POUNCE.reach() && hasRested(POUNCE, RARE_PAUSE), POUNCE, isKeptAway() ? 8 : 5)
                .add(canDoMore && distance <= ERUPTION.reach() && hasRested(ERUPTION, RARE_PAUSE), ERUPTION, distance < BITE_FROM ? 2 : 4)
                .pick();
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (tickCount % DART_AND_PAUSE < DART) {
            walkTo(target, 1);
        } else {
            getNavigation().stop();
        }
    }

    /** Someone out of its way, on a pillar or over a gap, can still be spat at. */
    @Override
    protected boolean canReach(LivingEntity target) {
        return distanceTo(target) <= SPIT.reach() && hasLineOfSight(target) || super.canReach(target);
    }

    @Override
    protected int restAfter(Attack attack) {
        return isHelper() ? HELPER_REST : WILD_REST;
    }

    /** It stands with its back to whoever the tail is meant for. */
    @Override
    protected float facing(Attack attack) {
        return attack == TAIL ? 180 : 0;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == SPIT ? AIM_LOCK + MoltenGlob.flightTicks(distance) : attack == POUNCE ? AIM_LOCK + distance / POUNCE_SPEED : 0;
    }

    /** Whoever turns round just before the lava must not make it leap in, where nobody can fight it. */
    @Override
    protected Vec3 aimedPlace(Attack attack, LivingEntity target) {
        Vec3 place = super.aimedPlace(attack, target);
        return attack == POUNCE && Abyss.isBelow(level(), place) ? target.position() : place;
    }

    // Attacks

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == BITE) {
            tickBlow(attack, tick, LavaLizardModule.SNAP, 100);
        } else if (attack == TAIL) {
            tickBlow(attack, tick, LavaLizardModule.LASH, 200);
        } else if (attack == SPIT) {
            tickSpit(level, tick);
        } else if (attack == FURNACE) {
            tickFurnace(tick);
        } else if (attack == CRUST) {
            tickCrust(level, tick);
        } else if (attack == POUNCE) {
            tickPounce(level, tick);
        } else {
            tickEruption(level, tick);
        }
    }

    private void tickBlow(Attack attack, int tick, SoundEvent sound, float degrees) {
        if (tick == 0) {
            playSound(LavaLizardModule.CHARGE, 1, getVoicePitch());
        } else if (tick == attack.windUp()) {
            playSound(sound, 1, getVoicePitch());
        }
        if (attack.isActive(tick)) {
            strikeInFront(attack, degrees);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == TAIL || attack == CRUST) {
            toss(victim, victim.position().subtract(position()), 0.9);
        }
        if (attack != TAIL) {
            victim.igniteForSeconds(SCORCH_SECONDS);
        }
    }

    private void tickSpit(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            spitAt = null;
            playSound(LavaLizardModule.GARGLE, 1.2F, getVoicePitch());
        } else if (tick == SPIT.windUp() - AIM_LOCK && target != null) {
            // From now on the place is fixed. It is a good answer to turn round.
            spitAt = aimedPlace(SPIT, target);
        } else if (tick == SPIT.windUp() && spitAt != null) {
            playSound(LavaLizardModule.SPIT, 1.5F, getVoicePitch());
            Vec3 mouth = position().add(aim().scale(1.5 * getScale())).add(0, 0.8 * getScale(), 0);
            MoltenGlob.spit(level, this, mouth, spitAt);
            if (!isHelper()) {
                Vec3 way = spitAt.subtract(position());
                MoltenGlob.spit(level, this, mouth, position().add(way.yRot(SPREAD * Mth.DEG_TO_RAD)));
                MoltenGlob.spit(level, this, mouth, position().add(way.yRot(-SPREAD * Mth.DEG_TO_RAD)));
            }
        }
    }

    /** Whether its fire hurts this creature. */
    final boolean canScorch(LivingEntity victim) {
        return mayStrike(victim);
    }

    /** A glob has come down here. */
    final void onGlobBurst(ServerLevel level, Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, LavaLizardModule.SPLAT, SoundSource.HOSTILE, 1, 0.9F + random.nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.2, at.z, 12, 0.3, 0.1, 0.3, 0);
        Vec3 ground = groundBelow(at);
        strikeAround(ground == null ? at : ground, SPLASH, SPIT);
        burn(ground, SPLASH);
    }

    private void tickFurnace(int tick) {
        if (tick == 0) {
            playSound(LavaLizardModule.INHALE, 2, getVoicePitch());
        } else if (tick == FURNACE.windUp()) {
            playSound(LavaLizardModule.ROAR, 2, getVoicePitch());
        }
        if (!FURNACE.isActive(tick)) {
            return;
        }
        if (getTarget() != null) {
            turnAim(getTarget().position(), FURNACE_TURNS);
        }
        if ((tick - FURNACE.windUp()) % (FURNACE.active() / BLASTS) == 0) {
            nextStrike();
        }
        strikeInFront(FURNACE, FURNACE_ANGLE);
    }

    private void tickCrust(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(LavaLizardModule.CHARGE, 1.5F, getVoicePitch() * 0.6F);
        } else if (tick == CRUST.windUp()) {
            playSound(LavaLizardModule.SLAM, 1.5F, 0.6F);
        }
        int left = CRUST.windUp() + CRUST.active() - 1 - tick;
        if (left > 0 && left <= CRACKS && left % 4 == 0) {
            playSound(LavaLizardModule.SNAP, 1.2F, 1.6F - 0.03F * left);
            ring(level, position(), CRUST.reach(), 20);
        } else if (left == 0) {
            playSound(LavaLizardModule.ERUPT, 1.5F, 1.1F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BASALT.defaultBlockState()), getX(), getY(0.7), getZ(),
                    120, 0.6, 0.2, 0.8, 0.5);
            level.sendParticles(ParticleTypes.LAVA, getX(), getY(0.7), getZ(), 30, 0.5, 0.1, 0.7, 0);
            strikeAround(position(), CRUST.reach(), CRUST);
            softFor = SOFT;
        }
    }

    /** Hard while the crust is on it, and soft where it was. */
    @Override
    protected float damageTaken(DamageSource source, float amount) {
        boolean isHard = currentAttack() == CRUST && CRUST.isActive(attackTicks());
        return super.damageTaken(source, isHard ? amount * THROUGH_CRUST : softFor > 0 ? amount * SOFT_SKIN : amount);
    }

    private void tickPounce(ServerLevel level, int tick) {
        int flown = tick - POUNCE.windUp();
        if (tick == 0) {
            landed = false;
            playSound(LavaLizardModule.CHARGE, 1.5F, getVoicePitch() * 0.8F);
        } else if (flown == 0) {
            playSound(LavaLizardModule.LASH, 1.2F, getVoicePitch() * 0.8F);
            setDeltaMovement(0, POUNCE_RISE, 0);
        }
        if (!POUNCE.isActive(tick) || landed) {
            return;
        }
        if (flown > 2 && onGround()) {
            landed = true;
            setDeltaMovement(Vec3.ZERO);
            playSound(LavaLizardModule.SLAM, 1.2F, 1.2F);
            strikeAround(position(), POUNCE_SPLASH, POUNCE);
            burn(groundBelow(position()), POUNCE_SPLASH);
            endEarly();
            return;
        }
        // Drops straight down at the edge of a lake of lava.
        dash(Abyss.isBelow(level, position().add(aim().scale(2))) ? 0 : POUNCE_SPEED);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.4))) {
            strike(victim, POUNCE);
        }
    }

    private void tickEruption(ServerLevel level, int tick) {
        if (tick == 0) {
            vents.clear();
            playSound(LavaLizardModule.INHALE, 2, getVoicePitch() * 0.8F);
            return;
        }
        int since = tick - ERUPTION.windUp();
        if (since == 0) {
            playSound(LavaLizardModule.SLAM, 2, 1);
            strikeAround(position(), 2, ERUPTION);
        }
        LivingEntity target = getTarget();
        if (since >= FIRST_VENT && (since - FIRST_VENT) % VENT_EVERY == 0 && (since - FIRST_VENT) / VENT_EVERY < VENTS && target != null) {
            Vec3 place = groundBelow(ahead(target, VENT_AIMS_AHEAD));
            if (place != null) {
                vents.add(new Vent(place, tick + VENT_WARNS));
                int column = (since - FIRST_VENT) / VENT_EVERY;
                Vec3 back = position().add(aim().scale((FIRST_COLUMN + column * NEXT_COLUMN) * getScale())).add(0, 1.1 * getScale(), 0);
                MoltenGlob.throwColumn(level, this, back, place, VENT_WARNS);
                playSound(LavaLizardModule.SPIT, 1.5F, getVoicePitch() * 0.7F);
            }
        }
        for (Vent vent : vents) {
            if (tick < vent.erupts()) {
                if (tick % 2 == 0) {
                    ring(level, vent.at(), VENT_RADIUS, 12);
                }
            } else if (tick == vent.erupts()) {
                erupt(level, vent.at());
            }
        }
    }

    private void erupt(ServerLevel level, Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, LavaLizardModule.ERUPT, SoundSource.HOSTILE, 1.5F, 0.9F + random.nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.2, at.z, 20, 0.5, 0.2, 0.5, 0);
        for (int i = 0; i < 40; i++) {
            // With a count of 0, the spread is the way it flies.
            level.sendParticles(ParticleTypes.FLAME, at.x + (random.nextDouble() - 0.5) * 2, at.y + 0.1, at.z + (random.nextDouble() - 0.5) * 2,
                    0, 0, 0.3 + random.nextDouble() * 0.5, 0, 1);
        }
        // Each vent hurts by itself.
        nextStrike();
        strikeAround(at, VENT_RADIUS, ERUPTION);
    }

    // Burning ground

    /** The ground at most 4 blocks below this place, or null. */
    private @Nullable Vec3 groundBelow(Vec3 at) {
        Vec3 from = at.add(0, 0.5, 0);
        HitResult hit = level().clip(new ClipContext(from, from.add(0, -4.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
    }

    /** Sets a round patch of ground alight, unless there is none or it lies under water. */
    private void burn(@Nullable Vec3 ground, double radius) {
        if (ground != null && !level().getFluidState(BlockPos.containing(ground.add(0, -0.1, 0))).is(FluidTags.WATER)) {
            patches.add(new Patch(ground, radius, level().getGameTime() + GROUND_BURNS));
        }
    }

    private void tickPatches(ServerLevel level) {
        patches.removeIf(patch -> level.getGameTime() >= patch.until());
        if (tickCount % 5 != 0) {
            return;
        }
        for (Patch patch : patches) {
            Vec3 at = patch.at();
            ring(level, at, patch.radius(), 8);
            WarningParticles.send(level, ParticleTypes.FLAME, at.x, at.y + 0.1, at.z, 5, patch.radius() / 2.5, 0.05, patch.radius() / 2.5, 0.01);
            // Low, so that whoever jumps over it stays unhurt.
            AABB box = AABB.ofSize(at, patch.radius() * 2, 1, patch.radius() * 2);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, this::mayStrike)) {
                if (victim.position().subtract(at).horizontalDistance() <= patch.radius()) {
                    victim.igniteForSeconds(SCORCH_SECONDS);
                }
            }
        }
    }

    /** Small flames along the edge of a dangerous place. */
    private void ring(ServerLevel level, Vec3 at, double radius, int flames) {
        double turn = random.nextDouble();
        for (int i = 0; i < flames; i++) {
            double angle = (i + turn) * Mth.TWO_PI / flames;
            WarningParticles.send(level, ParticleTypes.SMALL_FLAME, at.x + Math.cos(angle) * radius, at.y + 0.1, at.z + Math.sin(angle) * radius,
                    1, 0, 0, 0, 0);
        }
    }

    // The trick

    /** The middle of its throat while it breathes in, with its head held up. */
    final Vec3 throat() {
        return position().add(Vec3.directionFromRotation(0, yBodyRot).scale(0.95 * getScale())).add(0, 0.65 * getScale(), 0);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean chokes = isBreathingIn() && isAimedAtThroat(source);
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && chokes && isAlive() && open(OPEN)) {
            Vec3 throat = throat();
            playSound(LavaLizardModule.CHOKE, 1.5F, getVoicePitch());
            level.sendParticles(ParticleTypes.LAVA, throat.x, throat.y, throat.z, 25, 0.2, 0.2, 0.2, 0);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, throat.x, throat.y + 0.4, throat.z, 12, 0.2, 0.2, 0.2, 0.03);
        }
        return hurt;
    }

    /** Whether its throat glows, before the fire comes. */
    private boolean isBreathingIn() {
        return currentAttack() == FURNACE && isWindingUp() && attackTicks() >= THROAT_SWELLS;
    }

    /** Whether the shot flies, or the attacker looks, right at its throat. */
    private boolean isAimedAtThroat(DamageSource source) {
        if (source.getDirectEntity() instanceof Projectile shot) {
            return passesThroat(shot.position(), shot.getDeltaMovement().normalize());
        }
        return source.getDirectEntity() instanceof LivingEntity attacker && passesThroat(attacker.getEyePosition(), attacker.getLookAngle());
    }

    /** Whether a straight line from here comes close enough to the throat. */
    private boolean passesThroat(Vec3 from, Vec3 way) {
        Vec3 to = throat().subtract(from);
        // A shot can be a little past it already.
        double along = Math.clamp(to.dot(way), -1, LONGEST_BLOW);
        return to.distanceTo(way.scale(along)) <= THROAT_SIZE * getScale();
    }

    // Every tick

    @Override
    public void aiStep() {
        super.aiStep();
        if (!isAlive()) {
            return;
        }
        if (level() instanceof ServerLevel level) {
            tickPatches(level);
            if (softFor > 0 && --softFor % 4 == 0) {
                level.sendParticles(ParticleTypes.FALLING_LAVA, getX(), getY(0.8), getZ(), 3, 0.5, 0.1, 0.6, 0);
            }
        } else if (shownAttack() == FURNACE) {
            showFurnace(attackTicks());
        } else if (random.nextInt(6) == 0) {
            level().addParticle(ParticleTypes.SMOKE, getRandomX(0.4), getY(1), getRandomZ(0.4), 0, 0.02, 0);
        }
    }

    /** Client: embers are drawn into its throat, and then the fire comes out as far and as wide as it hurts. */
    private void showFurnace(int tick) {
        Vec3 throat = throat();
        if (tick < FURNACE.windUp()) {
            for (int i = 0; i < 2; i++) {
                Vec3 off = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.6, random.nextGaussian());
                WarningParticles.add(level(), ParticleTypes.SMALL_FLAME, throat.x + off.x, throat.y + off.y, throat.z + off.z,
                        -off.x * 0.08, -off.y * 0.08, -off.z * 0.08);
            }
        } else if (FURNACE.isActive(tick)) {
            Vec3 mouth = throat.add(Vec3.directionFromRotation(0, yBodyRot).scale(0.6 * getScale()));
            for (int i = 0; i < 14; i++) {
                float side = (random.nextFloat() - 0.5F) * FURNACE_ANGLE;
                Vec3 way = Vec3.directionFromRotation(random.nextFloat() * 8 - 2, yBodyRot + side).scale(0.3 + random.nextFloat() * 0.25);
                WarningParticles.add(level(), ParticleTypes.FLAME, mouth.x, mouth.y, mouth.z, way.x, way.y, way.z);
            }
        }
    }

    // Body

    @Override
    public boolean causeFallDamage(double distance, float factor, DamageSource source) {
        // It leaps by itself.
        return false;
    }

    @Override
    public float getVoicePitch() {
        // A rare one can be told by ear.
        return super.getVoicePitch() * (isRare() ? 0.8F : 1);
    }
}

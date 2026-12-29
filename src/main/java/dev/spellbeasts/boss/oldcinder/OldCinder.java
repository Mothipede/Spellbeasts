package dev.spellbeasts.boss.oldcinder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.emberwolf.Emberwolf;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A burning wolf that hunts you between four water tanks. Tip one over it, and it is open. */
public final class OldCinder extends Boss {
    static final Attack LUNGE = new Attack("lunge", 18, 12, 24, 9, 13);
    static final Attack SWIPE = new Attack("swipe", 14, 4, 14, 3.5F, 10);
    static final Attack TAIL = new Attack("tail", 14, 6, 14, 3.5F, 8);
    static final Attack BREATH = new Attack("breath", 26, 40, 20, 8, 4);
    static final Attack WILDFIRE = new Attack("wildfire", 28, 60, 30, 0, 13);
    static final Attack HOWL = new Attack("howl", 40, 0, 20, 0, 0);

    /** Marks the wolves it has called, once they are in the world. So any marked one that is loaded was left behind. */
    static final String CALLED = "spellbeasts.called";
    /** How far to each side of the middle they appear. */
    private static final int WOLVES_AT = 11;

    /** Ticks from the lever to the water, how long it falls, and until the tank is full again. */
    static final int WATER_AFTER = 10;
    static final int WATER_FOR = 40;
    static final int REFILL = 30 * 20;
    /** Shorter than for other bosses, because he can be opened more often. */
    static final int PUT_OUT_FOR = 80;
    /** How long the trail of the wildfire run burns. */
    static final int TRAIL_FOR = 80;

    private static final double LUNGE_SPEED = 0.75;
    /** Little wider than his body, so that running on gets a player out of a leap that begins close by. */
    private static final double LUNGE_RADIUS = 1.7;
    private static final double RUN_RADIUS = 2;
    /** Blocks to someone whom he leaps ahead of, and to someone whom he leaps at once more. */
    private static final double LEADS_FROM = 5;
    private static final double LEAPS_AGAIN_FROM = 4;
    /** How far it turns while it breathes fire, in degrees a tick. A player who runs round it is faster. */
    private static final float BREATH_TURN = 2;
    private static final int BREATH_EVERY = 10;
    /** The part of the wildfire run that goes round the wall. The rest goes straight through the middle. */
    private static final double ROUND = 0.63;
    private static final int WILDFIRE_EVERY = 15 * 20;

    /** For each tank, how long until it is full again; 0 while it is full. */
    private final int[] refill = new int[OldCinderArena.TANKS.size()];
    private final Deque<Flame> trail = new ArrayDeque<>();
    /** Where on the wall the wildfire run begins, as an angle from the middle, and which way round it goes. */
    private double runFrom;
    private int runTurn;
    private int nextWildfire;
    private boolean isSecondLunge;
    /** Once in phase 2 and once in phase 3 it calls for help before anything else. */
    private boolean isHowlDue;
    private final List<Emberwolf> wolves = new ArrayList<>();

    /** A burning spot on the floor. */
    private record Flame(Vec3 at, int until) {
    }

    OldCinder(EntityType<? extends OldCinder> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected float share(DamageSource source) {
        return isOpen() ? 1.5F : 0.4F;
    }

    // Attacks

    @Override
    protected List<Attack> options(LivingEntity target, double distance) {
        // Water may have cut the last pair short.
        isSecondLunge = false;
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        boolean isBehind = to.dot(Vec3.directionFromRotation(0, yBodyRot)) < -0.4;
        if (isHowlDue && arena() != null) {
            return List.of(HOWL);
        }
        if (isBehind && distance < 5) {
            return List.of(TAIL);
        }
        if (phase() == LAST_PHASE && arena() != null && tickCount >= nextWildfire) {
            return List.of(WILDFIRE);
        }
        if (distance < 4) {
            return List.of(SWIPE, SWIPE, BREATH);
        }
        return distance < 8 ? List.of(LUNGE, BREATH) : distance < 11 ? List.of(LUNGE) : List.of();
    }

    /** The tail aims by itself, at whoever is behind it, and the wildfire run follows its own way. */
    @Override
    protected float turnSpeed() {
        return currentAttack() == TAIL || currentAttack() == WILDFIRE ? 0 : super.turnSpeed();
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        // Up close he leaps straight at his target. Aimed ahead, he would leave them no way out there.
        return attack == LUNGE && distance >= LEADS_FROM ? AIM_LOCK + distance / LUNGE_SPEED : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        super.tickAttack(level, attack, tick);
        if (attack == LUNGE) {
            tickLunge(level, tick);
        } else if (attack == BREATH) {
            tickBreath(level, tick);
        } else if (attack == WILDFIRE) {
            tickWildfire(level, tick);
        } else if (attack == HOWL) {
            tickHowl(level, tick);
        } else if (attack == PHASE_CHANGE) {
            if (tick == PHASE_CHANGE.windUp() / 2) {
                playSound(OldCinderModule.ROAR, 3, 1);
            }
        } else {
            if (tick == attack.windUp()) {
                playSound(OldCinderModule.SWING, 1.5F, 1);
            }
            if (attack.isActive(tick)) {
                if (attack == TAIL) {
                    strikeToward(aim().scale(-1), TAIL, 140);
                } else {
                    strikeInFront(SWIPE, 100);
                }
            }
        }
    }

    private void tickLunge(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(OldCinderModule.GROWL, 2, 1);
        } else if (tick == LUNGE.windUp()) {
            setDeltaMovement(getDeltaMovement().add(0, 0.35, 0));
            playSound(OldCinderModule.FLARE, 2, 1);
        }
        if (LUNGE.isActive(tick)) {
            dash(LUNGE_SPEED);
            level.sendParticles(ParticleTypes.FLAME, getX(), getY(0.6), getZ(), 6, 0.5, 0.4, 0.5, 0.02);
            strikeAround(position(), LUNGE_RADIUS, LUNGE);
        } else if (tick == LUNGE.windUp() + LUNGE.active()) {
            // From phase 2 on he crouches again as soon as he has landed, so nobody is done with him after one step aside.
            // Not on a drain: whoever has lured him there gets the time to tip the tank.
            isSecondLunge = !isSecondLunge && phase() > 1 && getTarget() != null && distanceTo(getTarget()) >= LEAPS_AGAIN_FROM
                    && OldCinderArena.TANKS.stream().noneMatch(this::isUnder);
            if (isSecondLunge) {
                startAttack(LUNGE);
            }
        }
    }

    private void tickBreath(ServerLevel level, int tick) {
        Vec3 mouth = position().add(aim().scale(2.2)).add(0, 1.6, 0);
        if (tick == 0) {
            playSound(OldCinderModule.INHALE, 2, 1);
        } else if (tick < BREATH.windUp()) {
            WarningParticles.send(level, ParticleTypes.SMOKE, mouth.x, mouth.y, mouth.z, 2, 0.2, 0.2, 0.2, 0.01);
        }
        if (!BREATH.isActive(tick)) {
            return;
        }
        if (getTarget() != null) {
            turnAim(getTarget().position(), BREATH_TURN);
        }
        int since = tick - BREATH.windUp();
        if (since % BREATH_EVERY == 0) {
            playSound(OldCinderModule.BREATH_SOUND, 2, 1);
            nextStrike();
            strikeInFront(BREATH, 50);
        }
        for (int i = 0; i < 6; i++) {
            // Without a count the three offsets are a direction.
            Vec3 way = aim().yRot((random.nextFloat() - 0.5F) * (float) Math.toRadians(50)).add(0, -0.12, 0);
            WarningParticles.send(level, ParticleTypes.FLAME, mouth.x, mouth.y, mouth.z, 0, way.x, way.y, way.z, 0.45);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == BREATH) {
            victim.igniteForSeconds(4);
        }
    }

    // The howl

    @Override
    protected void onPhase(ServerLevel level, int phase) {
        isHowlDue = phase > 1;
    }

    private void tickHowl(ServerLevel level, int tick) {
        if (tick == HOWL.windUp() / 2) {
            // The head is up.
            playSound(OldCinderModule.HOWL_SOUND, 3, 1);
        } else if (tick == HOWL.windUp()) {
            // Only now, so that water during the wind-up delays the howl and nothing more.
            isHowlDue = false;
            call(level, WOLVES_AT);
            call(level, -WOLVES_AT);
        }
    }

    /** Brings one ordinary wolf of a pack, which goes when the fight is over. */
    private void call(ServerLevel level, int x) {
        Emberwolf wolf = EmberwolfModule.TYPE.entity().create(level, EntitySpawnReason.REINFORCEMENT);
        Vec3 at = arena().standAt(x, 1, 0);
        wolf.snapTo(at.x, at.y, at.z, getYRot(), 0);
        wolf.setBeastLevel(beastLevel());
        wolf.finalizeSpawn(level, level.getCurrentDifficultyAt(wolf.blockPosition()), EntitySpawnReason.REINFORCEMENT, null);
        wolf.follow(getUUID());
        wolf.setPersistenceRequired();
        level.addFreshEntity(wolf);
        wolf.addTag(CALLED);
        wolf.setTarget(getTarget());
        wolves.add(wolf);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.6, at.z, 40, 0.5, 0.5, 0.5, 0.03);
    }

    /** Sends the wolves away that are still there. */
    private void dismissWolves(ServerLevel level) {
        for (Emberwolf wolf : wolves) {
            if (wolf.isAlive()) {
                level.sendParticles(ParticleTypes.CLOUD, wolf.getX(), wolf.getY(0.5), wolf.getZ(), 20, 0.3, 0.3, 0.3, 0.03);
                wolf.discard();
            }
        }
        wolves.clear();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) {
            dismissWolves(level);
        }
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        if (level() instanceof ServerLevel level) {
            dismissWolves(level);
        }
    }

    // The wildfire run

    /** Backs up to the wall, runs half round the room and then straight back through the middle. */
    private void tickWildfire(ServerLevel level, int tick) {
        Vec3 middle = arena().standAt(0, 1, 0);
        if (tick == 0) {
            nextWildfire = tickCount + WILDFIRE_EVERY;
            runFrom = Math.atan2(getZ() - middle.z, getX() - middle.x);
            runTurn = random.nextBoolean() ? 1 : -1;
            playSound(OldCinderModule.CLAWS, 2, 1);
        } else if (tick == WILDFIRE.windUp()) {
            playSound(OldCinderModule.ROAR, 2, 1.2F);
        }
        if (tick < WILDFIRE.windUp()) {
            turnAim(middle, 20);
            runTo(wall(middle, runFrom), 0.5);
        }
        double done = (tick - WILDFIRE.windUp() + 1) / (double) WILDFIRE.active();
        if (done < ROUND && tick % 3 == 0) {
            // A line of sparks shows where it will cross the room.
            for (double along = -1; along <= 1; along += 0.1) {
                Vec3 spark = middle.add(wall(middle, runFrom).subtract(middle).scale(along));
                WarningParticles.send(level, ParticleTypes.SMALL_FLAME, spark.x, spark.y + 0.1, spark.z, 1, 0.3, 0.05, 0.3, 0);
            }
        }
        if (WILDFIRE.isActive(tick)) {
            Vec3 next = done < ROUND ? wall(middle, runFrom + runTurn * Math.PI * done / ROUND)
                    : wall(middle, runFrom + Math.PI).lerp(wall(middle, runFrom), (done - ROUND) / (1 - ROUND));
            turnAim(next, 45);
            runTo(next, 1.4);
            strikeAround(position(), RUN_RADIUS, WILDFIRE);
            trail.add(new Flame(position(), tickCount + TRAIL_FOR));
        }
    }

    /** The point of its run along the wall that lies in this direction. The room has blunt corners, and so has its way. */
    private static Vec3 wall(Vec3 middle, double angle) {
        double x = Math.cos(angle);
        double z = Math.sin(angle);
        double straight = 11 / Math.max(Math.abs(x), Math.abs(z));
        double corner = OldCinderArena.CORNER / (Math.abs(x) + Math.abs(z)) - 2;
        return middle.add(new Vec3(x, 0, z).scale(Math.min(straight, corner)));
    }

    /** Moves towards a point, by no more than this many blocks in a tick. */
    private void runTo(Vec3 point, double speed) {
        Vec3 way = point.subtract(position()).multiply(1, 0, 1);
        double length = way.length();
        Vec3 step = length > speed ? way.scale(speed / length) : way;
        setDeltaMovement(step.x, getDeltaMovement().y, step.z);
    }

    private void tickTrail(ServerLevel level) {
        while (!trail.isEmpty() && trail.getFirst().until <= tickCount) {
            trail.removeFirst();
        }
        if (tickCount % 4 != 0 || trail.isEmpty()) {
            return;
        }
        // Looked for once and not at every flame, because there are up to sixty.
        List<LivingEntity> inside = level.getEntitiesOfClass(LivingEntity.class, AABB.of(arena().bounds()), this::burns);
        for (Flame flame : trail) {
            WarningParticles.send(level, ParticleTypes.FLAME, flame.at.x, flame.at.y + 0.1, flame.at.z, 1, 0.4, 0.05, 0.4, 0.01);
            AABB fire = AABB.ofSize(flame.at, 1.6, 1, 1.6);
            inside.stream().filter(victim -> victim.getBoundingBox().intersects(fire)).forEach(victim -> victim.igniteForSeconds(3));
        }
    }

    /** Fire would be seen even on those whom it can't hurt, such as players in Creative. */
    private boolean burns(LivingEntity victim) {
        return mayStrike(victim) && canAttack(victim);
    }

    // Water

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel level && isAlive() && arena() != null) {
            tickTrail(level);
            for (int i = 0; i < refill.length; i++) {
                tickTank(level, i);
            }
        }
    }

    /** Tips the tank that this block belongs to, if it is full. */
    void tip(BlockPos block) {
        for (int i = 0; i < refill.length; i++) {
            BlockPos tank = OldCinderArena.TANKS.get(i);
            if (arena().at(tank.getX(), tank.getY(), tank.getZ()).closerThan(block, 3) && refill[i] == 0) {
                refill[i] = REFILL;
                level().playSound(null, block, OldCinderModule.TANK, SoundSource.BLOCKS, 2, 1);
            }
        }
    }

    /** Whether his middle is over the drain of this tank, so that the player can see whether the water will work. */
    private boolean isUnder(BlockPos tank) {
        if (arena() == null) {
            return false;
        }
        Vec3 drain = arena().standAt(tank.getX(), 1, tank.getZ());
        return Math.abs(getX() - drain.x) <= 2.5 && Math.abs(getZ() - drain.z) <= 2.5;
    }

    private void tickTank(ServerLevel level, int index) {
        BlockPos tank = OldCinderArena.TANKS.get(index);
        BlockPos lever = arena().at(OldCinderArena.leverOf(tank).getX(), OldCinderArena.LEVER_HEIGHT, OldCinderArena.leverOf(tank).getZ());
        BlockState state = level.getBlockState(lever);
        boolean isPulled = state.getBlock() instanceof LeverBlock && state.getValue(LeverBlock.POWERED);
        if (refill[index] > 0) {
            refill[index]--;
        } else if (isPulled) {
            tip(arena().at(tank.getX(), tank.getY(), tank.getZ()));
        }
        // The lever shows whether the tank is empty, however it was tipped.
        if (state.getBlock() instanceof LeverBlock && isPulled != refill[index] > 0) {
            level.setBlockAndUpdate(lever, state.setValue(LeverBlock.POWERED, refill[index] > 0));
        }
        int since = REFILL - refill[index];
        if (since >= WATER_AFTER && since < WATER_AFTER + WATER_FOR) {
            pour(level, tank);
        }
    }

    private void pour(ServerLevel level, BlockPos tank) {
        Vec3 drain = arena().standAt(tank.getX(), 1, tank.getZ());
        level.sendParticles(ParticleTypes.FALLING_WATER, drain.x, drain.y + 4.5, drain.z, 25, 1, 0.3, 1, 0);
        level.sendParticles(ParticleTypes.SPLASH, drain.x, drain.y + 0.1, drain.z, 20, 1.2, 0, 1.2, 0);
        for (LivingEntity wet : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(drain.add(0, 2, 0), 5, 4, 5))) {
            wet.clearFire();
            if (wet instanceof Emberwolf wolf) {
                wolf.soak();
            }
        }
        if (isUnder(tank) && open(PUT_OUT_FOR)) {
            playEntityOnFireExtinguishedSound();
            level.sendParticles(ParticleTypes.CLOUD, getX(), getY(0.7), getZ(), 40, 0.8, 0.6, 0.8, 0.05);
        }
    }

    // Sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return OldCinderModule.AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return OldCinderModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return OldCinderModule.DEATH;
    }
}

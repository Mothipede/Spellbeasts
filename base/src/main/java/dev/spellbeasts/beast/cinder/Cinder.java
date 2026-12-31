package dev.spellbeasts.beast.cinder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.GroundMark;
import dev.spellbeasts.beast.SpellBoss;
import dev.spellbeasts.boss.Show;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Old Cinder, the spell boss of the Nether: the first of the Emberwolves, burnt hollow, with a chain on its collar that nobody
 * holds any more. Before it leaps it crouches, and then the chain lies on the ground. Whoever dares to grab it there pulls it
 * off its feet.
 */
public final class Cinder extends SpellBoss {
    static final Attack LUNGE = new Attack("lunge", 18, 12, 24, 9, 10);
    static final Attack SWIPE = new Attack("swipe", 14, 4, 14, 3.5F, 8);
    static final Attack TAIL = new Attack("tail", 14, 6, 14, 3.5F, 7);
    static final Attack CHAIN = new Attack("chain", 18, 20, 18, 6, 9);
    static final Attack BREATH = new Attack("breath", 26, 40, 20, 8, 3);
    /** Runs round its target, leaves a ring of fire behind, and then goes straight through the middle of it. */
    static final Attack WILDFIRE = new Attack("wildfire", 28, 60, 30, 0, 10);
    /** Howls until the ceiling of the Nether comes down, burning. */
    static final Attack HOWL = new Attack("howl", 26, 52, 22, 0, 8);

    static final int PULLED_FOR = 80;
    /** How far a hand reaches to its chain. */
    private static final double GRAB = 4;

    // Lunge
    private static final double LUNGE_SPEED = 0.75;
    private static final double LUNGE_RADIUS = 1.7;
    private static final double LEAPS_AGAIN_FROM = 4;

    private static final int TRAIL_FOR = 45;
    private static final double LANDS = 5;

    // Swipe
    private static final int ROW = 5;
    private static final float ROWS_APART = 30;

    // Chain: twice round, and down onto the floor
    private static final float ROUNDS = 720;
    private static final double CHAIN_SLAM = 4;

    // Breath
    /** Degrees a tick. A player who runs round it is faster. */
    private static final float BREATH_TURN = 2;
    private static final float BREATH_ANGLE = 50;
    private static final int BREATH_EVERY = 10;
    private static final int BURNS = 4;

    // Wildfire
    private static final double RING = 5.5;
    /** The part of its run that goes round. The rest goes through the middle. */
    private static final double ROUND = 0.72;
    private static final double RUN_SPEED = 1.1;
    private static final double RUN_RADIUS = 1.8;
    static final int FIRE_FOR = 80;
    private static final int WILDFIRE_PAUSE = 14 * 20;

    private static final int ERUPTS_AFTER = 26;
    private static final float ERUPTION = 2.6F;

    // Howl
    private static final int ROCK_EVERY = 7;
    private static final int ROCK_FALLS_FOR = 24;
    private static final float ROCK_RADIUS = 1.8F;
    private static final Vec3 ROCK_FROM = new Vec3(4, 14, 3);
    private static final int HOWL_PAUSE = 12 * 20;

    private static final double CLOSE = 4;

    /** Set at the start of its run: the middle of its ring, where on it the run starts, as an angle, and which way round it goes. */
    private Vec3 middle = Vec3.ZERO;
    private double runFrom;
    private int runTurn;
    private boolean hasLeapt;
    private final List<Flame> fire = new ArrayList<>();

    /** A burning spot on the ground. */
    private record Flame(Vec3 at, int until) {
    }

    Cinder(EntityType<? extends Cinder> entityType, Level level) {
        super(entityType, level);
    }

    // The chain

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (shownAttack() != LUNGE || attackTicks() >= LUNGE.windUp() || distanceTo(player) > GRAB) {
            return super.mobInteract(player, hand);
        }
        if (level() instanceof ServerLevel && open(PULLED_FOR)) {
            // Otherwise a blow from just before would swallow the first good one.
            damageCooldownTime = 0;
            playSound(CinderModule.PULL, 2, 1);
        }
        // Also on the client, so that the shield or bow in the hand isn't used as well.
        return InteractionResult.SUCCESS;
    }

    // Choosing

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        hasLeapt = false;
        boolean isSeen = hasLineOfSight(target);
        boolean isBehind = isAtItsBack(target);
        return choose()
                .add(isBehind && distance < CLOSE + 1, TAIL, 12)
                .add(distance < CLOSE, SWIPE, 8)
                .add(distance < CHAIN.reach(), CHAIN, isCrowded() ? 9 : 4)
                .add(isSeen && distance < BREATH.reach() - 1, BREATH, 2)
                .add(isSeen && distance < LUNGE.reach() + 2 && distance > 2.5, LUNGE, 7)
                .add(isSeen && onGround() && distance < 12 && hasRested(WILDFIRE, WILDFIRE_PAUSE), WILDFIRE, isKeptAway() ? 8 : 4)
                .add(isSeen && distance > CLOSE && distance < 16 && hasRested(HOWL, HOWL_PAUSE), HOWL, isKeptAway() ? 8 : 4)
                .pick();
    }

    @Override
    protected int restAfter(Attack attack) {
        return isWeak() ? 12 : attack == SWIPE || attack == TAIL ? 16 : 26;
    }

    /** The tail aims by itself, at whoever is behind it, and its run follows its own way. */
    @Override
    protected float turnSpeed() {
        return currentAttack() == TAIL || currentAttack() == WILDFIRE ? 0 : 14;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        // Up close it leaps straight at its target. Aimed ahead, it would leave them no way out there.
        return attack == LUNGE && distance > CLOSE ? AIM_LOCK + distance / LUNGE_SPEED : AIM_LOCK;
    }

    // Attacking

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == LUNGE) {
            tickLunge(level, tick);
        } else if (attack == BREATH) {
            tickBreath(level, tick);
        } else if (attack == WILDFIRE) {
            tickWildfire(tick);
        } else if (attack == CHAIN) {
            tickChain(tick);
        } else if (attack == HOWL) {
            tickHowl(level, tick);
        } else {
            if (tick == 0) {
                playSound(CinderModule.GROWL, 1.5F, 1);
            } else if (tick == attack.windUp()) {
                playSound(CinderModule.SWING, 2, 1);
                rake(attack == TAIL ? aim().scale(-1) : aim());
            }
            if (attack.isActive(tick)) {
                if (attack == TAIL) {
                    strikeToward(aim().scale(-1), TAIL, 140);
                } else {
                    strikeInFront(attack, 100);
                }
            }
        }
    }

    private ParticleOptions flame() {
        return showsSecondSkin() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME;
    }

    private BlockState fire() {
        return (showsSecondSkin() ? Blocks.SOUL_FIRE : Blocks.FIRE).defaultBlockState();
    }

    /** Sets the floor on fire here. Only for a while, and no block burns. */
    private void burn(Vec3 at, double height, int life) {
        Vec3 on = floor(at);
        Show.of(this, Show.Kind.SPIKE, on, random.nextInt(360), life).size(height).block(fire()).appear();
        fire.add(new Flame(on, tickCount + life));
    }

    /** Three rows of flames run on from its claws. */
    private void rake(Vec3 way) {
        for (int row = -1; row <= 1; row++) {
            Vec3 along = way.yRot((float) Math.toRadians(row * ROWS_APART));
            for (int i = 0; i < ROW; i++) {
                Vec3 at = position().add(along.scale(2.4 + 1.1 * i));
                double height = 1.6 + 0.35 * i;
                later(i + 1, () -> burn(at, height, 18));
            }
        }
    }

    private void tickChain(int tick) {
        int since = tick - CHAIN.windUp();
        float yaw = yawOf(aim());
        if (tick == 0) {
            playSound(CinderModule.RATTLE, 1.5F, 1);
        } else if (since == 0) {
            Show.of(this, Show.Kind.CHAIN, position(), yaw, CHAIN.active()).size(CHAIN.reach()).wide(ROUNDS).block(Blocks.MAGMA_BLOCK.defaultBlockState())
                    .hits(victim -> strike(victim, CHAIN)).appear();
        } else if (since == CHAIN.active()) {
            Vec3 ball = position().add(aim().scale(CHAIN.reach()));
            playSound(CinderModule.CRASH, 2, 1);
            wave(ball, yaw, 180, CHAIN_SLAM, 8, CHAIN).appear();
            burn(ball, 3, 30);
        }
        if (CHAIN.isActive(tick) && since % 7 == 0) {
            playSound(CinderModule.LASH, 2, 1);
        }
    }

    private void tickHowl(ServerLevel level, int tick) {
        int since = tick - HOWL.windUp();
        if (tick == 0) {
            playSound(CinderModule.INHALE, 2, 1);
        } else if (since == 0) {
            playSound(CinderModule.HOWL_SOUND, 3, 1);
        }
        if (!HOWL.isActive(tick) || since % ROCK_EVERY != 0 || getTarget() == null) {
            return;
        }
        Vec3 target = aimedPlace(HOWL, getTarget());
        rock(level, target);
        for (int i = 0; i < 2; i++) {
            rock(level, target.add(Vec3.directionFromRotation(0, random.nextInt(360)).scale(3.5 + random.nextFloat() * 5)));
        }
    }

    private void rock(ServerLevel level, Vec3 place) {
        Vec3 at = floor(place);
        GroundMark.place(this, HOWL, GroundMark.Style.EMBER, at, ROCK_RADIUS, ROCK_FALLS_FOR);
        Show.of(this, Show.Kind.FALL, at, 0, ROCK_FALLS_FOR).size(1.3).block(Blocks.MAGMA_BLOCK.defaultBlockState()).from(above(at, ROCK_FROM)).appear();
        later(ROCK_FALLS_FOR, () -> {
            level.playSound(null, BlockPos.containing(at), CinderModule.CRASH, getSoundSource(), 1.5F, 1);
            level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.3, at.z, 10, 0.5, 0.2, 0.5, 0);
            nextStrike();
            strikeAround(at, ROCK_RADIUS, HOWL);
            wave(at, 0, 180, ROCK_RADIUS + 0.8, 5, HOWL).hits(null).appear();
            burn(at, 2.6, 40);
        });
    }

    private void tickLunge(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(CinderModule.RATTLE, 2, 1);
            playSound(CinderModule.GROWL, 2, 1);
        } else if (tick == LUNGE.windUp()) {
            setDeltaMovement(getDeltaMovement().add(0, 0.35, 0));
            playSound(CinderModule.LEAP, 2, 1);
        }
        if (LUNGE.isActive(tick)) {
            dash(isEdgeAhead(LUNGE_SPEED, 1, 3) ? 0 : LUNGE_SPEED);
            if (tick % 2 == 0) {
                burn(position(), 1.7, TRAIL_FOR);
            }
            strikeAround(position(), LUNGE_RADIUS, LUNGE);
        } else if (tick == LUNGE.windUp() + LUNGE.active()) {
            playSound(CinderModule.LAND, 2, 1);
            wave(position(), 0, 180, LANDS, 9, LUNGE).block(fire()).appear();
            // Nobody is done with it after one step aside: once more, and that is one more time for its chain.
            if (!hasLeapt && getTarget() != null && distanceTo(getTarget()) >= LEAPS_AGAIN_FROM) {
                hasLeapt = true;
                startAttack(LUNGE);
            }
        }
    }

    private void tickBreath(ServerLevel level, int tick) {
        Vec3 mouth = position().add(aim().scale(2.2)).add(0, 1.6, 0);
        if (tick == 0) {
            playSound(CinderModule.INHALE, 2, 1);
        } else if (tick < BREATH.windUp()) {
            WarningParticles.send(level, ParticleTypes.SMOKE, mouth.x, mouth.y, mouth.z, 2, 0.2, 0.2, 0.2, 0.01);
        }
        if (!BREATH.isActive(tick)) {
            return;
        }
        if (getTarget() != null) {
            turnAim(getTarget().position(), BREATH_TURN);
        }
        if ((tick - BREATH.windUp()) % BREATH_EVERY == 0) {
            playSound(CinderModule.BREATH_SOUND, 2, 1);
            nextStrike();
            strikeInFront(BREATH, BREATH_ANGLE);
        }
        if (tick % 4 == 0) {
            // What it breathes out rolls along the floor in walls of fire.
            wave(position().add(aim()), yawOf(aim()), BREATH_ANGLE / 2, BREATH.reach() + 1, 12, BREATH).hits(null).block(fire()).appear();
        }
        if (tick % 5 == 0) {
            burn(position().add(aim().yRot((random.nextFloat() - 0.5F) * (float) Math.toRadians(BREATH_ANGLE)).scale(4 + random.nextFloat() * 5)), 1.5, 50);
        }
        for (int i = 0; i < 6; i++) {
            // Without a count the three offsets are a direction.
            Vec3 way = aim().yRot((random.nextFloat() - 0.5F) * (float) Math.toRadians(BREATH_ANGLE)).add(0, -0.12, 0);
            WarningParticles.send(level, flame(), mouth.x, mouth.y, mouth.z, 0, way.x, way.y, way.z, 0.45);
        }
    }

    private void tickWildfire(int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            playSound(CinderModule.CLAWS, 2, 1);
            middle = target == null ? position() : target.position();
            runFrom = Math.atan2(getZ() - middle.z, getX() - middle.x);
            runTurn = random.nextBoolean() ? 1 : -1;
        } else if (tick == WILDFIRE.windUp()) {
            playSound(CinderModule.ROAR, 3, 1);
        }
        if (tick < WILDFIRE.windUp()) {
            // It gets to where the run begins, with its eyes on the middle.
            runTo(onRing(runFrom), 0.4);
            turnAim(middle, 20);
        } else if (WILDFIRE.isActive(tick)) {
            double done = (tick - WILDFIRE.windUp() + 1) / (double) WILDFIRE.active();
            if (done >= ROUND && tick % 2 == 0) {
                nextStrike();
            }
            runTo(done < ROUND ? onRing(runFrom + runTurn * Math.TAU * done / ROUND)
                    : onRing(runFrom).lerp(onRing(runFrom + Math.PI), (done - ROUND) / (1 - ROUND)), RUN_SPEED);
            strikeAround(position(), RUN_RADIUS, WILDFIRE);
            if (onGround() && tick % 2 == 0) {
                burn(position(), done < ROUND ? 2.8 : 1.7, FIRE_FOR);
            }
            if (tick == WILDFIRE.windUp() + (int) (WILDFIRE.active() * ROUND)) {
                erupt();
            }
        } else if (tick == WILDFIRE.windUp() + WILDFIRE.active()) {
            dash(0);
            playSound(CinderModule.CLAWS, 2, 1);
        }
    }

    /** Once it is through, the middle of the ring goes up. */
    private void erupt() {
        Vec3 at = floor(middle);
        GroundMark.place(this, WILDFIRE, GroundMark.Style.EMBER, at, ERUPTION, ERUPTS_AFTER);
        later(ERUPTS_AFTER, () -> {
            playSound(CinderModule.CRASH, 3, 1);
            nextStrike();
            strikeAround(at, ERUPTION, WILDFIRE);
            Show.of(this, Show.Kind.SPIKE, at, 0, 34).size(9).block(fire()).appear();
            for (int i = 0; i < 6; i++) {
                Vec3 beside = at.add(Vec3.directionFromRotation(0, i * 60).scale(1.5));
                Show.of(this, Show.Kind.SPIKE, beside, i * 60, 26).size(5).block(fire()).appear();
            }
            wave(at, 0, 180, RING + 1, 12, WILDFIRE).block(fire()).appear();
        });
    }

    private Vec3 onRing(double angle) {
        return middle.add(Math.cos(angle) * RING, 0, Math.sin(angle) * RING);
    }

    /** Runs towards a point, no faster than this, and not over an edge. */
    private void runTo(Vec3 point, double speed) {
        turnAim(point, 60);
        double step = Math.min(speed, point.subtract(position()).horizontalDistance());
        dash(isEdgeAhead(step, 1, 3) ? 0 : step);
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == BREATH || attack == WILDFIRE) {
            victim.igniteForSeconds(BURNS);
        } else if (attack == CHAIN || attack == HOWL) {
            toss(victim, victim.position().subtract(position()), 0.7);
        }
    }

    // The fire it leaves

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel level) {
            burn(level);
        }
    }

    /** For the tests. */
    boolean hasFire() {
        return !fire.isEmpty();
    }

    private void burn(ServerLevel level) {
        fire.removeIf(flame -> flame.until <= tickCount || !isAlive());
        if (tickCount % 4 != 0 || fire.isEmpty()) {
            return;
        }
        // Looked for once and not at every flame, because there are up to sixty.
        AABB all = fire.stream().map(flame -> AABB.ofSize(flame.at, 2, 4, 2)).reduce(AABB::minmax).orElseThrow();
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, all,
                victim -> mayStrike(victim) && canAttack(victim));
        for (Flame flame : fire) {
            WarningParticles.send(level, flame(), flame.at.x, flame.at.y + 0.4, flame.at.z, 1, 0.3, 0.3, 0.3, 0.01);
            AABB spot = AABB.ofSize(flame.at, 1.2, 1, 1.2);
            near.stream().filter(victim -> victim.getBoundingBox().intersects(spot)).forEach(victim -> victim.igniteForSeconds(BURNS));
        }
    }
}

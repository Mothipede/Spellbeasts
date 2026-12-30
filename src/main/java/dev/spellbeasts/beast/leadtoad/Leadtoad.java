package dev.spellbeasts.beast.leadtoad;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.GroundRing;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Too heavy to push and hard to hurt, as long as it sits on the ground. While it hops it weighs nothing, and any hit bats
 * it away like a ball. It lands on its back.
 */
public class Leadtoad extends BeastEntity {
    static final Attack HOP = new Attack("hop", 14, 18, 12, 6, 14);
    static final Attack HIGH_HOP = new Attack("high_hop", 22, 44, 24, 16, 18);
    static final Attack TONGUE = new Attack("tongue", 14, 6, 14, 7, 7);
    static final Attack HEAVY = new Attack("heavy", 24, 40, 16, 6, 13);
    /**
     * Rare: it jumps on the spot, turns over and smites the ground with the spiked ball on its back. A shock runs along the ground from
     * there; jump over it. Then it lies belly up for a moment, where no lead covers it.
     */
    static final Attack QUAKE = new Attack("quake", 26, 22, 16, 9, 14);
    /** Rare: it swings its spiked ball once around on its tongue, just above the ground. Jump over that too, or step back. */
    static final Attack LASH = new Attack("lash", 18, 24, 16, 6, 11);

    /** Times its usual speed attribute. The game squares it, so this makes 4.6 blocks a second out of 2.5. */
    private static final double HURRY = 1.356;

    // Hop
    private static final double HOP_RADIUS = 1.8;
    /** With this speed upwards, gravity brings it back to the same height after {@link #HOP_FLIGHT} ticks. */
    private static final double HOP_RISE = 0.665;
    private static final int HOP_FLIGHT = 17;
    /** How often it hops without a rest when it is weak. */
    private static final int WEAK_HOPS = 3;

    // High hop
    private static final int HIGH_HOP_FROM_LEVEL = 3;
    private static final int HIGH_HOP_PAUSE = 10 * 20;
    public static final float HIGH_HOP_RADIUS = 2.5F;
    /** It needs this much free height, or the player would never lose sight of it. */
    private static final int LOWEST_CEILING = 8;
    private static final int HIGHEST = 18;
    private static final int RISES_FOR = 8;
    /** Its shadow runs just ahead of the target for so long, and then stands still for the 20 ticks until it lands. */
    private static final int FOLLOWS_FOR = 24;
    private static final int FALLS_FOR = 8;
    /** Faster than anyone runs, so that the shadow always catches up. */
    private static final double FOLLOW_SPEED = 0.8;

    // Tongue
    private static final double TONGUE_FROM = 3;
    /** Ticks until it is fully out, as in the animation. */
    private static final int TONGUE_GROWS = 4;
    private static final double TONGUE_WIDTH = 0.25;
    private static final double TONGUE_PULL = 4;

    /** So soon after the tongue has caught someone it goes on, usually with a hop onto them. */
    private static final int REST_AFTER_CATCH = 6;

    // Heavy
    private static final int HEAVY_PAUSE = 12 * 20;
    private static final double HEAVY_WITHIN = 5;
    /** In blocks a tick, half of what a walking player does. Someone who stands still ends up next to it. */
    private static final double DRAG = 0.1;
    private static final double STAMP_RADIUS = 2.5;

    // What only a rare one does
    /** From this tick of the quake on it is in the air, and comes down just before the shock sets off. */
    static final int QUAKE_JUMPS = 11;
    private static final double QUAKE_RISE = 0.5;
    /** In this tick of the quake it is back on its feet. */
    private static final int QUAKE_ON_ITS_FEET = 54;
    /** Seconds for which the metal burns that it splashes about when it comes down. */
    private static final int BURNS = 3;
    /** How far the tongue turns in a tick, in degrees: once around. */
    private static final float LASH_TURN = 360F / LASH.active();
    /** Whoever has their feet this high above its own is over the tongue. */
    private static final double LASH_HEIGHT = 0.5;
    /** How far it throws, in blocks. */
    private static final double LASH_THROW = 3;

    // The trick
    /** The part of a blow that gets through the lead. Enough to win without the trick, but slowly. */
    private static final float ON_THE_GROUND = 0.4F;
    /** How far it flies, in blocks, and the speeds that carry it there. */
    private static final double BAT_LENGTH = 8;
    private static final double BAT_SPEED = 1.05;
    private static final double BAT_RISE = 0.4;
    /** About how long it flies then. It is open all the while, but the time on its back is what counts. */
    private static final int BAT_FLIGHT = 14;
    private static final int OPEN = 80;
    /** After this it can be opened again: only then does it hop, or a good hit would be for nothing. */
    private static final int NO_HOP_AFTER_OPEN = 50;
    private static final float BALL_DAMAGE = 5;

    /** This many ticks after an attack has begun, a rare one is hot, and it stays so for as long after it. */
    private static final int BLAZES = 5;

    /** Makes a helper hop every 4 seconds, with the attack itself. */
    private static final int HELPER_REST = 36;
    /** Loud enough to be heard 40 blocks away. */
    private static final float CALL_VOLUME = 2.5F;
    /** With the chance that the game adds, it calls about every 3 seconds. */
    private static final int CALL_PAUSE = 20;
    /** The light under its plates. */
    private static final DustParticleOptions GLOW = new DustParticleOptions(0xCDB8FF, 1);

    private @Nullable Attack lastAttack;
    private long nextHopAt;
    private long nextHighHopAt;
    private long nextHeavyAt;
    /** A rare one uses its own big attacks in turn with those that every toad has. */
    private boolean isRareTurn = true;
    /** Whether its last rare attack was the quake. The two take turns. */
    private boolean hasQuaked;
    private final GroundRing ring = new GroundRing(this, QUAKE);
    private int hopsInRow;
    /** Whether the current hop or high hop has come down. */
    private boolean landed;
    /** How far the current hop goes, in blocks. */
    private double hopLength;
    /** How far up and down the current high hop goes, in blocks a tick. */
    private double riseSpeed;
    private double fallSpeed;
    /** Whether the tongue has touched somebody already. */
    private boolean tongueStuck;
    /** Whether the tongue has pulled somebody in, and not just met a shield. */
    private boolean hasCaught;

    /** Client: the height of the ground under it during a high hop, otherwise not a number. */
    private double shadowHeight = Double.NaN;

    public Leadtoad(EntityType<? extends Leadtoad> type, Level level) {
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
        Attack next = isHelper() ? distance <= HOP.reach() ? HOP : null : pickWild(target, distance);
        if (next != null) {
            lastAttack = next;
            hopsInRow = 0;
        }
        return next;
    }

    /**
     * Near its target, the two big attacks only come after a small one, so they never follow each other. From far away the
     * high hop may come at any time, or an archer who keeps away would have nothing to fear.
     */
    private @Nullable Attack pickWild(LivingEntity target, double distance) {
        long now = level().getGameTime();
        boolean isAfterSmallOne = lastAttack == HOP || lastAttack == TONGUE;
        if (isRare() && isRareTurn && isAfterSmallOne && now >= nextHopAt && distance <= LASH.reach()) {
            isRareTurn = false;
            hasQuaked = !hasQuaked;
            return hasQuaked ? QUAKE : LASH;
        }
        // Before the high hop, because its pause is longer. The high hop is ready every time and would never let it have a turn.
        if (isAfterSmallOne && now >= nextHeavyAt && distance <= HEAVY_WITHIN) {
            // A rare one has fewer turns for it, and would never get round to the high hop.
            nextHeavyAt = now + (isRare() ? 2 : 1) * HEAVY_PAUSE;
            isRareTurn = true;
            return HEAVY;
        }
        if ((isAfterSmallOne || isFar(distance)) && (beastLevel() >= HIGH_HOP_FROM_LEVEL || !SpellbeastsConfig.isExtended()) && now >= nextHighHopAt && now >= nextHopAt
                && distance <= HIGH_HOP.reach() && Math.min(freeAbove(this), freeAbove(target)) >= LOWEST_CEILING) {
            nextHighHopAt = now + HIGH_HOP_PAUSE;
            isRareTurn = true;
            return HIGH_HOP;
        }
        if (lastAttack != TONGUE && distance >= TONGUE_FROM && distance <= TONGUE.reach() && isLevelWith(target)) {
            return TONGUE;
        }
        return distance <= HOP.reach() && now >= nextHopAt ? HOP : null;
    }

    /** Whether only the high hop reaches a target at this distance. */
    private static boolean isFar(double distance) {
        return distance > TONGUE.reach();
    }

    /** Slow, but it hurries when its target is far away: nobody gets rid of it by walking, only by sprinting. */
    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        walkTo(target, isFar(distance) ? HURRY : 1);
    }

    /** How many blocks of free height there are above the creature's feet, up to the height of a high hop. */
    private static int freeAbove(LivingEntity creature) {
        BlockPos.MutableBlockPos pos = creature.blockPosition().mutable();
        int free = 0;
        while (free < HIGHEST && creature.level().getBlockState(pos).getCollisionShape(creature.level(), pos).isEmpty()) {
            pos.move(Direction.UP);
            free++;
        }
        return free;
    }

    /** The tongue goes straight ahead, so it reaches neither up nor down a cliff. */
    private boolean isLevelWith(LivingEntity target) {
        return Math.abs(target.getY() - getY()) <= 1.5;
    }

    /** Whoever turns round just before the lava must not make it hop in, where nobody can fight it. */
    @Override
    protected Vec3 aimedPlace(Attack attack, LivingEntity target) {
        Vec3 place = super.aimedPlace(attack, target);
        return attack == HOP && Abyss.isBelow(level(), place) ? target.position() : place;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == HOP ? AIM_LOCK + HOP_FLIGHT : attack == TONGUE ? AIM_LOCK + TONGUE_GROWS / 2.0 : 0;
    }

    @Override
    protected int restAfter(Attack attack) {
        return isHelper() ? HELPER_REST : attack == TONGUE && hasCaught ? REST_AFTER_CATCH : super.restAfter(attack);
    }

    /** Helping from a book, it hits twice as hard as other beasts, but only every 4 seconds. */
    @Override
    protected float damageOf(Attack attack) {
        return isHelper() ? super.damageOf(attack) * 2 : super.damageOf(attack);
    }

    // Attacks

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == HOP) {
            tickHop(level, tick);
        } else if (attack == HIGH_HOP) {
            tickHighHop(level, tick);
        } else if (attack == TONGUE) {
            tickTongue(level, tick);
        } else if (attack == QUAKE) {
            tickQuake(level, tick);
        } else if (attack == LASH) {
            tickLash(level, tick);
        } else {
            tickHeavy(level, tick);
        }
    }

    private void tickHop(ServerLevel level, int tick) {
        int flown = tick - HOP.windUp();
        if (tick == 0) {
            hopsInRow++;
            playSound(LeadtoadModule.SQUAT);
        }
        if (tick == HOP.windUp() - AIM_LOCK) {
            // Its aim is fixed now, so the place where it lands is too.
            LivingEntity target = getTarget();
            hopLength = target == null ? HOP.reach()
                    : Math.min(aimedPlace(HOP, target).subtract(position()).horizontalDistance(), HOP.reach());
        }
        if (flown == 0) {
            takeOff();
            setDeltaMovement(0, HOP_RISE, 0);
        } else if (flown > 0 && !landed && isDown()) {
            land(level, HOP, HOP_RADIUS, tick);
        }
        if (flown >= 0 && !landed) {
            // Longer in the air than usual means that the ground is lower there. Then it drops straight down.
            dash(flown < HOP_FLIGHT ? hopLength / HOP_FLIGHT : 0);
        }
        if (tick == HOP.length() - 1 && isWeak() && !isHelper() && hopsInRow < WEAK_HOPS && getTarget() != null) {
            startAttack(HOP);
        }
    }

    private void tickHighHop(ServerLevel level, int tick) {
        int flown = tick - HIGH_HOP.windUp();
        LivingEntity target = getTarget();
        if (tick == 0) {
            playSound(LeadtoadModule.SQUAT, 1, 0.8F);
        }
        if (flown == 0) {
            int height = target == null ? freeAbove(this) : Math.min(freeAbove(this), freeAbove(target));
            // One less, for its own body.
            riseSpeed = (height - 1.0) / RISES_FOR;
            takeOff();
        } else if (flown > 0 && !landed && isDown()) {
            land(level, HIGH_HOP, HIGH_HOP_RADIUS, tick);
        }
        if (flown < 0 || landed) {
            return;
        }
        if (flown == FOLLOWS_FOR) {
            playSound(LeadtoadModule.FALL, 2, 1);
        }
        if (flown == HIGH_HOP.active() - FALLS_FOR) {
            double drop = getY() - groundHeight(level, getX(), getY(), getZ(), 2 * HIGHEST);
            // Not a number if the ground is too far down. Any speed will do then. A little more, or it would stop just
            // above the ground and land a tick late.
            fallSpeed = drop > 0 ? (drop + 0.1) / FALLS_FOR : 1;
        }
        Vec3 way = target == null || flown >= FOLLOWS_FOR ? Vec3.ZERO : wayAbove(target);
        double up = flown < RISES_FOR ? riseSpeed : flown < HIGH_HOP.active() - FALLS_FOR ? 0 : -fallSpeed;
        setDeltaMovement(way.x, up, way.z);
    }

    /**
     * One tick's way to the place where the target will be when it lands, if the target just runs on. So the shadow waits in
     * front of whoever runs, unless it would drop into lava or the void there. Over these it follows nobody.
     */
    private Vec3 wayAbove(LivingEntity target) {
        Vec3 place = ahead(target, HIGH_HOP.active() - FOLLOWS_FOR);
        if (Abyss.isBelow(level(), place)) {
            place = target.position();
        }
        Vec3 way = place.subtract(position()).multiply(1, 0, 1);
        double distance = way.length();
        if (distance > FOLLOW_SPEED) {
            way = way.scale(FOLLOW_SPEED / distance);
        }
        return Abyss.isBelow(level(), place) ? Vec3.ZERO : way;
    }

    private void takeOff() {
        landed = false;
        playSound(LeadtoadModule.LEAP);
    }

    private boolean isDown() {
        return onGround() || isInLiquid();
    }

    /** Comes down like a dropped anvil. */
    private void land(ServerLevel level, Attack attack, double radius, int tick) {
        landed = true;
        setDeltaMovement(Vec3.ZERO);
        stamp(level, attack, radius);
        if (attack.isActive(tick)) {
            endEarly();
        }
    }

    /** Hits everyone around it and throws up the ground. */
    private void stamp(ServerLevel level, Attack attack, double radius) {
        playSound(LeadtoadModule.LAND);
        BlockState ground = getBlockStateOn();
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(),
                    40, radius / 2, 0.05, radius / 2, 0.15);
        }
        if (isRare()) {
            level.sendParticles(ParticleTypes.LAVA, getX(), getY() + 0.2, getZ(), 14, radius / 3, 0.1, radius / 3, 0);
        }
        strikeAround(position(), radius, attack);
    }

    private void tickTongue(ServerLevel level, int tick) {
        int out = tick - TONGUE.windUp();
        if (tick == 0) {
            playSound(LeadtoadModule.SWELL);
            tongueStuck = false;
            hasCaught = false;
        } else if (out == 0) {
            playSound(LeadtoadModule.TONGUE);
        }
        if (out >= 0 && out < TONGUE_GROWS && !tongueStuck) {
            double reach = TONGUE.reach() * (out + 1) / TONGUE_GROWS;
            level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, 1.5, reach),
                            victim -> victim != this && canStrike(victim) && isInLine(victim, reach) && hasLineOfSight(victim)).stream()
                    .min(Comparator.comparingDouble(this::distanceToSqr))
                    .ifPresent(victim -> {
                        // It sticks to the first one it touches, even to a shield.
                        tongueStuck = true;
                        hasCaught = strike(victim, TONGUE);
                    });
        }
    }

    /** Whether the tongue touches this creature when it is this long. */
    private boolean isInLine(LivingEntity victim, double reach) {
        Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
        double ahead = to.dot(aim());
        double aside = to.subtract(aim().scale(ahead)).length();
        return ahead > 0 && ahead <= reach + victim.getBbWidth() / 2 && aside <= TONGUE_WIDTH + victim.getBbWidth() / 2
                && isLevelWith(victim);
    }

    private void tickQuake(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(LeadtoadModule.SQUAT, 1, 0.6F);
        } else if (tick == QUAKE_JUMPS) {
            takeOff();
            setDeltaMovement(0, QUAKE_RISE, 0);
        } else if (tick == QUAKE.windUp()) {
            playSound(LeadtoadModule.LAND, 1.5F, 0.8F);
        }
        ring.tick(level, tick);
    }

    /** The tongue goes round to the right, beginning where it aims. */
    private void tickLash(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(LeadtoadModule.SWELL, 1, 0.8F);
        } else if (tick == LASH.windUp()) {
            playSound(LeadtoadModule.TONGUE, 1.5F, 0.8F);
        }
        if (!LASH.isActive(tick)) {
            return;
        }
        float turned = (tick - LASH.windUp()) * LASH_TURN;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(LASH.reach(), 1, LASH.reach()))) {
            Vec3 to = victim.position().subtract(position());
            if (to.horizontalDistance() > LASH.reach() + victim.getBbWidth() / 2 || to.y > LASH_HEIGHT || !hasLineOfSight(victim)) {
                continue;
            }
            // How far to the right of its aim the victim is, 0 to 360.
            double right = Math.toDegrees(Mth.atan2(aim().x * to.z - aim().z * to.x, aim().dot(to.multiply(1, 0, 1))));
            double passed = Mth.positiveModulo(right - turned, 360);
            if (passed < LASH_TURN) {
                strike(victim, LASH);
            }
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (isRare() && (attack == HOP || attack == HIGH_HOP || attack == HEAVY)) {
            victim.igniteForSeconds(BURNS);
        }
        if (attack == LASH) {
            // Along with the ball.
            Vec3 out = victim.position().subtract(position());
            toss(victim, new Vec3(-out.z, 0, out.x), LASH_THROW / Targets.THROW_LENGTH);
        }
        if (attack == TONGUE) {
            Vec3 back = position().subtract(victim.position());
            // Up to its mouth and no further.
            double way = Math.min(TONGUE_PULL, back.horizontalDistance() - 1);
            if (way > 0) {
                toss(victim, back, way / Targets.THROW_LENGTH);
            }
        }
    }

    private void tickHeavy(ServerLevel level, int tick) {
        if (tick == 0 || tick == HEAVY.windUp()) {
            playSound(LeadtoadModule.HEAVY, 1, tick == 0 ? 0.8F : 1);
        }
        if (HEAVY.isActive(tick)) {
            // Each client drags its own player, see aiStep.
            level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(HEAVY.reach()),
                    victim -> !(victim instanceof Player) && victim != this && canStrike(victim)).forEach(this::drag);
        } else if (tick == HEAVY.windUp() + HEAVY.active()) {
            stamp(level, HEAVY, STAMP_RADIUS);
        }
    }

    /**
     * Drags this creature a little closer, if it is within reach, also in height, and no wall is in between. Called every
     * tick, it settles at {@link #DRAG} on any ground and in the air.
     */
    void drag(LivingEntity victim) {
        Vec3 way = position().subtract(victim.position());
        double distance = way.horizontalDistance();
        if (distance < 1 || distance > HEAVY.reach() || Math.abs(way.y) > HEAVY.reach() || victim.isPassenger()
                || !hasLineOfSight(victim)) {
            return;
        }
        Vec3 step = way.multiply(1, 0, 1).scale(1 / distance);
        if (!Abyss.isBelow(level(), victim.position().add(step))) {
            // What the game leaves of its speed in each tick.
            double kept = 0.91 * (victim.onGround() ? victim.getBlockStateOn().getBlock().getFriction() : 1);
            victim.addDeltaMovement(step.scale(DRAG * (1 - kept)));
        }
    }

    // The trick

    /** Whether it is hopping right now, so that a hit bats it away. Works on both sides. */
    private boolean isWeightless() {
        Attack shown = shownAttack();
        int flies = shown == QUAKE ? QUAKE_JUMPS : shown == HOP || shown == HIGH_HOP ? shown.windUp() : Integer.MAX_VALUE;
        return attackTicks() >= flies && !isDown();
    }

    /** Whether it lies on its back after the quake. Works on both sides. */
    private boolean isBellyUp() {
        return shownAttack() == QUAKE && attackTicks() >= QUAKE.windUp() && attackTicks() < QUAKE_ON_ITS_FEET;
    }

    /** Whether the metal in the cracks of a rare one blazes up, because it strains or has just come down. Works on both sides. */
    public boolean blazes() {
        Attack shown = shownAttack();
        return shown != null && attackTicks() >= BLAZES && attackTicks() < shown.windUp() + shown.active() + BLAZES;
    }

    /** Whether this damage meets solid lead. Works on both sides. */
    private boolean isTooHeavyFor(DamageSource source) {
        return !isOpen() && !isWeightless() && !isBellyUp() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    protected float damageTaken(DamageSource source, float amount) {
        // A helper is no wall to hide behind: that is what the Anvilback is for.
        return super.damageTaken(source, amount) * (!isHelper() && isTooHeavyFor(source) ? ON_THE_GROUND : 1);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        // Poison and the like don't push anyone.
        boolean isHitInTheAir = isWeightless() && !isHelper() && source.getSourcePosition() != null;
        if (isHitInTheAir) {
            // Somebody else's pointless hit just before the hop mustn't protect it now.
            damageCooldownTime = 0;
        }
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && isHitInTheAir && isAlive()) {
            batAway(source);
        }
        return hurt;
    }

    private void batAway(DamageSource source) {
        // Here and not only in open, which refuses when it was open just before.
        stopAttack();
        nextHopAt = level().getGameTime() + BAT_FLIGHT + OPEN + NO_HOP_AFTER_OPEN;
        open(BAT_FLIGHT + OPEN);
        Vec3 way = directionOf(source).multiply(1, 0, 1).normalize().scale(BAT_SPEED);
        if (Abyss.isOnTheWay(level(), position(), way, BAT_LENGTH)) {
            // Nobody could reach it in a sea of lava, and the good hit would be for nothing.
            way = Vec3.ZERO;
        }
        setDeltaMovement(way.x, BAT_RISE, way.z);
        playSound(LeadtoadModule.BATTED);
    }

    /** Where a hit drives it: where the arrow flew or the attacker looks, so that a player can aim it at others. */
    private Vec3 directionOf(DamageSource source) {
        if (source.getDirectEntity() instanceof Projectile projectile) {
            return projectile.getDeltaMovement();
        }
        return source.getDirectEntity() instanceof LivingEntity attacker ? Vec3.directionFromRotation(0, attacker.getYRot())
                : position().subtract(source.getSourcePosition());
    }

    /** Batted away, it is a danger to every enemy of the player's on its way. */
    private void hitOnTheWay(ServerLevel level) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.3),
                victim -> victim != this && Targets.isHostile(victim))) {
            victim.hurtServer(level, damageSources().mobAttack(this), BALL_DAMAGE);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel level) {
            if (isAlive() && isOpen() && !isDown()) {
                hitOnTheWay(level);
            }
            return;
        }
        ring.show();
        shadowHeight = shownAttack() == HIGH_HOP && isWeightless()
                ? groundHeight(level(), getX(), getY(), getZ(), 2 * HIGHEST) : Double.NaN;
        if (!Double.isNaN(shadowHeight) && attackTicks() >= HIGH_HOP.windUp() + FOLLOWS_FOR) {
            showLandingPlace();
        }
        int heavyFor = shownAttack() == HEAVY ? attackTicks() : -1;
        if (heavyFor >= 0 && heavyFor < HEAVY.windUp() + HEAVY.active()) {
            rollStones();
            if (HEAVY.isActive(heavyFor)) {
                // Only a client can move its own player without jerks.
                level().players().stream().filter(player -> player.isLocalPlayer() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(player))
                        .forEach(this::drag);
            }
        }
    }

    // What the client shows

    /** Where its shadow lies during a high hop, or not a number. The vanilla shadow only shows just above the ground. */
    public double shadowHeight() {
        return shadowHeight;
    }

    /** The top of the first solid block below this point, at most so many blocks down, or not a number. */
    public static double groundHeight(Level level, double x, double y, double z, int down) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(x, y, z).mutable();
        for (int i = 0; i <= down; i++) {
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (!shape.isEmpty()) {
                return pos.getY() + shape.max(Direction.Axis.Y);
            }
            pos.move(Direction.DOWN);
        }
        return Double.NaN;
    }

    /** A ring of light around the shadow, once that stands still. Shader packs often leave out the vanilla shadows. */
    private void showLandingPlace() {
        for (int i = 0; i < 10; i++) {
            float angle = random.nextFloat() * Mth.TWO_PI;
            double x = getX() + Mth.cos(angle) * HIGH_HOP_RADIUS;
            double z = getZ() + Mth.sin(angle) * HIGH_HOP_RADIUS;
            WarningParticles.add(level(), GLOW, x, groundHeight(level(), x, shadowHeight + 2, z, 4) + 0.15, z, 0, 0, 0);
        }
    }

    /** Small stones from the ground roll towards it. */
    private void rollStones() {
        for (int i = 0; i < 6; i++) {
            float angle = random.nextFloat() * Mth.TWO_PI;
            double distance = 1.5 + random.nextDouble() * (HEAVY.reach() - 1.5);
            Vec3 out = new Vec3(Mth.cos(angle), 0, Mth.sin(angle));
            Vec3 at = position().add(out.scale(distance));
            double ground = groundHeight(level(), at.x, getY() + 1.5, at.z, 3);
            if (!Double.isNaN(ground)) {
                BlockState stone = level().getBlockState(BlockPos.containing(at.x, ground - 0.01, at.z));
                // The game adds some chance to the direction. This is so much that hardly any of it shows.
                WarningParticles.add(level(), new BlockParticleOption(ParticleTypes.BLOCK, stone),
                        at.x, ground + 0.1, at.z, -4 * out.x, 0, -4 * out.z);
            }
        }
    }

    // Body

    @Override
    public boolean isPushable() {
        return false;
    }

    /** Falling is what it does best. */
    @Override
    public boolean causeFallDamage(double distance, float factor, DamageSource source) {
        return false;
    }

    /** It is low, and only in the air for a moment, so a blow a little beside its body counts too. */
    @Override
    public float getPickRadius() {
        return 0.1F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return LeadtoadModule.AMBIENT;
    }

    /**
     * Whether it should be heard from afar. It is low, and the Nether keeps no tracks, so until a fight begins its voice is
     * what gives it away.
     */
    private boolean isCalling() {
        return !isHelper() && !isNoAi() && getTarget() == null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return isCalling() ? CALL_PAUSE : super.getAmbientSoundInterval();
    }

    @Override
    public void playAmbientSound() {
        playSound(LeadtoadModule.AMBIENT, isCalling() ? CALL_VOLUME : 1, getVoicePitch());
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return isTooHeavyFor(source) ? LeadtoadModule.CLANG : LeadtoadModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return LeadtoadModule.DEATH;
    }
}

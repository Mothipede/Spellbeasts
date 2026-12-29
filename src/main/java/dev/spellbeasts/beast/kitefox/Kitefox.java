package dev.spellbeasts.beast.kitefox;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A fox with the skins of a flying squirrel. It glides round its target, fills its skins with wind and throws that, and comes down
 * on people with both forepaws, as foxes do on a mouse under the snow. Whoever jumps into its gust is carried up and over it, and a
 * blow from above knocks it out of the air. On the ground it is an ordinary fox: only a fight makes it fly.
 * A rare one has three sails on its back. Each throws a blade of wind, and when it falls out of the sky with all of them they send the
 * wind outwards along the ground.
 */
public final class Kitefox extends BeastEntity {
    static final Attack GUST = new Attack("gust", 16, 24, 12, 14, 7);
    static final Attack DIVE = new Attack("dive", 20, 14, 26, 2, 15);
    static final Attack WHIRL = new Attack("whirl", 24, 30, 16, 1.9F, 11);
    // Only a rare one has these.
    static final Attack RAZOR = new Attack("razor", 22, 12, 14, 14, 11);
    static final Attack DOWNBURST = new Attack("downburst", 34, 26, 24, 7, 15);

    // Gliding. Speeds are blocks a tick.

    /** The air slows it a little in every tick, so in truth it does 0.33: a bit more than a sprinting player. */
    private static final double GLIDE_SPEED = 0.4;
    /** How much of its motion it can change in a tick. It has no wings to beat, so it takes its turns wide. */
    private static final double STEERING = 0.3;
    /** How fast it rises when something is in its way. */
    private static final double CLIMB = 0.1;
    private static final double CIRCLE = 6.5;
    /** The place it glides to lies this far ahead on the circle, in radians. */
    private static final float ROUND = 0.6F;
    // How high it is over the ground of its target.
    private static final double CIRCLE_HEIGHT = 3;
    static final double GUST_HEIGHT = 1.5;
    private static final double DIVE_HEIGHT = 4;
    private static final double WHIRL_HEIGHT = 0.4;

    /** From farther away it comes closer first. */
    private static final double RANGE = 10;

    // The gust

    private static final double GUST_SPEED = (double) GUST.reach() / GUST.active();
    /** The whole angle of the fan in which it blows, in degrees. */
    private static final float FAN = 50;
    private static final double FAN_COS = Math.cos(Math.toRadians(FAN / 2));
    /**
     * The gust takes those on the ground this many ticks after it has reached them, so that a jump which looked right to the
     * player still counts when it reaches the server late.
     */
    private static final int GRACE = 3;
    /** How high it throws those who didn't jump. The fall back is too short to hurt. */
    private static final double BLOWN_UP = 2.5;
    /** How high it carries those who did: above the fox, but no farther from it than a sword reaches. */
    private static final double RIDE_HEIGHT = 3.5;
    /** The part of the way to the fox that a rider flies in the first tick. The air takes off a little in each one after it. */
    private static final double RIDE_OVER = 0.12;
    /** A rider is only carried forward if there is ground under the fox, at most this far down. */
    private static final double DEEPEST = 6;
    private static final int REST_AFTER_HIT = 8;

    // The other attacks

    private static final int DIVE_TICKS = 11;
    private static final double FASTEST_DIVE = 1.1;
    private static final int WHIRL_LEVEL = 3;
    private static final int WHIRL_INTERVAL = 200;
    private static final double WHIRL_SPEED = 0.45;
    /** Degrees a tick. Too little to follow someone who runs round it close by. */
    private static final float WHIRL_TURN = 4;

    private static final int KNOCKED_DOWN = 70;
    private static final int REST = 28;

    // The attacks of a rare one

    private static final double RAZOR_HEIGHT = 1.2;
    private static final double RAZOR_SPEED = (double) RAZOR.reach() / RAZOR.active();
    /** Between two of the three blades, in degrees. */
    static final int RAZOR_ANGLE = 24;
    /** To each side of the way of a blade. */
    private static final double RAZOR_WIDTH = 0.6;
    private static final double DOWNBURST_HEIGHT = 7;
    /** How many ticks it falls. */
    static final int FALL_TICKS = 8;
    /** Whoever is this near to the place gets it on the head. Jumping doesn't help them. */
    private static final double DOWNBURST_CORE = 2;
    /** The ring that runs out from there: how far in a tick, and how wide it is. */
    private static final double FASTEST_FALL = 1.6;
    private static final double RING_SPEED = 0.35;
    private static final double RING_WIDTH = 0.6;

    // The light in its skins, in ticks: how long they take to fill, and how long the flash lasts when they empty.

    private static final int FILLED = 7;
    private static final int EMPTIES = 3;

    /** Whether the wind carries it in this tick. Whatever makes it fly has to say so every tick, or it comes down. */
    private boolean isCarried;
    /** Which way round it circles: 1 or -1. Changes with every attack. */
    private int side = 1;
    /** How high the ground is where its target last stood. The target itself may be up in the air. */
    private double ground;
    /** Every second attack is a gust, so whoever waits for one never waits long. */
    private boolean isGustNext = true;
    /** Everyone whom the current gust has reached. */
    private final Set<Entity> reached = new HashSet<>();
    /** Whether the last gust hurt somebody. Then it dives after them at once. */
    private boolean hasBlownAway;
    /** Where the dive ends, and the way there in a tick. */
    private Vec3 divesTo = Vec3.ZERO;
    private Vec3 dive = Vec3.ZERO;
    private boolean isSecondDive;
    private long whirlAgainAt;
    /** Whether the next attack that is no gust is one of the rare ones, and which. */
    private boolean isRareNext = true;
    private boolean isDownburstNext;
    /** Where the wind blades started. */
    private Vec3 razorFrom = Vec3.ZERO;

    /** Client: how much it is gliding, 0 to 1, now and a tick ago, so that it spreads its skins smoothly. */
    private float flight;
    private float flightBefore;

    public Kitefox(EntityType<? extends Kitefox> type, Level level) {
        super(type, level);
    }

    /** Whether the wind carries it. Works on both sides. */
    public boolean isGliding() {
        return isNoGravity();
    }

    // Gliding

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        setNoGravity(isCarried);
        isCarried = false;
    }

    private void ride(Vec3 motion) {
        isCarried = true;
        // Up and over whatever is in the way.
        setDeltaMovement(horizontalCollision ? motion.add(0, CLIMB, 0) : motion);
    }

    private void glideTo(Vec3 place) {
        Vec3 way = place.subtract(position());
        Vec3 wish = way.length() > GLIDE_SPEED ? way.normalize().scale(GLIDE_SPEED) : way;
        ride(getDeltaMovement().lerp(wish, STEERING));
    }

    /** Stays where it is, at this height over the ground. */
    private void hover(double height) {
        glideTo(new Vec3(getX(), ground + height, getZ()));
    }

    /** The same while it winds up, but it goes after a target that runs away. */
    private void keepUp(double height) {
        LivingEntity target = getTarget();
        Vec3 out = target == null ? Vec3.ZERO : position().subtract(target.position()).multiply(1, 0, 1);
        if (out.length() <= CIRCLE) {
            hover(height);
        } else {
            Vec3 near = target.position().add(out.normalize().scale(CIRCLE));
            glideTo(new Vec3(near.x, ground + height, near.z));
        }
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        getNavigation().stop();
        Vec3 out = position().subtract(target.position()).multiply(1, 0, 1).normalize();
        glideTo(target.position().add(out.yRot(side * ROUND).scale(CIRCLE)).add(0, CIRCLE_HEIGHT, 0));
        Vec3 way = getDeltaMovement();
        if (way.horizontalDistance() > 0.05) {
            float yaw = (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
            setYRot(yaw);
            yBodyRot = yaw;
        }
    }

    @Override
    protected boolean canReach(LivingEntity target) {
        return hasLineOfSight(target) || super.canReach(target);
    }

    /** The air is its home, so no fall hurts it. */
    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {
    }

    // Attacks

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (distance > RANGE || !getSensing().hasLineOfSight(target)) {
            return null;
        }
        if (isHelper()) {
            return DIVE;
        }
        if (isGustNext) {
            return GUST;
        }
        if (isRare() && !hasBlownAway) {
            isRareNext = !isRareNext;
            if (!isRareNext) {
                isDownburstNext = !isDownburstNext;
                return isDownburstNext ? RAZOR : DOWNBURST;
            }
        }
        boolean canWhirl = beastLevel() >= WHIRL_LEVEL && level().getGameTime() >= whirlAgainAt;
        return canWhirl && !hasBlownAway ? WHIRL : DIVE;
    }

    @Override
    protected int restAfter(Attack attack) {
        return attack == GUST && hasBlownAway ? REST_AFTER_HIT : REST;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        if (attack == GUST) {
            return AIM_LOCK + distance / GUST_SPEED;
        }
        if (attack == RAZOR) {
            return AIM_LOCK + distance / RAZOR_SPEED;
        }
        return attack == DIVE ? AIM_LOCK + DIVE_TICKS : attack == DOWNBURST ? AIM_LOCK + FALL_TICKS : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        LivingEntity target = getTarget();
        if (target != null && (tick == 0 || target.onGround())) {
            ground = target.getY();
        }
        if (tick == 0) {
            side = -side;
            isGustNext = attack != GUST;
        }
        if (attack == GUST) {
            tickGust(level, tick);
        } else if (attack == DIVE) {
            tickDive(level, tick);
        } else if (attack == RAZOR) {
            tickRazor(level, tick);
        } else if (attack == DOWNBURST) {
            tickDownburst(level, tick);
        } else {
            tickWhirl(level, tick);
        }
    }

    /** Only the wind throws, straight up: on a mountain, a push to the side could kill. */
    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack != DIVE && attack != RAZOR || isHelper()) {
            // Forgets the push that the game gives with every blow.
            victim.setDeltaMovement(victim.getKnownMovement());
            Targets.lift(victim, BLOWN_UP);
        }
    }

    // The gust

    private void tickGust(ServerLevel level, int tick) {
        if (tick == 0) {
            hasBlownAway = false;
            reached.clear();
            playSound(KitefoxModule.INHALE, 1.5F, 1);
        }
        if (tick < GUST.windUp()) {
            keepUp(GUST_HEIGHT);
            return;
        }
        // It hangs still from here on, or nobody could get above it.
        hover(GUST_HEIGHT);
        int ticks = tick - GUST.windUp();
        if (ticks == 0) {
            playSound(KitefoxModule.GUST, 1.5F, 1);
        }
        if (ticks < GUST.active() + GRACE) {
            blow(level, ticks);
        }
    }

    /** How far the gust has come this many ticks after it began, in blocks. */
    private static double front(int ticks) {
        return Math.min(GUST_SPEED * (ticks + 1), GUST.reach());
    }

    /** Carries everyone who is in the air when the front reaches them, and throws those who stay on the ground. */
    private void blow(ServerLevel level, int ticks) {
        double due = front(ticks - GRACE);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(GUST.reach(), 4, GUST.reach()), this::mayStrike)) {
            Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
            double distance = to.length();
            if (distance > front(ticks) || distance > 1 && to.normalize().dot(aim()) < FAN_COS || reached.contains(victim)) {
                continue;
            }
            // A rider jumps on the feet of the horse. Boats and minecarts can't jump, whatever they say about the ground.
            Entity feet = victim.getRootVehicle();
            if (!feet.onGround() && !(feet instanceof VehicleEntity)) {
                reached.add(victim);
                if (victim instanceof Player player) {
                    carry(level, player);
                }
            } else if (distance <= due) {
                reached.add(victim);
                hasBlownAway |= strike(victim, GUST);
            }
        }
    }

    /** Takes a player along, up and over the fox. This is the way to solve its trick. */
    private void carry(ServerLevel level, Player player) {
        if (player.isPassenger() || player.isSpectator() || player.getAbilities().flying || !hasLineOfSight(player)) {
            return;
        }
        Vec3 over = hasGroundBelow(level) ? position().subtract(player.position()).scale(RIDE_OVER) : Vec3.ZERO;
        player.setDeltaMovement(over.x, Targets.speedUp(player, RIDE_HEIGHT), over.z);
        player.syncVelocity = true;
        // As after a wind charge, only a fall to below this point hurts.
        player.setIgnoreFallDamageFromCurrentImpulse(true, player.position());
        level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, player.getX(), player.getY(), player.getZ(), 1, 0, 0, 0, 0);
        playSound(KitefoxModule.POWER, 1, 1.2F);
    }

    /** Whether someone who misses it would land on something. It likes to hang over a drop. */
    private boolean hasGroundBelow(ServerLevel level) {
        Vec3 from = position();
        return !Abyss.isBelow(level, from) && level.clip(new ClipContext(from, from.subtract(0, DEEPEST, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
    }

    // The dive

    private void tickDive(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(KitefoxModule.FOLD, 1.5F, 1);
        }
        if (tick == DIVE.windUp() - AIM_LOCK) {
            LivingEntity target = getTarget();
            Vec3 place = target == null ? position().add(aim().scale(CIRCLE)) : aimedPlace(DIVE, target);
            divesTo = new Vec3(place.x, ground, place.z);
        }
        if (tick >= DIVE.windUp() - AIM_LOCK && tick % 2 == 0 && tick <= DIVE.windUp() + DIVE_TICKS) {
            showLanding(level, DIVE.reach());
        }
        if (tick < DIVE.windUp()) {
            keepUp(DIVE_HEIGHT);
        } else if (DIVE.isActive(tick)) {
            if (tick == DIVE.windUp()) {
                Vec3 way = divesTo.subtract(position());
                dive = way.scale(Math.min(1.0 / DIVE_TICKS, FASTEST_DIVE / way.length()));
            } else if (tick == DIVE.windUp() + DIVE_TICKS || onGround() || horizontalCollision) {
                land(level);
                return;
            }
            isCarried = true;
            setDeltaMovement(dive);
        }
    }

    /** A ring of small whirls round the place where it will come down. */
    private void showLanding(ServerLevel level, double radius) {
        for (int i = 0; i < 8; i++) {
            Vec3 at = divesTo.add(Vec3.directionFromRotation(0, i * 45).scale(radius));
            level.sendParticles(ParticleTypes.SMALL_GUST, at.x, at.y + 0.2, at.z, 1, 0, 0, 0, 0);
        }
    }

    /** At low health it is up again at once and dives a second time. Otherwise it has to sort out its legs. */
    private void land(ServerLevel level) {
        setDeltaMovement(Vec3.ZERO);
        strikeAround(position(), DIVE.reach(), DIVE);
        playSound(KitefoxModule.LAND, 1, 1);
        level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
        isSecondDive = isWeak() && !isSecondDive;
        if (isSecondDive) {
            startAttack(DIVE);
        } else {
            endEarly();
        }
    }

    // The whirl

    private void tickWhirl(ServerLevel level, int tick) {
        if (tick == 0) {
            whirlAgainAt = level.getGameTime() + WHIRL_INTERVAL;
            playSound(KitefoxModule.WHIRL, 1.5F, 1);
        }
        if (tick < WHIRL.windUp()) {
            keepUp(WHIRL_HEIGHT);
        } else if (WHIRL.isActive(tick)) {
            if (getTarget() != null) {
                turnAim(getTarget().position(), WHIRL_TURN);
            }
            ride(aim().scale(WHIRL_SPEED).add(0, Math.clamp(ground + WHIRL_HEIGHT - getY(), -0.2, 0.2), 0));
            strikeAround(position(), WHIRL.reach(), WHIRL);
            if (tick % 3 == 0) {
                level.sendParticles(ParticleTypes.SMALL_GUST, getX(), getY(0.5), getZ(), 4, 0.8, 0.2, 0.8, 0);
            }
        } else {
            hover(WHIRL_HEIGHT);
        }
    }

    // What only a rare one does

    /** Three blades of wind, one at where its target runs to and one to each side. There is room between them. */
    private void tickRazor(ServerLevel level, int tick) {
        if (tick < RAZOR.windUp()) {
            if (tick == 0) {
                playSound(KitefoxModule.RAZOR, 1.5F, 1);
            }
            keepUp(RAZOR_HEIGHT);
            if (tick >= RAZOR.windUp() - AIM_LOCK && tick % 2 == 0) {
                // The aim is fixed now, so this shows where they will go.
                for (double far = 2; far < RAZOR.reach(); far += 1.5) {
                    showBlades(level, position(), far, ParticleTypes.CLOUD);
                }
            }
            return;
        }
        hover(RAZOR_HEIGHT);
        if (!RAZOR.isActive(tick)) {
            return;
        }
        if (tick == RAZOR.windUp()) {
            razorFrom = position();
            playSound(KitefoxModule.GUST, 1.5F, 1.5F);
        }
        double far = (tick - RAZOR.windUp() + 1) * RAZOR_SPEED;
        showBlades(level, razorFrom, far, ParticleTypes.SWEEP_ATTACK);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
                AABB.ofSize(razorFrom, 2 * RAZOR.reach(), 6, 2 * RAZOR.reach()), this::mayStrike)) {
            Vec3 to = victim.position().subtract(razorFrom).multiply(1, 0, 1);
            double half = victim.getBbWidth() / 2;
            for (int blade = -1; blade <= 1; blade++) {
                Vec3 way = blade(blade);
                double along = to.dot(way);
                if (along > far - RAZOR_SPEED - half && along < far + half && to.distanceTo(way.scale(along)) < RAZOR_WIDTH + half) {
                    strike(victim, RAZOR);
                }
            }
        }
    }

    /** The way of a blade: -1, 0 or 1. */
    private Vec3 blade(int number) {
        return aim().yRot((float) Math.toRadians(number * RAZOR_ANGLE));
    }

    private void showBlades(ServerLevel level, Vec3 from, double far, ParticleOptions particle) {
        for (int blade = -1; blade <= 1; blade++) {
            Vec3 at = from.add(blade(blade).scale(far));
            WarningParticles.send(level, particle, at.x, ground + 0.7, at.z, 1, 0, 0, 0, 0);
        }
    }

    /** Climbs high, comes down like a stone, and the wind runs out from there in a ring. Whoever is off the ground lets it pass. */
    private void tickDownburst(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(KitefoxModule.INHALE, 1.5F, 0.7F);
        }
        if (tick == DOWNBURST.windUp() - AIM_LOCK) {
            playSound(KitefoxModule.FOLD, 1.5F, 0.8F);
            LivingEntity target = getTarget();
            Vec3 place = target == null ? position() : aimedPlace(DOWNBURST, target);
            divesTo = new Vec3(place.x, ground, place.z);
        }
        int fallen = tick - DOWNBURST.windUp();
        if (fallen >= -AIM_LOCK && fallen <= FALL_TICKS && tick % 2 == 0) {
            showLanding(level, DOWNBURST_CORE);
        }
        if (fallen < 0) {
            keepUp(DOWNBURST_HEIGHT);
        } else if (fallen < FALL_TICKS) {
            isCarried = true;
            // What is left of the way, in what is left of the time. It ends just above the ground.
            Vec3 way = divesTo.add(0, 0.1, 0).subtract(position()).scale(1.0 / (FALL_TICKS - fallen));
            setDeltaMovement(way.length() > FASTEST_FALL ? way.normalize().scale(FASTEST_FALL) : way);
        } else if (DOWNBURST.isActive(tick)) {
            setDeltaMovement(Vec3.ZERO);
            isCarried = false;
            spreadRing(level, fallen - FALL_TICKS);
        }
    }

    private void spreadRing(ServerLevel level, int ticks) {
        if (ticks == 0) {
            divesTo = position();
            playSound(KitefoxModule.LAND, 2, 0.6F);
            level.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
            strikeAround(divesTo, DOWNBURST_CORE, DOWNBURST);
            return;
        }
        double radius = Math.min(DOWNBURST_CORE + ticks * RING_SPEED, DOWNBURST.reach());
        if (ticks % 2 == 0) {
            int points = (int) (radius * 5);
            for (int i = 0; i < points; i++) {
                Vec3 at = divesTo.add(Vec3.directionFromRotation(0, i * 360F / points).scale(radius));
                WarningParticles.send(level, ParticleTypes.SMALL_GUST, at.x, at.y + 0.2, at.z, 1, 0, 0, 0, 0);
            }
        }
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
                AABB.ofSize(divesTo, 2 * radius + 2, 3, 2 * radius + 2), this::mayStrike)) {
            double distance = victim.position().subtract(divesTo).horizontalDistance();
            if (victim.onGround() && Math.abs(distance - radius) < RING_WIDTH) {
                strike(victim, DOWNBURST);
            }
        }
    }

    // Its trick

    /** A blow by someone whose feet are higher than its middle knocks it out of the air, however they got up there. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean isFromAbove = isGliding() && !isHelper() && source.isDirect() && source.getEntity() instanceof Player player
                && player.getY() > getY(0.5);
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && isFromAbove) {
            open(KNOCKED_DOWN);
        }
        return hurt;
    }

    @Override
    public boolean open(int ticks) {
        boolean opened = super.open(ticks);
        if (opened) {
            isSecondDive = false;
            drop();
        }
        return opened;
    }

    @Override
    public void die(DamageSource source) {
        drop();
        super.die(source);
    }

    /** Lets it fall. It has no will of its own now that would notice that the wind is gone. */
    private void drop() {
        setNoGravity(false);
        setDeltaMovement(Vec3.ZERO);
    }

    // What clients see

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            flightBefore = flight;
            flight = Math.clamp(flight + (isGliding() ? 0.2F : -0.2F), 0, 1);
            if (shownAttack() == GUST) {
                showGust(attackTicks() - GUST.windUp());
            }
        }
    }

    /** How much it is gliding in this frame, 0 to 1. Client only. */
    public float flight(float partialTicks) {
        return Mth.lerp(partialTicks, flightBefore, flight);
    }

    /**
     * How much wind is in its skins: 0 for none, 1 while it only glides, and 2 from when it has drawn it in until it lets go. Client only.
     */
    public int wind() {
        Attack attack = shownAttack();
        if (attack != null && attack != DIVE && attackTicks() >= FILLED && attackTicks() <= letsGo(attack)) {
            return 2;
        }
        return flight > 0.5F ? 1 : 0;
    }

    /** The tick of an attack at which the wind is out of its skins. */
    private static int letsGo(Attack attack) {
        return attack.windUp() + (attack == WHIRL ? WHIRL.active() : attack == DOWNBURST ? FALL_TICKS + EMPTIES : EMPTIES);
    }

    /**
     * First the air that it draws in from where it will blow, and then the front of the gust. Done by each client, so it
     * moves smoothly and costs no network traffic.
     */
    private void showGust(int ticks) {
        if (ticks >= GUST.active()) {
            return;
        }
        double floor = getY() - GUST_HEIGHT + 0.4;
        int points = ticks < 0 ? 3 : 3 + (int) front(ticks);
        for (int i = 0; i < points; i++) {
            float turn = ((i + getRandom().nextFloat()) / points - 0.5F) * FAN;
            Vec3 out = Vec3.directionFromRotation(0, getYRot() + turn);
            if (ticks < 0) {
                Vec3 at = position().add(out.scale(2 + getRandom().nextDouble() * (GUST.reach() - 2)));
                level().addParticle(ParticleTypes.CLOUD, at.x, floor, at.z, -out.x * 0.3, 0.02, -out.z * 0.3);
            } else {
                Vec3 at = position().add(out.scale(front(ticks)));
                level().addParticle(ParticleTypes.SMALL_GUST, at.x, floor, at.z, 0, 0, 0);
            }
        }
    }

    // Sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return KitefoxModule.AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return KitefoxModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return KitefoxModule.DEATH;
    }
}

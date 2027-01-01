package dev.spellbeasts.beast.kitefox;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.boss.Show;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A fox with the skins of a flying squirrel. It glides round its target, fills its skins with wind and throws that, and comes down
 * on people with both forepaws, as foxes do on a mouse under the snow. Whoever jumps into its gust is carried up and over it, and a
 * blow from above knocks it out of the air. On the ground it is an ordinary fox: only a fight makes it fly.
 * It also makes columns of wind rise out of the ground. Each throws whoever is in it, or steps into it later, so high up that the
 * fall hurts more than the wind. It is the other way to get above the fox, for those who pay for it.
 * A rare one has three sails on its back. Each throws a blade of wind that turns and comes back.
 */
public final class Kitefox extends BeastEntity {
    static final Attack GUST = new Attack("gust", 16, 24, 12, 14, 7);
    static final Attack DIVE = new Attack("dive", 20, 14, 26, 2, 15);
    static final Attack WHIRL = new Attack("whirl", 24, 30, 16, 1.9F, 11);
    /**
     * Its own. The reach is how far away its target may be, the damage is for whoever is in a column when it breaks out. The fall
     * does the rest.
     */
    static final Attack UPDRAFT = new Attack("updraft", 26, 8, 16, 14, 4);
    /** Only a rare one has this. */
    static final Attack RAZOR = new Attack("razor", 22, 34, 14, 14, 11);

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

    // The columns of wind

    private static final int UPDRAFT_INTERVAL = 260;
    /** From the moment their places are fixed until they break out. */
    static final int UPDRAFT_WARNS = 14;
    static final int UPDRAFT_STANDS = 90;
    private static final double UPDRAFT_WIDE = 1.2;
    /** How far the other two are from the one under its target. */
    private static final double UPDRAFT_APART = 4.5;
    /** The air slows such a fast throw, so that in truth it is about 10 blocks. That makes a fall of 7 damage. */
    private static final double UPDRAFT_LIFTS = 11.5;
    /** A column that has thrown somebody dies down in this time, which is less than they need to come down. */
    private static final int UPDRAFT_DIES = 20;

    private static final int KNOCKED_DOWN = 70;
    private static final int REST = 28;

    // The blades of a rare one

    private static final double RAZOR_HEIGHT = 1.2;
    /** Ticks for the way out, and those they stand still before they come back. */
    static final int RAZOR_OUT = 12;
    private static final int RAZOR_TURNS = 8;
    /** Between two of the three blades, in degrees. */
    static final int RAZOR_ANGLE = 24;
    /** To each side of the way of a blade. */
    private static final double RAZOR_WIDTH = 0.6;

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
    /** Where the columns of wind are or are about to be, and for how many ticks each still rises. */
    private final Map<Vec3, Integer> columns = new HashMap<>();
    /** Where the wind blades have turned. */
    private final List<Vec3> turned = new ArrayList<>();
    private Vec3 comesBackTo = Vec3.ZERO;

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
        columns.replaceAll((column, ticks) -> ticks == 0 ? 0 : rise(level, column, ticks) ? Math.min(ticks, UPDRAFT_DIES) : ticks - 1);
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
        // Along a wall its circle may never bring it in sight of someone in a corner.
        double circle = getSensing().hasLineOfSight(target) ? CIRCLE : 1;
        glideTo(target.position().add(out.yRot(side * ROUND).scale(circle)).add(0, CIRCLE_HEIGHT, 0));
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

    /**
     * Its gust begins every round, and it dives at whoever has been blown off their feet. At the others it whirls or dives, or lets
     * the wind rise under them. A rare one throws its blades, most of all at those who keep away.
     */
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
        boolean canWhirl = beastLevel() >= WHIRL_LEVEL && level().getGameTime() >= whirlAgainAt;
        return choose()
                .add(true, DIVE, 2)
                .add(canWhirl && !hasBlownAway, WHIRL, 4)
                .add(!hasBlownAway && hasRested(UPDRAFT, UPDRAFT_INTERVAL), UPDRAFT, 5)
                .add(isRare() && !hasBlownAway, RAZOR, isKeptAway() || distance > 8 ? 6 : 4)
                .pick();
    }

    @Override
    protected int restAfter(Attack attack) {
        return (attack == GUST || attack == UPDRAFT) && hasBlownAway ? REST_AFTER_HIT : REST;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        if (attack == GUST) {
            return AIM_LOCK + distance / GUST_SPEED;
        }
        if (attack == RAZOR) {
            return AIM_LOCK + distance * RAZOR_OUT / RAZOR.reach();
        }
        return attack == DIVE ? AIM_LOCK + DIVE_TICKS : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        LivingEntity target = getTarget();
        if (target != null && (tick == 0 || target.onGround())) {
            ground = target.getY();
        }
        if (tick == 0) {
            side = -side;
            // Whoever is thrown up by a column gets the dive, as after a gust.
            isGustNext = attack != GUST && attack != UPDRAFT;
        }
        if (attack == GUST) {
            tickGust(level, tick);
        } else if (attack == DIVE) {
            tickDive(level, tick);
        } else if (attack == RAZOR) {
            tickRazor(level, tick);
        } else if (attack == UPDRAFT) {
            tickUpdraft(level, tick);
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
            if (attack == UPDRAFT) {
                throwUp(victim);
            } else {
                Targets.lift(victim, BLOWN_UP);
            }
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
            showRing(level, divesTo, DIVE.reach());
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

    /** A ring of small whirls round the place where it will come down, or where the wind is about to rise. */
    private static void showRing(ServerLevel level, Vec3 middle, double radius) {
        for (int i = 0; i < 8; i++) {
            Vec3 at = middle.add(Vec3.directionFromRotation(0, i * 45).scale(radius));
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

    // The columns of wind

    /** One where its target will be, and one to each side. A ring of small whirls shows each of them first. */
    private void tickUpdraft(ServerLevel level, int tick) {
        keepUp(CIRCLE_HEIGHT);
        LivingEntity target = getTarget();
        int left = UPDRAFT.windUp() - tick;
        if (tick == 0) {
            hasBlownAway = false;
            columns.clear();
            playSound(KitefoxModule.INHALE, 1.5F, 0.7F);
        } else if (left == UPDRAFT_WARNS && target != null) {
            Vec3 middle = ahead(target, UPDRAFT_WARNS);
            Vec3 aside = aim().yRot(Mth.HALF_PI).scale(UPDRAFT_APART);
            for (int i = -1; i <= 1; i++) {
                Vec3 at = middle.add(aside.scale(i));
                columns.put(new Vec3(at.x, ground, at.z), 0);
            }
        } else if (left == 0) {
            playSound(KitefoxModule.GUST, 2, 0.7F);
            columns.replaceAll((column, ticks) -> {
                boolean hasThrown = strikeAround(column, UPDRAFT_WIDE, UPDRAFT);
                hasBlownAway |= hasThrown;
                return hasThrown ? UPDRAFT_DIES : UPDRAFT_STANDS;
            });
        }
        if (left > 0 && tick % 2 == 0) {
            for (Vec3 column : columns.keySet()) {
                showRing(level, column, UPDRAFT_WIDE);
            }
        }
    }

    /** One tick of a column. Whoever steps into it is thrown up as well, but only the fall hurts them. Returns whether somebody was. */
    private boolean rise(ServerLevel level, Vec3 column, int ticks) {
        // It winds upwards.
        for (int strand = 0; strand < 3; strand++) {
            Vec3 at = column.add(Vec3.directionFromRotation(0, ticks * 35F + strand * 120).scale(UPDRAFT_WIDE * 0.8));
            WarningParticles.send(level, ParticleTypes.CLOUD, at.x, at.y + 0.2, at.z, 0, 0, 1, 0, 0.35);
        }
        if (ticks % 10 == 0) {
            WarningParticles.send(level, ParticleTypes.SMALL_GUST, column.x, column.y + 1.5, column.z, 2, 0.4, 1, 0.4, 0);
        }
        boolean hasThrown = false;
        for (Player player : level.getEntitiesOfClass(Player.class, AABB.ofSize(column, 2 * UPDRAFT_WIDE, 2, 2 * UPDRAFT_WIDE))) {
            if (player.onGround() && !player.isPassenger() && !player.isSpectator() && !player.getAbilities().flying) {
                player.setDeltaMovement(player.getKnownMovement());
                throwUp(player);
                hasThrown = true;
            }
        }
        return hasThrown;
    }

    private static void throwUp(LivingEntity victim) {
        // A ride on its gust or a wind charge just before must not soften this fall.
        victim.resetCurrentImpulseContext();
        Targets.lift(victim, UPDRAFT_LIFTS);
    }

    // What only a rare one does

    /**
     * Three blades of wind, one at where its target runs to and one to each side. There is room between them. Out there they turn, and
     * all of them come back through the place where its target is by then.
     */
    private void tickRazor(ServerLevel level, int tick) {
        hover(RAZOR_HEIGHT);
        int since = tick - RAZOR.windUp();
        if (tick == 0) {
            playSound(KitefoxModule.RAZOR, 1.5F, 1);
        } else if (since < 0 && since >= -AIM_LOCK && tick % 2 == 0) {
            // The aim is fixed now, so this shows where they will go.
            for (int blade = -1; blade <= 1; blade++) {
                showWay(level, ground(position()), blade(blade), RAZOR.reach());
            }
        } else if (since == 0) {
            turned.clear();
            playSound(KitefoxModule.GUST, 1.5F, 1.5F);
            for (int blade = -1; blade <= 1; blade++) {
                Vec3 end = ground(position()).add(blade(blade).scale(RAZOR.reach()));
                turned.add(end);
                throwBlade(ground(position()), end, RAZOR_OUT);
            }
        } else if (since == RAZOR_OUT) {
            LivingEntity target = getTarget();
            comesBackTo = ground(target == null ? position() : target.position());
            playSound(KitefoxModule.RAZOR, 1.5F, 1.3F);
        } else if (since > RAZOR_OUT && since < RAZOR_OUT + RAZOR_TURNS && tick % 2 == 0) {
            turned.forEach(from -> showWay(level, from, comesBackTo.subtract(from).normalize(), RAZOR.reach()));
        } else if (since == RAZOR_OUT + RAZOR_TURNS) {
            nextStrike();
            playSound(KitefoxModule.GUST, 1.5F, 1.7F);
            turned.forEach(from -> throwBlade(from, from.add(comesBackTo.subtract(from).normalize().scale(RAZOR.reach())), RAZOR_OUT));
        }
    }

    private Vec3 ground(Vec3 at) {
        return new Vec3(at.x, ground, at.z);
    }

    /** The way of a blade: -1, 0 or 1. */
    private Vec3 blade(int number) {
        return aim().yRot((float) Math.toRadians(number * RAZOR_ANGLE));
    }

    private void throwBlade(Vec3 from, Vec3 to, int ticks) {
        Vec3 way = to.subtract(from);
        Show.of(this, Show.Kind.SLASH, from, (float) Math.toDegrees(Mth.atan2(-way.x, way.z)), ticks).size(way.length()).wide(RAZOR_WIDTH).block(Blocks.POWDER_SNOW.defaultBlockState())
                .hits(victim -> strike(victim, RAZOR)).appear();
    }

    private static void showWay(ServerLevel level, Vec3 from, Vec3 way, double length) {
        for (double far = 1; far < length; far += 1.5) {
            Vec3 at = from.add(way.scale(far));
            WarningParticles.send(level, ParticleTypes.CLOUD, at.x, at.y + 0.7, at.z, 1, 0, 0, 0, 0);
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
    protected boolean loseFooting(int ticks) {
        boolean opened = super.loseFooting(ticks);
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
        return attack.windUp() + (attack == WHIRL ? WHIRL.active() : EMPTIES);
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
}

package dev.spellbeasts.beast.gravemare;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.boss.Show;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Gallops at where its target will be, wheels round and does it again, and stamps a ring of soul fire out of the ground.
 * Whoever stays at its side after that gets its hind hooves, like behind any horse: it whirls round and kicks.
 * While it rests after the stamp, a player can get on its back. Whoever leans to the side its head turns to, three times in a
 * row, stays there, and it kneels. A rare one stamps three times, and calls fire out of the ground under those who run from it.
 */
public final class Gravemare extends BeastEntity {
    static final Attack PASS = new Attack("pass", 20, 28, 16, 16, 15);
    static final Attack REAR = new Attack("rear", 26, 10, 30, 9, 12);
    static final Attack KICK = new Attack("hind_kick", 12, 3, 12, 2, 12);
    // Under a rider. They have no reach: only the rider is thrown.
    static final Attack BUCK_LEFT = new Attack("buck_left", 18, 5, 17, 0, 9);
    static final Attack BUCK_RIGHT = new Attack("buck_right", 18, 5, 17, 0, 9);
    static final Attack GRAVE_FIRE = new Attack("grave_fire", 20, 50, 14, 16, 10);
    // Only a rare one has these.
    static final Attack TRIPLE = new Attack("triple_stamp", 26, 44, 30, 9, 11);
    /** A pass, and two horses of soul fire that come from both sides after it. */
    static final Attack GHOSTS = new Attack("ghosts", 20, 28, 16, 16, 10);

    private static final int REST = 24;

    // The pass. Speeds are blocks a tick, angles degrees.

    static final double PASS_SPEED = 0.6;
    /** Any closer it has no run-up. A runner gets that far away by themselves while it paws the ground. */
    private static final double CLOSEST_PASS = 5;
    private static final double CLOSEST_TO_RUNNER = 2;
    /** It aims at most this far ahead of its target, or a player with a fast horse would send it anywhere. */
    private static final double FURTHEST_AHEAD = 8;
    private static final float AIM_SPEED = 25;
    /** How far it still bends towards its target while it runs. Little enough that a step aside at the neck saves you. */
    private static final float BEND = 1.4F;
    /** It paws the ground at these ticks, see the animation. */
    private static final int FIRST_PAW = 10;
    private static final int SECOND_PAW = 18;
    /** Between two passes of one attack, and from the stamp to the kick: just long enough to turn. */
    private static final int TURN = 4;
    private static final int PATH_INTERVAL = 10;

    // The stamp.

    private static final double STAMP_RANGE = 4.5;
    /** Three times as fast as a sprint: nobody runs away from it. */
    private static final double RING_SPEED = 0.85;
    private static final int RING_SPARKS = 36;
    /** The ring hurts whoever is this near to it, measured from the middle of their body. */
    private static final double RING_WIDTH = 0.6;

    /** Of the three stamps, from one to the next: time to land and to jump again. */
    static final int NEXT_STAMP = 16;
    static final int STAMPS = 3;

    // The fire out of the ground.

    /** From one fire to the next. The last begins early enough to burn before the attack is over. */
    private static final int NEXT_FIRE = 10;
    private static final int FIRES = 4;
    /** So long the ground smoulders before it burns. */
    static final int SMOULDERS = 14;
    private static final double FIRE_RADIUS = 1.6;

    private static final int FIRE_INTERVAL = 240;

    // The ghosts.

    /** The ticks of the pass in which they set off, from this far away, and how wide they are on both sides of their way. */
    private static final List<Integer> GHOSTS_AT = List.of(8, 18);
    private static final double GHOST_FROM = 8;
    private static final double GHOST_WIDTH = 0.8;
    private static final int GHOST_RUNS = 30;
    private static final int GHOSTS_INTERVAL = 260;

    private static final double KICK_RANGE = 2.9;
    /** Fast enough to turn its back to whoever stands in front of it before the aim is fixed. */
    private static final float WHIRL = 30;
    /** A target that is faster than this is on its way somewhere. Blocks a tick; a player walks 0.22. */
    private static final double RUNNING = 0.15;

    // Riding it.

    static final int BUCKS = 3;
    static final int KNEELS = 90;
    /** Between two bucks. */
    private static final int BREATH = 6;
    /** Where the rider sits, in blocks above its feet at level III: a little lower than its back, as on a horse. */
    private static final double SADDLE = 1.35;
    /** How far the view of somebody who gets on is turned down, so that they see its neck. */
    private static final float RIDERS_PITCH = 20;

    /** How far away it circles its target, and how far ahead of a runner it cuts in. */
    private static final double CIRCLE = 7;

    /** How long its soul fire burns on whoever it has caught, in seconds. */
    private static final float BURNS = 3;

    /** How many passes are still to come in this attack. Server only, like everything below. */
    private int passesLeft;
    /** Where the ground smoulders or burns in this attack, in the order in which it began. */
    private final List<Vec3> fires = new ArrayList<>();
    /** How many bucks in a row its rider has stayed on. */
    private int bucksHeld;

    public Gravemare(EntityType<? extends Gravemare> type, Level level) {
        super(type, level);
    }

    // Choosing

    /**
     * It rides at whoever is far enough away for a run-up. Whoever is beside it gets the hooves: the hind ones if they stand
     * still behind it or have just been spared by the stamp, and the stamp if there is more room. It calls fire under
     * those who run or stay away, and a rare one brings two ghosts with it.
     */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (isVehicle()) {
            return random.nextBoolean() ? BUCK_LEFT : BUCK_RIGHT;
        }
        if (isHelper()) {
            return distance < KICK_RANGE ? KICK : null;
        }
        if (!hasLineOfSight(target)) {
            return null;
        }
        // Whoever runs past is gone before the hooves are there, unless they keep running round it.
        boolean isRunning = target.getKnownMovement().horizontalDistance() > RUNNING;
        boolean canKick = distance < KICK_RANGE && (!isRunning || isCrowded())
                && (lastAttack() == REAR || lastAttack() == TRIPLE || isCrowded() || isAtItsBack(target));
        boolean canStamp = distance < STAMP_RANGE && onGround();
        if (canKick || canStamp) {
            Attack close = choose()
                    .add(canKick, KICK, isAtItsBack(target) ? 6 : 4)
                    .add(canStamp && lastAttack() != REAR && lastAttack() != TRIPLE, REAR, 3)
                    .add(canStamp && isRare() && lastAttack() != REAR && lastAttack() != TRIPLE, TRIPLE, 3)
                    .pick();
            if (close != null) {
                passesLeft = 0;
                return close;
            }
        }
        // Finding out whether there is a way takes the game some work, so it isn't done every tick.
        if (distance < (isRunning ? CLOSEST_TO_RUNNER : CLOSEST_PASS) || distance > PASS.reach()
                || passesLeft == 0 && (tickCount % PATH_INTERVAL != 0 || !canReach(target))) {
            return null;
        }
        if (passesLeft == 0) {
            Attack first = choose()
                    .add(true, PASS, 3)
                    .add(lastAttack() != null && hasRested(GRAVE_FIRE, FIRE_INTERVAL), GRAVE_FIRE, isRunning || isKeptAway() ? 4 : 2)
                    .add(isRare() && hasRested(GHOSTS, GHOSTS_INTERVAL), GHOSTS, 4)
                    .pick();
            if (first != PASS) {
                return first;
            }
            passesLeft = isWeak() ? 3 : 2;
        }
        passesLeft--;
        return PASS;
    }

    @Override
    protected int restAfter(Attack attack) {
        if (isVehicle()) {
            return BREATH;
        }
        // Whoever is still beside it when its head comes up again gets the hooves at once.
        boolean isBesideIt = (attack == REAR || attack == TRIPLE) && getTarget() != null && distanceTo(getTarget()) < KICK_RANGE;
        return isBesideIt || attack == PASS && passesLeft > 0 ? TURN : REST;
    }

    /** Under a rider it is right there. Otherwise it would think that there is no way to them, and retreat. */
    @Override
    protected boolean canReach(LivingEntity target) {
        return isVehicle() || super.canReach(target);
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (isHelper()) {
            super.moveInFight(target, distance);
        } else if (isVehicle()) {
            getNavigation().stop();
        } else if (tickCount % 5 == 0) {
            Vec3 next = distance > 2 * CIRCLE ? target.position() : target.position().add(besideOrAhead(target).scale(CIRCLE));
            getNavigation().moveTo(next.x, next.y, next.z, 1);
            Path path = getNavigation().getPath();
            if (path == null || !path.canReach()) {
                // That place is inside a wall, and it would stop in front of it for as long as its target stands still.
                getNavigation().moveTo(target, 1);
            }
        }
    }

    /** Which way from its target it wants to be: in front of one that runs, and otherwise a sixth further round it. */
    private Vec3 besideOrAhead(LivingEntity target) {
        Vec3 way = target.getKnownMovement().multiply(1, 0, 1);
        return way.length() > RUNNING ? way.normalize()
                : target.position().vectorTo(position()).multiply(1, 0, 1).normalize().yRot(Mth.PI / 3);
    }

    // Attacking

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == PASS) {
            tickPass(level, PASS, tick);
        } else if (attack == GHOSTS) {
            tickPass(level, GHOSTS, tick);
            if (GHOSTS_AT.contains(tick - GHOSTS.windUp()) && getTarget() != null) {
                sendGhost(level, getTarget(), tick - GHOSTS.windUp() == GHOSTS_AT.getFirst() ? 1 : -1);
            }
        } else if (attack == REAR) {
            tickRear(level, tick);
        } else if (attack == TRIPLE) {
            tickTriple(level, tick);
        } else if (attack == GRAVE_FIRE) {
            tickFires(level, tick);
        } else if (attack == KICK) {
            if (tick == KICK.windUp()) {
                playSound(GravemareModule.KICK, 1, 1);
                Vec3 hooves = position().add(aim().scale(1.8));
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, hooves.x, getY() + 1, hooves.z, 16, 0.3, 0.3, 0.3, 0.06);
            }
            if (KICK.isActive(tick)) {
                strikeInFront(KICK, 100);
            }
        } else {
            tickBuck(attack, tick);
        }
    }

    /** It aims by itself in a pass, and under a rider it doesn't turn at all. */
    @Override
    protected float turnSpeed() {
        return isVehicle() || currentAttack() == PASS || currentAttack() == GHOSTS ? 0 : currentAttack() == KICK ? WHIRL : 20;
    }

    /** It kicks with its hind legs. */
    @Override
    protected float facing(Attack attack) {
        return attack == KICK ? 180 : 0;
    }

    /** From one side of its own way, right through where its target will be. It is a likeness of the mare, and burns in every hoofprint. */
    private void sendGhost(ServerLevel level, LivingEntity target, int side) {
        Vec3 from = target.position().add(aim().yRot(side * Mth.HALF_PI).scale(GHOST_FROM));
        Vec3 way = ahead(target, GHOST_FROM / PASS_SPEED).subtract(from).multiply(1, 0, 1).normalize();
        level.sendParticles(ParticleTypes.SOUL, from.x, from.y + 1, from.z, 20, 0.5, 0.6, 0.5, 0.03);
        level.playSound(null, from.x, from.y, from.z, GravemareModule.NEIGH, getSoundSource(), 1.5F, 0.6F);
        for (int i = 0; i < GHOST_RUNS * PASS_SPEED; i++) {
            Vec3 at = from.add(way.scale(i));
            WarningParticles.send(level, ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.1, at.z, 3, 0.2, 0.02, 0.2, 0.005);
        }
        Show.of(this, Show.Kind.ECHO, from, yawOf(way), GHOST_RUNS).size(GHOST_RUNS * PASS_SPEED).wide(GHOST_WIDTH)
                .hits(victim -> strikeLate(victim, GHOSTS, strikeSource())).appear();
    }

    private void tickPass(ServerLevel level, Attack pass, int tick) {
        LivingEntity target = getTarget();
        if (tick < PASS.windUp()) {
            if (tick == FIRST_PAW || tick == SECOND_PAW) {
                playSound(GravemareModule.PAW, 1.5F, 1);
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.1, getZ(), 8, 0.4, 0.05, 0.4, 0.03);
            }
            if (target != null && tick < PASS.windUp() - AIM_LOCK) {
                turnAim(whereItWillBe(target), AIM_SPEED);
            }
        } else if (PASS.isActive(tick)) {
            if (target != null && isAhead(target)) {
                turnAim(target.position(), BEND);
            }
            gallop(level, pass, tick);
        }
    }

    /** Where the target is when the gallop gets there, if it runs on as it does now. */
    private Vec3 whereItWillBe(LivingEntity target) {
        double ticks = AIM_LOCK + distanceTo(target) / PASS_SPEED;
        Vec3 way = target.getKnownMovement().multiply(ticks, 0, ticks);
        double length = way.length();
        return target.position().add(length > FURTHEST_AHEAD ? way.scale(FURTHEST_AHEAD / length) : way);
    }

    private boolean isAhead(LivingEntity target) {
        return target.position().subtract(position()).dot(aim()) > 0;
    }

    /** One tick of the run, straight through whoever is there. It stops at walls, lava and the void, and water slows it down. */
    private void gallop(ServerLevel level, Attack pass, int tick) {
        // The collision is the one of the last tick, so it says nothing yet in the first.
        boolean isHeldUp = tick > PASS.windUp() && horizontalCollision;
        if (isHeldUp || Abyss.isOnTheWay(level, position(), aim(), PASS_SPEED)) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            endEarly();
            return;
        }
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.2, 0, 0.2))) {
            if (strike(victim, pass)) {
                // One blow is enough. It doesn't wheel round for somebody who is down.
                passesLeft = 0;
            }
        }
        dash(isInWater() ? PASS_SPEED / 2 : PASS_SPEED);
        if (onGround()) {
            // Pressed to the ground, or it would sail off every downward slope.
            setDeltaMovement(getDeltaMovement().x, -PASS_SPEED, getDeltaMovement().z);
        }
        if (tick % 4 == 0) {
            playSound(GravemareModule.GALLOP, 1, 1);
        }
        // From its mane, and from the ground where its hooves have been.
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(0.6), getZ(), 2, 0.3, 0.3, 0.3, 0.01);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.1, getZ(), 3, 0.3, 0.02, 0.3, 0.005);
    }

    private void tickRear(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(GravemareModule.NEIGH, 1.5F, 1);
        } else if (tick == REAR.windUp()) {
            playSound(GravemareModule.STAMP, 1.5F, 1);
            burstAtHooves(level);
        }
        if (REAR.isActive(tick)) {
            ring(level, REAR, 1 + (tick - REAR.windUp()) * RING_SPEED);
        }
    }

    /** The fire of its fetlocks goes into the ground under its front hooves, and the ring comes out of it. */
    private void burstAtHooves(ServerLevel level) {
        Vec3 hooves = frontHooves();
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, hooves.x, hooves.y + 0.2, hooves.z, 40, 0.4, 0.1, 0.4, 0.08);
        level.sendParticles(ParticleTypes.SOUL, hooves.x, hooves.y + 0.2, hooves.z, 6, 0.4, 0.1, 0.4, 0.04);
    }

    private Vec3 frontHooves() {
        return position().add(aim().scale(0.7));
    }

    /** Three rings, each to be jumped. */
    private void tickTriple(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(GravemareModule.NEIGH, 1.5F, 0.85F);
        }
        int since = tick - TRIPLE.windUp();
        if (since < 0 || since >= STAMPS * NEXT_STAMP) {
            return;
        }
        int inRing = since % NEXT_STAMP;
        if (inRing == 0) {
            nextStrike();
            playSound(GravemareModule.STAMP, 1.5F, 1 - since / NEXT_STAMP * 0.1F);
            burstAtHooves(level);
        }
        if (inRing < REAR.active()) {
            ring(level, TRIPLE, 1 + inRing * RING_SPEED);
        }
    }

    /**
     * Beats the ground four times, and each time fire runs from its hoof to where its target is running to, and breaks out there.
     * Whoever turns when the ground begins to glow isn't there.
     */
    private void tickFires(ServerLevel level, int tick) {
        if (tick == 0) {
            fires.clear();
            playSound(GravemareModule.NEIGH, 1.5F, 0.7F);
        }
        LivingEntity target = getTarget();
        int since = tick - GRAVE_FIRE.windUp();
        if (target != null && since >= 0 && since < FIRES * NEXT_FIRE && since % NEXT_FIRE == 0
                && fires.size() == since / NEXT_FIRE) {
            fires.add(ahead(target, SMOULDERS));
            playSound(GravemareModule.PAW, 1.5F, 0.8F);
        }
        for (int i = 0; i < fires.size(); i++) {
            Vec3 at = fires.get(i);
            int age = since - i * NEXT_FIRE;
            if (age < SMOULDERS) {
                // It gets there halfway through, so that one sees where it comes from and still has time.
                Vec3 runner = frontHooves().lerp(at, Math.min(2.0 * (age + 1) / SMOULDERS, 1));
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, runner.x, runner.y + 0.1, runner.z, 6, 0.25, 0.02, 0.25, 0.005);
                for (int spark = 0; spark < 8; spark++) {
                    Vec3 edge = at.add(Vec3.directionFromRotation(0, spark * 45 + age * 10).scale(FIRE_RADIUS));
                    WarningParticles.send(level, ParticleTypes.SOUL_FIRE_FLAME, edge.x, edge.y + 0.1, edge.z, 1, 0.03, 0, 0.03, 0);
                }
            } else if (age == SMOULDERS) {
                level.playSound(null, at.x, at.y, at.z, GravemareModule.GRAVE_FIRE, getSoundSource(), 1.5F, 1);
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 1, at.z, 60, FIRE_RADIUS / 2, 0.8, FIRE_RADIUS / 2, 0.04);
                level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 0.5, at.z, 8, FIRE_RADIUS / 2, 0.3, FIRE_RADIUS / 2, 0.06);
                // Each of them can hurt the same player.
                nextStrike();
                strikeAround(at, FIRE_RADIUS, GRAVE_FIRE);
            }
        }
    }

    /** One tick of the ring that runs out from under its hooves. It stays on the ground, so one can jump over it. */
    private void ring(ServerLevel level, Attack stamp, double radius) {
        for (int i = 0; i < RING_SPARKS; i++) {
            Vec3 at = position().add(Vec3.directionFromRotation(0, i * 360F / RING_SPARKS).scale(radius));
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.15, at.z, 1, 0.05, 0.05, 0.05, 0.01);
        }
        // Everybody inside its first circle is hit, because the hooves come down there.
        double inner = radius == 1 ? 0 : radius - RING_WIDTH;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(stamp.reach(), 0, stamp.reach()))) {
            double distance = victim.position().subtract(position()).horizontalDistance();
            if (victim.onGround() && distance >= inner && distance <= radius + RING_WIDTH) {
                strike(victim, stamp);
            }
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == REAR || attack == TRIPLE || attack == GRAVE_FIRE) {
            victim.igniteForSeconds(BURNS);
        }
        // A helper keeps the monster near, or its player would have to run after it.
        if (attack == GRAVE_FIRE) {
            Targets.lift(victim, 1);
        } else if (!isHelper() && attack != REAR && attack != TRIPLE) {
            toss(victim, attack == BUCK_LEFT ? aim().yRot(-Mth.HALF_PI) : attack == BUCK_RIGHT ? aim().yRot(Mth.HALF_PI) : aim(), 0.8);
        }
    }

    // Under a rider

    /** Whether somebody can get on: after the stamp, while its head hangs. Works on both sides. */
    private boolean letsYouOn() {
        Attack stamp = shownAttack();
        return !isVehicle() && (stamp == REAR || stamp == TRIPLE) && attackTicks() >= stamp.windUp() + stamp.active();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!letsYouOn() || player.isSecondaryUseActive()) {
            return super.mobInteract(player, hand);
        }
        // The game saves a mount with the rider who leaves the server. A beast that the Keymaster has only borrowed from an item
        // must never be saved, or there would be two of it. A helper never gets here: it doesn't rear.
        if (player instanceof ServerPlayer rider && !isBorrowed() && rider.startRiding(this)) {
            // They got on from in front of it, and have to see its head to know what it is up to.
            rider.forceSetRotation(yBodyRot, false, RIDERS_PITCH, false);
            // Its fire doesn't burn its rider. Flames before their eyes would also hide the head.
            rider.clearFire();
            bucksHeld = 0;
            setTarget(player);
            stopAttack();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return new Vec3(0, SADDLE * scale, 0);
    }

    /** Its head turns to one side and stays there, and then it throws the other way. Whoever leans against that stays on. */
    private void tickBuck(Attack buck, int tick) {
        if (tick == 0) {
            playSound(GravemareModule.SNORT, 1, 1);
        }
        if (tick != buck.windUp() || !(getFirstPassenger() instanceof ServerPlayer rider)) {
            return;
        }
        Input keys = rider.getLastClientInput();
        // Both at once is no answer.
        boolean stays = buck == BUCK_LEFT ? keys.left() && !keys.right() : keys.right() && !keys.left();
        if (!stays) {
            rider.stopRiding();
            strike(rider, buck);
        } else if (++bucksHeld < BUCKS) {
            playSound(GravemareModule.HELD, 1, 1 + bucksHeld * 0.15F);
        } else {
            rider.stopRiding();
            open(KNEELS);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel && isVehicle() && getTarget() == null) {
            // The fight is over, and it is nobody's horse.
            ejectPassengers();
        }
    }
}

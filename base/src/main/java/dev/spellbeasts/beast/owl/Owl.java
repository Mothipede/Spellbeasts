package dev.spellbeasts.beast.owl;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.WingControl;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * An eagle owl that takes turns: it circles without a sound, comes down on you with its feet first, and then fights on foot
 * for a while before it takes off again.
 *
 * <p><b>Its trick is to duck.</b> It grabs for the head. Whoever sneaks once it has fixed its aim lets it shoot past over
 * them, and it ploughs into the ground: open. It sees whoever ducks too early, and comes in low instead. Its eyes flare up at the
 * moment in which the aim is fixed, so whoever looks at them knows when.
 *
 * <p>A rare one also takes its prey up into the air and lets go. Whoever sneaks wriggles out of its claws, and the sooner, the less far
 * they fall. And it spreads its wings, on which a large eye is painted, and blinds everyone who is still looking when its own eyes flare
 * up. Then it takes off at once: the blind have to duck by ear.
 */
public final class Owl extends BeastEntity {
    static final Attack SWOOP = new Attack("swoop", 22, 14, 24, 16, 13);
    static final Attack TALONS = new Attack("talons", 12, 6, 14, 2.5F, 9);
    public static final Attack SHOUT = new Attack("shout", 18, 6, 18, 5, 6);
    /** The swoop three times over, from side to side, without landing. */
    static final Attack PASSES = new Attack("passes", 22, 64, 24, 16, 8);
    /** Its own: hides under its wings. Whoever hits it then gets its claws, and it hardly feels the blow. */
    static final Attack MANTLE = new Attack("mantle", 14, 36, 24, 3, 8);
    static final Attack SNATCH = new Attack("snatch", 28, 14, 24, 16, 9);
    /** Its damage goes through armour. */
    static final Attack STARE = new Attack("stare", 30, 6, 20, 16, 4);
    /** What follows a snatch that has caught somebody. It climbs in the wind-up, and what hurts is the fall. */
    static final Attack CARRY = new Attack("carry", 26, 4, 14, 0, 0);

    /** Blocks a tick, circling, a bit faster than a sprinting player. */
    private static final double FLIGHT_SPEED = 6.4 / 20;
    private static final double DIVE_SPEED = 1.1;
    private static final double CIRCLE = 7;
    private static final double HEIGHT = 5;
    /** It circles at least this long, so that everybody can find it in the sky, and no longer than that. */
    private static final int CIRCLE_TICKS = 45;
    private static final int LONGEST_FLIGHT = 200;
    /** Between landing and taking off again: time to get at it with a sword. */
    private static final int ON_FOOT_TICKS = 110;
    private static final int SHORTEST_ON_FOOT = 30;

    /** How high above your feet its claws come when it goes for the head: over somebody who sneaks, not over one who stands. */
    private static final double HEAD = 1.5;
    /** How far beside its path somebody who ducks still counts as passed over. Ducking also slows them down. */
    private static final double PASSES_WITHIN = 3;
    private static final int TUMBLED = 60;

    // Three swoops in a row: how long each is, and the climb and the turn after it
    private static final int PASS = 12;
    private static final int PASS_AND_TURN = 26;
    private static final double CLIMBS = 0.2;
    private static final int PASSES_INTERVAL = 160;

    private static final int MANTLE_INTERVAL = 180;
    /** The part of a blow that gets through its wings. */
    private static final float THROUGH_WINGS = 0.25F;

    private static final double THROW = 1.1;
    /** Blocks. The fall costs 4 health more. */
    private static final double DROP = 7;
    /** Blocks a tick, up and ahead. */
    private static final double CLIMB_SPEED = DROP / CARRY.windUp();
    private static final double CARRIES_AHEAD = 0.12;
    /** How far up its prey it holds on, as a part of their height: by the shoulders. */
    private static final double SHOULDERS = 0.83;
    /** The widest prey that it can lift. Bigger ones it only throws up. */
    private static final double WIDEST_PREY = 1.4;
    /** Half the angle in which one looks into its eyes, as a cosine: 50 degrees. */
    private static final double IN_VIEW = 0.64;
    private static final int BLIND_TICKS = 70;
    /** By this tick of the stare its wings are spread. */
    private static final int SPREAD = 12;
    /** Half the angle of the cone in which its stare blinds, in degrees. */
    private static final float GLARE = 10;
    private static final int GOLD = 0xFFC94A;
    /** From the middle of its body to the eye on a spread wing. */
    private static final double TO_WING_EYE = 1.2;

    private final PathNavigation wings = createWings();
    private final PathNavigation legs = navigation;
    private final MoveControl<?> wingControl = new WingControl<>(this, FLIGHT_SPEED, 20);
    private final MoveControl<?> legControl = moveControl;

    /** Whether it is in the air, or on its way there. */
    private boolean aloft;
    /** For how long it has been circling, or on foot. */
    private int phase;
    private boolean stareNext = true;
    /** Weak: whether it has already dived a second time in this flight. */
    private boolean divedAgain;

    /** Whether its target can't see now. */
    private boolean hasBlinded;

    /** Whether the dive goes for the head, decided when the aim is fixed. */
    private boolean highDive;
    private Vec3 aimedAt = Vec3.ZERO;
    private Vec3 dive = Vec3.ZERO;
    private boolean diving;

    /** Client: how much it is flying, 0 to 1, now and a tick ago, so that wings open and fold smoothly. */
    private float flight;
    private float flightBefore;

    public Owl(EntityType<? extends Owl> type, Level level) {
        super(type, level);
        navigation.setCanFloat(true);
    }

    private PathNavigation createWings() {
        FlyingPathNavigation flying = new FlyingPathNavigation(this, level());
        flying.setCanFloat(true);
        return flying;
    }

    // What it does next

    /** On foot it kicks at whoever is near, and shouts them away if they won't leave it alone. In the air it only waits for the right moment. */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        if (aloft) {
            boolean canDive = phase >= CIRCLE_TICKS && distance < SWOOP.reach();
            // Whoever it has just blinded gets the quick dive, before they can see again.
            return choose().add(canDive, SWOOP, 3)
                    .add(canDive && lastAttack() != null && lastAttack() != STARE && hasRested(PASSES, PASSES_INTERVAL), PASSES, 3)
                    .add(canDive && isRare() && lastAttack() != null && lastAttack() != STARE, SNATCH, 3).pick();
        }
        if (!onGround()) {
            return null;
        }
        return choose()
                .add(distance < TALONS.reach(), TALONS, 3)
                .add(distance < TALONS.reach(), SHOUT, isCrowded() ? 9 : 1.5)
                .add(distance < MANTLE.reach() && hasRested(MANTLE, MANTLE_INTERVAL), MANTLE, isCrowded() ? 7 : 2)
                .add(isRare() && stareNext && distance > 4 && distance < STARE.reach() - 2, STARE, 3)
                .pick();
    }

    @Override
    protected int restAfter(Attack attack) {
        return attack == TALONS || attack == SHOUT || attack == MANTLE ? 16 : 24;
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        phase++;
        if (hasBlinded) {
            hasBlinded = false;
            takeOff();
            // It has to come while they can't see. Its call and its screech tell them when.
            phase = CIRCLE_TICKS / 2;
        } else if (!aloft) {
            // It doesn't run after anybody: out of reach of its feet, it goes back to where it is at home.
            boolean isOutOfReach = distance > 5 && phase > SHORTEST_ON_FOOT;
            if (phase > ON_FOOT_TICKS) {
                takeOff();
            } else if (isOutOfReach || lastAttack() == SHOUT && phase > SHORTEST_ON_FOOT) {
                takeOff();
                // It had no rest to speak of, and they have little time to eat.
                phase = CIRCLE_TICKS / 2;
            } else {
                super.moveInFight(target, distance);
            }
            return;
        }
        if (phase > LONGEST_FLIGHT) {
            // Under a low roof it may never get a clear dive.
            land();
        } else if (tickCount % 10 == 0) {
            Vec3 out = position().subtract(target.position()).multiply(1, 0, 1).normalize();
            // Along a wall its circle may never bring it in sight of someone in a corner.
            double circle = getSensing().hasLineOfSight(target) ? CIRCLE : 1;
            Vec3 next = target.position().add(out.yRot(getId() % 2 == 0 ? 0.8F : -0.8F).scale(circle));
            getNavigation().moveTo(next.x, target.getY() + headroom(target), next.z, 1);
        }
    }

    /** How high above the target it can fly: {@link #HEIGHT}, or less under a roof. */
    private double headroom(LivingEntity target) {
        Vec3 eyes = target.getEyePosition();
        Vec3 up = level().clip(new ClipContext(eyes, eyes.add(0, HEIGHT, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getLocation();
        return Math.max(1.5, up.y - target.getY() - getBbHeight());
    }

    /** It gets everywhere, but it has to see you. */
    @Override
    protected boolean canReach(LivingEntity target) {
        return hasLineOfSight(target) || super.canReach(target);
    }

    // Attacks

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == SWOOP || attack == SNATCH) {
            tickDive(level, attack, tick);
        } else if (attack == PASSES) {
            tickPasses(level, tick);
        } else if (attack == MANTLE) {
            tickMantle(tick);
        } else if (attack == CARRY) {
            tickCarry(tick);
        } else if (attack == TALONS) {
            tickTalons(tick);
        } else if (attack == SHOUT) {
            tickShout(tick);
        } else {
            tickStare(level, tick);
        }
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == SWOOP || attack == SNATCH || attack == PASSES ? AIM_LOCK + distance / DIVE_SPEED : 0;
    }

    /** Calls while it hangs in the air, which is all one hears of it, and comes in a straight line. */
    private void tickDive(ServerLevel level, Attack attack, int tick) {
        int windUp = attack.windUp();
        if (tick == 0) {
            playSound(attack == SNATCH ? OwlModule.HISS : OwlModule.CALL, 2, 1);
        }
        if (tick < windUp) {
            setDeltaMovement(getDeltaMovement().multiply(0.7, 0, 0.7).add(0, tick < windUp / 2 ? 0.04 : 0, 0));
        }
        if (tick == windUp - AIM_LOCK) {
            fixAim(attack);
        } else if (tick == windUp) {
            beginDive();
        }
        if (diving && tick >= windUp) {
            if (!attack.isActive(tick) || horizontalCollision) {
                endDive();
            } else {
                fly(level, attack);
            }
        }
        if (tick == attack.length() - 1) {
            divedAgain = isWeak() && !divedAgain;
            if (divedAgain) {
                // Badly hurt, it comes a second time at once.
                takeOff();
                phase = CIRCLE_TICKS / 2;
            }
        }
    }

    private void fixAim(Attack attack) {
        LivingEntity target = getTarget();
        highDive = target != null && !isLow(target);
        aimedAt = target == null ? position().add(aim().scale(6)) : aimedPlace(attack, target).add(0, highDive ? HEAD : 0.2, 0);
    }

    private void beginDive() {
        dive = aimedAt.subtract(position()).normalize().scale(DIVE_SPEED);
        diving = true;
        playSound(OwlModule.SCREECH, 1.5F, 1);
    }

    /** One can duck under each of them, as under a single one. */
    private void tickPasses(ServerLevel level, int tick) {
        int since = tick - PASSES.windUp();
        if (since < 0 || since >= PASSES.active()) {
            tickDive(level, PASSES, tick);
            return;
        }
        int inPass = since % PASS_AND_TURN;
        LivingEntity target = getTarget();
        if (inPass == 0) {
            nextStrike();
            beginDive();
        }
        if (inPass < PASS) {
            if (diving && !horizontalCollision) {
                fly(level, PASSES);
            }
            return;
        }
        diving = since > PASSES.active() - 2;
        setDeltaMovement(getDeltaMovement().multiply(0.7, 0, 0.7).add(0, CLIMBS, 0));
        int left = PASS_AND_TURN - inPass;
        if (left > AIM_LOCK && target != null) {
            turnAim(aimedPlace(PASSES, target), 2 * turnSpeed());
        } else if (left == AIM_LOCK) {
            fixAim(PASSES);
        }
    }

    private void tickMantle(int tick) {
        if (tick == 0) {
            playSound(OwlModule.HISS, 1.5F, 1.2F);
        } else if (tick == MANTLE.windUp() + MANTLE.active()) {
            playSound(OwlModule.GUST, 0.7F, 1.2F);
        }
    }

    private boolean isMantled() {
        return currentAttack() == MANTLE && MANTLE.isActive(attackTicks());
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean isMantled = isMantled();
        boolean hurt = super.hurtServer(level, source, isMantled ? damage * THROUGH_WINGS : damage);
        if (hurt && isMantled && source.getDirectEntity() instanceof LivingEntity attacker && distanceTo(attacker) < MANTLE.reach() + 1) {
            nextStrike();
            playSound(OwlModule.TALONS, 1.2F, 0.9F);
            strike(attacker, MANTLE);
        }
        return hurt;
    }

    private void fly(ServerLevel level, Attack attack) {
        if (getY() <= aimedAt.y) {
            // Level from here on, or it would hit the ground at your feet.
            dive = new Vec3(dive.x, Math.max(0, dive.y), dive.z);
        }
        setDeltaMovement(dive);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(PASSES_WITHIN, 1.5, PASSES_WITHIN), this::mayStrike)) {
            if (highDive && isLow(victim)) {
                if (victim instanceof Player && hasPassed(victim)) {
                    tumble();
                    return;
                }
            } else if (getBoundingBox().inflate(0.4, 0.2, 0.4).intersects(victim.getBoundingBox()) && strike(victim, attack)) {
                // From one pass it flies on into the next.
                if (attack != PASSES && (attack != SNATCH || !grab(victim))) {
                    endDive();
                }
                return;
            }
        }
    }

    /** Takes somebody along, if they aren't too big, don't sneak and don't hang over the void. */
    private boolean grab(LivingEntity prey) {
        if (!prey.isAlive() || prey.getBbWidth() > WIDEST_PREY || Abyss.isBelow(level(), prey.position()) || !prey.startRiding(this)) {
            return false;
        }
        diving = false;
        // Up to where it holds them by the shoulders. Otherwise it would push them into the ground.
        setPos(prey.getX(), prey.getY() + prey.getBbHeight() * SHOULDERS, prey.getZ());
        setDeltaMovement(Vec3.ZERO);
        startAttack(CARRY);
        return true;
    }

    /** Straight up with heavy strokes. Without prey, because it got loose, it gives up. */
    private void tickCarry(int tick) {
        if (tick < CARRY.windUp() && isVehicle()) {
            if (tick % 8 == 0) {
                playSound(OwlModule.GUST, 0.7F, 0.8F);
            }
            Vec3 ahead = aim().scale(CARRIES_AHEAD);
            setDeltaMovement(ahead.x, CLIMB_SPEED, ahead.z);
        } else if (tick <= CARRY.windUp()) {
            if (isVehicle()) {
                playSound(OwlModule.SCREECH, 1.5F, 1.1F);
            }
            // Lets go of them, too.
            land();
            endEarly();
        }
    }

    /** Hanging from its feet. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return new Vec3(0, passenger.getVehicleAttachmentPoint(this).y - passenger.getBbHeight() * SHOULDERS, 0);
    }

    /** Where they hang, and not on its back, but never in the ground. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 below = position().subtract(0, passenger.getBbHeight() * SHOULDERS, 0);
        return level().clip(new ClipContext(position(), below, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
    }

    /** What it carries doesn't steer it. */
    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    /** Sneaking, crawling or swimming. */
    private static boolean isLow(LivingEntity victim) {
        return victim instanceof Player && victim.getBbHeight() < victim.getDimensions(Pose.STANDING).height() - 0.2;
    }

    /** Whether it is over somebody now, or already beyond. */
    private boolean hasPassed(LivingEntity victim) {
        Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
        return to.lengthSqr() < 1 || to.dot(dive) <= 0;
    }

    /** It grabbed at nothing, loses its balance and slides along the ground. */
    private void tumble() {
        endDive();
        setDeltaMovement(dive.x * 0.6, -0.3, dive.z * 0.6);
        open(TUMBLED);
    }

    /** Spreads its wings and comes down where it is. */
    private void endDive() {
        diving = false;
        land();
        setDeltaMovement(getDeltaMovement().scale(0.3));
    }

    /** One foot and then the other. */
    private void tickTalons(int tick) {
        int second = TALONS.windUp() + TALONS.active() / 2;
        if (tick == TALONS.windUp() || tick == second) {
            playSound(OwlModule.TALONS, 1, tick == second ? 1.15F : 1);
        }
        if (TALONS.isActive(tick)) {
            // The second kick only gets those whom the first one missed: hits this close together don't count twice.
            strikeInFront(TALONS, 90);
        }
    }

    /** Shouts at whoever is in front of it, and its renderer shows the sound. */
    private void tickShout(int tick) {
        if (tick == SHOUT.windUp()) {
            playSound(OwlModule.HOOT, 1, 0.75F);
        }
        if (SHOUT.isActive(tick)) {
            strikeInFront(SHOUT, 100);
        }
    }

    /** From the moment its wings are spread it looks straight on. */
    @Override
    protected float turnSpeed() {
        return currentAttack() == STARE && attackTicks() >= SPREAD ? 0 : super.turnSpeed();
    }

    private boolean isInGlare(LivingEntity victim) {
        return victim.position().subtract(position()).multiply(1, 0, 1).normalize().dot(aim()) > Math.cos(GLARE * Mth.DEG_TO_RAD);
    }

    /** Light runs from the eyes on its wings to its own, and they flare up. Whoever is looking at them then sees nothing else for a while. */
    private void tickStare(ServerLevel level, int tick) {
        if (tick == 0) {
            stareNext = false;
            playSound(OwlModule.STARE, 2, 1);
        }
        Vec3 eyes = getEyePosition();
        if (tick >= SPREAD && tick < STARE.windUp()) {
            // A cone of light shows where it looks. It doesn't turn any more, so one can also walk out of that.
            for (int side = -1; side <= 1; side++) {
                Vec3 at = eyes.add(aim().yRot(side * GLARE * Mth.DEG_TO_RAD).scale(1 + (tick - SPREAD) % 9 * (STARE.reach() - 1) / 8));
                WarningParticles.send(level, ParticleTypes.END_ROD, at.x, at.y - 0.6, at.z, 1, 0, 0, 0, 0);
            }
        }
        if (tick >= SPREAD && tick < STARE.windUp() && tick % 2 == 0) {
            Vec3 front = eyes.add(aim().scale(0.7));
            TrailParticleOption light = new TrailParticleOption(front, GOLD, 10);
            for (int side = -1; side <= 1; side += 2) {
                Vec3 wing = eyes.add(aim().yRot(side * (float) Math.PI / 2).scale(TO_WING_EYE));
                WarningParticles.send(level, light, wing.x, wing.y, wing.z, 2, 0.1, 0.1, 0.1, 0);
            }
        }
        if (tick != STARE.windUp()) {
            return;
        }
        level.sendParticles(ParticleTypes.END_ROD, eyes.x, eyes.y, eyes.z, 20, 0.3, 0.2, 0.3, 0.15);
        for (Player player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(STARE.reach()), this::mayStrike)) {
            Vec3 toEyes = eyes.subtract(player.getEyePosition());
            if (toEyes.length() < STARE.reach() && player.getLookAngle().dot(toEyes.normalize()) > IN_VIEW && isInGlare(player) && player.hasLineOfSight(this)) {
                if (strike(player, STARE, isHelper() ? strikeSource() : damageSources().indirectMagic(this, this)) && player == getTarget()) {
                    hasBlinded = true;
                }
            }
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == MANTLE) {
            toss(victim, victim.position().subtract(position()), THROW / 2);
        } else if (attack == SHOUT) {
            toss(victim, victim.position().subtract(position()), THROW);
        } else if (attack == SNATCH) {
            if (!(victim instanceof Player && Abyss.isBelow(level(), victim.position()))) {
                // For whoever is too big for it, or crouches. The others don't get to fly: it holds them.
                Targets.lift(victim, DROP);
            }
        } else if (attack == STARE) {
            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND_TICKS), this);
        }
    }

    // Flying

    private void takeOff() {
        aloft = true;
        phase = 0;
        useWingsOrLegs();
    }

    private void land() {
        ejectPassengers();
        aloft = false;
        phase = 0;
        stareNext = true;
        useWingsOrLegs();
    }

    private void useWingsOrLegs() {
        navigation.stop();
        navigation = aloft ? wings : legs;
        moveControl = aloft ? wingControl : legControl;
        setNoGravity(aloft);
    }

    /** Falls out of the air, whatever it was that opened it. */
    @Override
    protected boolean loseFooting(int ticks) {
        boolean opened = super.loseFooting(ticks);
        if (opened) {
            diving = false;
            land();
        }
        return opened;
    }

    @Override
    public void aiStep() {
        if (level().isClientSide()) {
            flightBefore = flight;
            flight = Math.clamp(flight + (onGround() ? -0.2F : 0.2F), 0, 1);
        } else if (aloft && (isDeadOrDying() || currentAttack() == null && getTarget() == null)) {
            land();
        } else if (!aloft && isNoGravity()) {
            // It was saved in mid-flight.
            setNoGravity(false);
        }
        super.aiStep();
        if (!onGround() && !isOpen() && !isNoGravity() && getDeltaMovement().y < 0) {
            // Glides down.
            setDeltaMovement(getDeltaMovement().multiply(1, 0.75, 1));
        }
    }

    @Override
    protected boolean omnidirectionalAirMover() {
        return isNoGravity();
    }

    /** It has wings, also when it falls out of the sky. */
    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {
    }

    /** Client: how much it is flying in this frame, 0 to 1. */
    public float flight(float partialTicks) {
        return flightBefore + (flight - flightBefore) * partialTicks;
    }

    // Voice. Its wings have none: that is what makes it an owl.

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }
}

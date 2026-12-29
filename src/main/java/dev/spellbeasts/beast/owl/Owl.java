package dev.spellbeasts.beast.owl;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.Abyss;
import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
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
    static final Attack GUST = new Attack("gust", 18, 6, 18, 5, 6);
    static final Attack SNATCH = new Attack("snatch", 28, 14, 24, 16, 9);
    /** Its damage goes through armour. */
    static final Attack STARE = new Attack("stare", 30, 6, 20, 16, 5);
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

    /** How high above your feet its claws come when it goes for the head: over somebody who sneaks, not over one who stands. */
    private static final double HEAD = 1.5;
    /** How far beside its path somebody who ducks still counts as passed over. Ducking also slows them down. */
    private static final double PASSES = 3;
    private static final int TUMBLED = 60;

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
    private static final int GOLD = 0xFFC94A;
    /** From the middle of its body to the eye on a spread wing. */
    private static final double TO_WING_EYE = 1.2;

    private final PathNavigation wings = createWings();
    private final PathNavigation legs = navigation;
    private final MoveControl<?> wingControl = new WingControl();
    private final MoveControl<?> legControl = moveControl;

    /** Whether it is in the air, or on its way there. */
    private boolean aloft;
    /** For how long it has been circling, or on foot. */
    private int phase;
    private boolean gustNext;
    private boolean snatchNext;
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

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        boolean sees = hasLineOfSight(target);
        if (aloft) {
            return sees && phase >= CIRCLE_TICKS && distance < SWOOP.reach() ? isRare() && snatchNext ? SNATCH : SWOOP : null;
        }
        if (!sees || !onGround()) {
            return null;
        }
        if (distance < TALONS.reach()) {
            return gustNext ? GUST : TALONS;
        }
        return isRare() && stareNext && distance > 4 && distance < STARE.reach() - 2 ? STARE : null;
    }

    @Override
    protected int restAfter(Attack attack) {
        return attack == TALONS || attack == GUST ? 16 : 24;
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
            if (phase > ON_FOOT_TICKS) {
                takeOff();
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
            Vec3 next = target.position().add(out.yRot(getId() % 2 == 0 ? 0.8F : -0.8F).scale(CIRCLE));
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
        } else if (attack == CARRY) {
            tickCarry(tick);
        } else if (attack == TALONS) {
            tickTalons(tick);
        } else if (attack == GUST) {
            tickGust(level, tick);
        } else {
            tickStare(level, tick);
        }
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == SWOOP || attack == SNATCH ? AIM_LOCK + distance / DIVE_SPEED : 0;
    }

    /** Calls while it hangs in the air, which is all one hears of it, and comes in a straight line. */
    private void tickDive(ServerLevel level, Attack attack, int tick) {
        int windUp = attack.windUp();
        if (tick == 0) {
            snatchNext = attack == SWOOP;
            playSound(attack == SWOOP ? OwlModule.CALL : OwlModule.HISS, 2, 1);
        }
        if (tick < windUp) {
            setDeltaMovement(getDeltaMovement().multiply(0.7, 0, 0.7).add(0, tick < windUp / 2 ? 0.04 : 0, 0));
        }
        if (tick == windUp - AIM_LOCK) {
            LivingEntity target = getTarget();
            highDive = target != null && !isLow(target);
            aimedAt = target == null ? position().add(aim().scale(6)) : aimedPlace(attack, target).add(0, highDive ? HEAD : 0.2, 0);
        } else if (tick == windUp) {
            dive = aimedAt.subtract(position()).normalize().scale(DIVE_SPEED);
            diving = true;
            playSound(OwlModule.SCREECH, 1.5F, 1);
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

    private void fly(ServerLevel level, Attack attack) {
        if (getY() <= aimedAt.y) {
            // Level from here on, or it would hit the ground at your feet.
            dive = new Vec3(dive.x, Math.max(0, dive.y), dive.z);
        }
        setDeltaMovement(dive);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(PASSES, 1.5, PASSES), this::mayStrike)) {
            if (highDive && isLow(victim)) {
                if (victim instanceof Player && hasPassed(victim)) {
                    tumble();
                    return;
                }
            } else if (getBoundingBox().inflate(0.4, 0.2, 0.4).intersects(victim.getBoundingBox()) && strike(victim, attack)) {
                if (attack != SNATCH || !grab(victim)) {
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
        if (tick == 0) {
            gustNext = true;
        }
        int second = TALONS.windUp() + TALONS.active() / 2;
        if (tick == TALONS.windUp() || tick == second) {
            playSound(OwlModule.TALONS, 1, tick == second ? 1.15F : 1);
        }
        if (TALONS.isActive(tick)) {
            // The second kick only gets those whom the first one missed: hits this close together don't count twice.
            strikeInFront(TALONS, 90);
        }
    }

    /** Beats the air at whoever is in front of it. */
    private void tickGust(ServerLevel level, int tick) {
        if (tick == 0) {
            gustNext = false;
        }
        if (tick == GUST.windUp()) {
            playSound(OwlModule.GUST, 1.5F, 1);
            Vec3 aim = aim();
            for (int i = 1; i <= 4; i++) {
                level.sendParticles(ParticleTypes.CLOUD, getX() + aim.x * i, getY(0.4), getZ() + aim.z * i, 4, 0.2 * i, 0.3, 0.2 * i, 0.05);
            }
        }
        if (GUST.isActive(tick)) {
            strikeInFront(GUST, 100);
        }
    }

    /** Light runs from the eyes on its wings to its own, and they flare up. Whoever is looking at them then sees nothing else for a while. */
    private void tickStare(ServerLevel level, int tick) {
        if (tick == 0) {
            stareNext = false;
            playSound(OwlModule.STARE, 2, 1);
        }
        Vec3 eyes = getEyePosition();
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
            if (toEyes.length() < STARE.reach() && player.getLookAngle().dot(toEyes.normalize()) > IN_VIEW && player.hasLineOfSight(this)) {
                if (strike(player, STARE, isHelper() ? strikeSource() : damageSources().indirectMagic(this, this)) && player == getTarget()) {
                    hasBlinded = true;
                }
            }
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == GUST) {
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
    public boolean open(int ticks) {
        boolean opened = super.open(ticks);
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

    /** Steers it through the air at an even speed, with soft turns. The game's own control is far too slow for a chase. */
    private final class WingControl extends MoveControl<Owl> {
        private WingControl() {
            super(Owl.this);
        }

        @Override
        public void tick() {
            if (operation != Operation.MOVE_TO) {
                return;
            }
            operation = Operation.WAIT;
            Vec3 way = new Vec3(wantedX, wantedY, wantedZ).subtract(mob.position());
            double speed = Math.min(FLIGHT_SPEED * speedModifier, way.length());
            // Keeps four fifths of the old speed. The game has already slowed that by air resistance, 0.91.
            mob.setDeltaMovement(mob.getDeltaMovement().scale(0.8 / 0.91).add(way.normalize().scale(speed * 0.2)));
            if (way.horizontalDistanceSqr() > 0.01) {
                mob.setYRot(rotlerp(mob.getYRot(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)), 20));
            }
        }
    }

    // Voice. Its wings have none: that is what makes it an owl.

    @Override
    protected SoundEvent getAmbientSound() {
        return OwlModule.HOOT;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return OwlModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return OwlModule.DEATH;
    }
}

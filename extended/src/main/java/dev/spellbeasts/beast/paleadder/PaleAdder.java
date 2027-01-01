package dev.spellbeasts.beast.paleadder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.spit.Spit;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A fat viper with a head too big for it. It strikes farther than one thinks, and whoever it bites heals badly from then on. Its own
 * attack is what that head is for: it takes people into its mouth, whole, and chews. Whoever sneaks slips out.
 *
 * <p><b>Its trick is its own reach.</b> A strike that finds nobody leaves it stretched out with its head flat on the ground. Whoever
 * jumps on the head then pins it down.
 */
public final class PaleAdder extends BeastEntity {
    static final Attack STRIKE = new Attack("strike", 16, 5, 30, 2.8F, 10);
    /** A fan of venom. */
    static final Attack SPIT = new Attack("spit", 16, 4, 18, 12, 9);
    /** The snap itself, and then the same again with every gulp. */
    static final Attack SWALLOW = new Attack("swallow", 20, 60, 24, 1.8F, 3.5F);
    /** Shoots along the ground at whoever keeps away. */
    static final Attack DART = new Attack("dart", 18, 14, 22, 0.4F, 9);

    private static final double DARTS_FROM = 4.5;
    private static final double DARTS_WITHIN = 11;
    private static final double DART_SPEED = 0.75;
    private static final int DEEPEST_DROP = 3;

    private static final int DROPS = 5;
    /** Degrees between two drops. From three blocks away one fits through. */
    private static final float BETWEEN_DROPS = 20;
    private static final double SPIT_SPEED = 0.8;
    /** Blocks above its feet that the drops fly. */
    private static final double SPIT_HEIGHT = 0.9;

    /** Ticks after the wind-up in which its mouth can still shut on somebody. */
    private static final int SNAPS_FOR = 5;
    private static final double SNAP_STEP = 0.4;
    private static final double SWALLOWS_WITHIN = 2.8;
    private static final int GULP_EVERY = 16;
    /** Nothing wider fits, not even into this mouth. */
    private static final double WIDEST_PREY = 1.4;
    /** Where its prey sits, from its own middle, in blocks. The upper half looks out. */
    private static final double MOUTH_AHEAD = 2.2;
    private static final double MOUTH_HEIGHT = -0.35;
    private static final double SPITS_OUT = 0.6;
    /** So many blows from inside are more than it can stand, and then it chokes for this long. */
    private static final int BLOWS_TO_CHOKE = 3;
    private static final int CHOKING = 60;
    /** So that this is the last thing written there, after how to get off. */
    private static final int HINTS_AT = 6;

    /** From its middle to its head while it lies stretched out, and how near one has to land, in blocks. */
    private static final double TO_HEAD = 2.3;
    private static final double HEAD_SIZE = 0.8;
    private static final double HEAD_HEIGHT = 1.5;
    private static final int PINNED = 80;

    /** Whom it has in its mouth. */
    private @Nullable LivingEntity prey;
    /** How often whoever is in its mouth has hit it, and how far their swing was a tick ago. */
    private int blows;
    private float lastSwing;
    /** Whether its last strike has found somebody. */
    private boolean hasBitten;

    public PaleAdder(EntityType<? extends PaleAdder> type, Level level) {
        super(type, level);
    }

    /** It strikes at whoever is in front of it, swallows whoever stays there, and spits or darts at whoever keeps away. */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        double beside = distance - getBbWidth() / 2;
        // Who is just running past is less worth its best attack.
        boolean willBeNear = position().distanceTo(ahead(target, STRIKE.windUp())) < STRIKE.reach() + 1;
        return choose()
                .add(beside < STRIKE.reach(), STRIKE, willBeNear ? 5 : 3)
                .add(beside < SWALLOWS_WITHIN && target.getBbWidth() < WIDEST_PREY && hasRested(SWALLOW, 200), SWALLOW, isCrowded() ? 8 : 4)
                .add(distance > SWALLOWS_WITHIN && distance < SPIT.reach() - 2 && hasRested(SPIT, 100), SPIT, isKeptAway() ? 5 : 4)
                .add(distance > DARTS_FROM && distance < DARTS_WITHIN, DART, isKeptAway() ? 6 : 3)
                .pick();
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == STRIKE || attack == SWALLOW ? AIM_LOCK + 1 : attack == SPIT ? AIM_LOCK + distance / SPIT_SPEED : attack == DART ? AIM_LOCK + distance / DART_SPEED : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == STRIKE) {
            tickStrike(level, tick);
        } else if (attack == SPIT) {
            tickSpit(level, tick);
        } else if (attack == SWALLOW) {
            tickSwallow(level, tick);
        } else {
            tickDart(level, tick);
        }
    }

    /** Draws back, and is stretched out straight a moment later. If it has missed, its head lies there for a while. */
    private void tickStrike(ServerLevel level, int tick) {
        if (tick == 0) {
            hasBitten = false;
            playSound(PaleAdderModule.HISS, 1.2F, 1);
        } else if (tick == STRIKE.windUp()) {
            playSound(PaleAdderModule.STRIKE, 1.2F, 1);
        }
        if (STRIKE.isActive(tick)) {
            strikeInFront(STRIKE, 50);
        } else if (tick >= STRIKE.windUp() + STRIKE.active() && !hasBitten && isHeadJumpedOn(level)) {
            playSound(PaleAdderModule.PINNED, 1.3F, 1);
            open(PINNED);
        }
    }

    /** Whether a player is just coming down on its head. */
    private boolean isHeadJumpedOn(ServerLevel level) {
        Vec3 head = position().add(aim().scale(TO_HEAD * getScale()));
        AABB above = new AABB(head.x, head.y, head.z, head.x, head.y + HEAD_HEIGHT, head.z).inflate(HEAD_SIZE, 0, HEAD_SIZE);
        return !level.getEntitiesOfClass(Player.class, above,
                player -> !player.isSpectator() && !player.onGround() && player.fallDistance > 0).isEmpty();
    }

    private void tickSpit(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(PaleAdderModule.HISS, 1.2F, 1.3F);
        } else if (tick == SPIT.windUp()) {
            playSound(PaleAdderModule.SPIT, 1.2F, 1);
            Vec3 mouth = position().add(aim().scale(0.9 * getScale())).add(0, SPIT_HEIGHT, 0);
            for (int i = 0; i < DROPS; i++) {
                Vec3 way = aim().yRot((i - (DROPS - 1) / 2F) * BETWEEN_DROPS * Mth.DEG_TO_RAD);
                Spit.send(level, this, Spit.Kind.VENOM, mouth, way, SPIT_SPEED, SPIT.reach(), (victim, source) -> strike(victim, SPIT, source));
            }
        }
    }

    // Swallowing

    /** Throws its mouth over somebody and gulps at them until they slip out, or until it has had enough of them. */
    private void tickSwallow(ServerLevel level, int tick) {
        int ticks = tick - SWALLOW.windUp();
        if (tick == 0) {
            prey = null;
            playSound(PaleAdderModule.HISS, 1.3F, 0.6F);
        } else if (ticks == 0) {
            playSound(PaleAdderModule.STRIKE, 1.3F, 0.7F);
        }
        if (ticks < 0 || !SWALLOW.isActive(tick)) {
            return;
        }
        if (ticks < SNAPS_FOR && prey == null) {
            if (!isEdgeAhead(SNAP_STEP, 1, DEEPEST_DROP)) {
                dash(SNAP_STEP);
            }
            strikeInFront(SWALLOW, 60);
        } else if (prey == null || !hasPassenger(prey)) {
            // It has bitten into the air, or they have got out.
            endEarly();
        } else if (isHitFromInside(prey)) {
            spitOut();
            open(CHOKING);
        } else if (ticks == SWALLOW.active() - 1) {
            spitOut();
        } else if (ticks == SNAPS_FOR + HINTS_AT && prey instanceof Player player) {
            player.sendOverlayMessage(Component.translatable("spellbeasts.pale_adder.swallowed"));
        } else if (ticks % GULP_EVERY == 0) {
            playSound(PaleAdderModule.GULP, 1.2F, 1);
            // Not with strike, which would pull them out of its mouth.
            prey.hurtServer(level, strikeSource(), damageOf(SWALLOW));
        }
    }

    /**
     * The game lets nobody hit what they ride on, so here every swing counts as a blow, wherever they look.
     *
     * @return whether it has had enough of them
     */
    private boolean isHitFromInside(LivingEntity inside) {
        float swing = inside.isSwinging() ? inside.getSwingAnimation(1) : -1;
        // A new swing can begin before the last one is over.
        boolean isNew = swing >= 0 && (lastSwing < 0 || swing < lastSwing);
        lastSwing = swing;
        if (!isNew || !(inside instanceof Player player)) {
            return false;
        }
        player.attack(this);
        return isAlive() && ++blows >= BLOWS_TO_CHOKE;
    }

    private void takeIntoMouth(LivingEntity victim) {
        if (victim.isAlive() && victim.getBbWidth() < WIDEST_PREY && victim.startRiding(this)) {
            prey = victim;
            blows = 0;
            // The swing that has just been going on was meant for its outside.
            lastSwing = 0;
            playSound(PaleAdderModule.GULP, 1.3F, 0.8F);
        }
    }

    private void spitOut() {
        LivingEntity spat = prey;
        prey = null;
        ejectPassengers();
        if (spat != null) {
            playSound(PaleAdderModule.SPIT, 1.2F, 0.7F);
            toss(spat, aim(), SPITS_OUT);
        }
    }

    /** Whatever ends the attack, it lets go. A blow of a friend that opens it does so, too. */
    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (isVehicle() && currentAttack() != SWALLOW) {
            spitOut();
        }
    }

    /** In its mouth, up to the belt. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return new Vec3(0, MOUTH_HEIGHT, MOUTH_AHEAD).scale(scale).yRot(-yBodyRot * Mth.DEG_TO_RAD);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 before = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(MOUTH_AHEAD)).add(0, 0.1, 0);
        return level().noCollision(passenger, passenger.getDimensions(Pose.STANDING).makeBoundingBox(before)) ? before : position();
    }

    /** What it chews on doesn't steer it. */
    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    private void tickDart(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(PaleAdderModule.HISS, 1.2F, 0.8F);
        } else if (tick == DART.windUp()) {
            playSound(PaleAdderModule.SLITHER, 1.2F, 1);
        }
        if (!DART.isActive(tick)) {
            return;
        }
        if (horizontalCollision && tick > DART.windUp() + 1 || isEdgeAhead(DART_SPEED, 1, DEEPEST_DROP)) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            endEarly();
            return;
        }
        dash(DART_SPEED);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(DART.reach(), 0.2, DART.reach()))) {
            strike(victim, DART);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == STRIKE) {
            hasBitten = true;
            playSound(PaleAdderModule.BITE, 1, 1);
        } else if (attack == SWALLOW) {
            takeIntoMouth(victim);
        }
    }

    /** Nobody can catch it: all it has to give is its curse. */
    @Override
    public boolean holdsPower() {
        return false;
    }
}

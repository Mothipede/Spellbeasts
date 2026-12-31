package dev.spellbeasts.beast.icebear;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.GroundRing;
import dev.spellbeasts.beast.IceShards;
import dev.spellbeasts.util.ModSounds;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A polar bear whose coat of ice takes the force out of every blow. Any fire melts the coat: then it is open, and easier to hurt
 * until the ice has grown again. A rare one also throws its ice, and has none for a moment. It fights like the boss Slow Winter, whose shape it has, but needs no arena and no hot weapon.
 */
public final class IceBear extends BeastEntity {
    static final Attack PAW = new Attack("paw", 16, 4, 4, 3.5F, 10);
    /** Always follows the first one, and throws whoever it hits. */
    static final Attack OTHER_PAW = new Attack("other_paw", 14, 4, 18, 3.5F, 12);
    static final Attack SLIDE = new Attack("slide", 22, 20, 20, 15, 15);
    static final Attack BREATH = new Attack("breath", 24, 40, 18, 8, 4);
    // Only the rare one has these.
    /** Out of a slide that has ended at a wall. */
    static final Attack REBOUND = new Attack("rebound", 14, 20, 20, 15, 15);
    static final Attack SLAM = new Attack("slam", 20, 18, 20, 10, 13);
    static final Attack SHAKE = new Attack("shake", 18, 46, 10, 14, 8);

    static final SoundEvent AMBIENT = sound("ambient");
    static final SoundEvent HURT = sound("hurt");
    static final SoundEvent DEATH = sound("death");
    private static final SoundEvent ROAR = sound("roar");
    private static final SoundEvent SWING = sound("swing");
    private static final SoundEvent SLIDING = sound("slide");
    private static final SoundEvent CRASH = sound("crash");
    private static final SoundEvent INHALE = sound("inhale");
    private static final SoundEvent COLD_BREATH = sound("breath");
    private static final SoundEvent SHARDS = sound("shards");
    private static final SoundEvent COAT_MELTS = sound("coat_melts");
    private static final SoundEvent COAT_GROWS = sound("coat_grows");

    /** Whether its coat of ice is gone. Clients hide the plates. */
    private static final EntityDataAccessor<Boolean> DATA_BARE = SynchedEntityData.defineId(IceBear.class, EntityDataSerializers.BOOLEAN);

    // Coat
    /** So much of a blow gets through the ice. */
    private static final float WITH_COAT = 0.6F;
    private static final int OPEN = 50;
    /** From melting until the ice is back. */
    private static final int BARE = 220;

    private static final int REST = 30;
    private static final int RARE_REST = 20;

    // Paws
    private static final float PAW_DEGREES = 120;
    /** It comes along with each blow, so stepping back isn't enough. */
    private static final double PAW_STEP = 0.4;
    private static final double PAW_THROW = 0.9;

    // Slide
    private static final double SLIDE_SPEED = SLIDE.reach() / SLIDE.active();
    private static final double SLIDE_HALF_WIDTH = 1.2;
    private static final double SLIDE_THROW = 1.2;
    /** Any closer, there is no time to step out of the way. */
    private static final double CLOSEST_SLIDE = 3.5;
    /** Less than this in a tick means that something solid is in the way. */
    private static final double STUCK = 0.2;
    /** It slides down this far, and stops at anything deeper. */
    private static final int DEEPEST_DROP = 3;

    // Breath
    private static final float BREATH_DEGREES = 40;
    /** How far its head turns while it breathes, in degrees a tick. Whoever runs round it close by is faster. */
    private static final float BREATH_TURN = 2;
    /** The same while it breathes in. */
    private static final float BREATH_AIM = 2;
    private static final int BREATH_EVERY = 10;
    /** Its body comes after its head this much slower. Further than the neck bends, in degrees, it has to come along. */
    private static final float BODY_LAGS = 1;
    private static final float NECK = 50;
    /** It stops breathing at whoever gets further round it than this. */
    private static final float LOST = 90;
    /** Three breaths freeze someone, as if they stood in powder snow. */
    private static final int CHILL = 60;

    private final GroundRing ring = new GroundRing(this, SLAM);
    private final IceShards shards = new IceShards(this, SHAKE, this::startFan);
    /** Ticks until its coat grows again. */
    private int bareTicks;
    private Vec3 slidFrom = Vec3.ZERO;
    /** How far its head is turned away from its body while it breathes, and where it looked a tick ago. */
    private float headTurn;
    private float lookedAt;

    public IceBear(EntityType<? extends IceBear> type, Level level) {
        super(type, level);
    }

    private static SoundEvent sound(String name) {
        return ModSounds.register("beast.ice_bear." + name);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BARE, false);
    }

    // The coat of ice

    /** Whether its coat has melted. Works on both sides. */
    public boolean isBare() {
        return entityData.get(DATA_BARE);
    }

    @Override
    protected float damageTaken(DamageSource source, float amount) {
        return super.damageTaken(source, isBare() || hasThrownItsIce() ? amount : amount * WITH_COAT);
    }

    /** Whether it has shaken off all its ice and new ice hasn't grown yet. The animation shows it. */
    private boolean hasThrownItsIce() {
        return currentAttack() == SHAKE && attackTicks() >= SHAKE.windUp() + IceShards.LAST_FAN;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean isHurt = super.hurtServer(level, source, damage);
        if (isHurt && (source.is(DamageTypeTags.IS_FIRE) || isBlowWithTorch(source))) {
            melt(level);
        }
        return isHurt;
    }

    /** A torch sets nothing alight in the game, but it is the first thing that anyone would try. */
    private static boolean isBlowWithTorch(DamageSource source) {
        ItemStack weapon = source.isDirect() ? source.getWeaponItem() : null;
        return weapon != null && (weapon.is(Items.TORCH) || weapon.is(Items.SOUL_TORCH) || weapon.is(Items.COPPER_TORCH));
    }

    private void melt(ServerLevel level) {
        if (isBare() || !isAlive()) {
            return;
        }
        entityData.set(DATA_BARE, true);
        bareTicks = BARE;
        playSound(COAT_MELTS, 1.5F, 1);
        level.sendParticles(IceShards.ICE, getX(), getY(0.7), getZ(), 60, 0.8, 0.5, 0.8, 0.1);
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY(0.7), getZ(), 30, 0.8, 0.5, 0.8, 0.05);
        if (!isHelper()) {
            open(OPEN);
        }
    }

    private void tickCoat(ServerLevel level) {
        if (isOnFire()) {
            // An arrow or a blade that burns does its own damage first, and the fire only hurts a second later.
            melt(level);
        }
        // It can't freeze over while it burns.
        if (isBare() && --bareTicks <= 0 && !isOnFire()) {
            entityData.set(DATA_BARE, false);
            playSound(COAT_GROWS, 1.5F, 1);
            level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY(0.6), getZ(), 60, 1, 0.8, 1, 0.05);
        }
    }

    @Override
    public boolean canFreeze() {
        return false;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel level) {
            if (isAlive()) {
                tickCoat(level);
            }
        } else {
            ring.show();
        }
    }

    // Choosing

    /**
     * It hits with its paws, and slides at whoever gives it the room. Its breath is for those near enough to get round it. A rare
     * one slams the ice when somebody won't leave it alone, and shakes its ice off at those who keep away.
     */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        boolean canSlide = distance >= CLOSEST_SLIDE && distance < SLIDE.reach() - 1 && Math.abs(target.getY() - getY()) < DEEPEST_DROP;
        boolean hasSlid = lastAttack() == SLIDE || lastAttack() == REBOUND;
        return choose()
                .add(distance < PAW.reach() + 1, PAW, lastAttack() == OTHER_PAW ? 1 : 4)
                .add(canSlide, SLIDE, hasSlid ? 1 : 6)
                .add(distance < BREATH.reach() - 2, BREATH, isCrowded() ? 5 : 3)
                .add(isRare() && distance < SLAM.reach() - 1, SLAM, isCrowded() ? 8 : 3)
                .add(isRare() && distance < SHAKE.reach() - 2, SHAKE, isKeptAway() || distance > 6 ? 5 : 2)
                .pick();
    }

    @Override
    protected int restAfter(Attack attack) {
        return isRare() ? RARE_REST : REST;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == SLIDE || attack == REBOUND ? AIM_LOCK + distance / SLIDE_SPEED : 0;
    }

    /** With its chest full of cold it turns slowly, so that one can get round it before the frost comes. */
    @Override
    protected float turnSpeed() {
        return currentAttack() == BREATH ? BREATH_AIM : super.turnSpeed();
    }

    // Attacking

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == PAW || attack == OTHER_PAW) {
            tickPaw(attack, tick);
        } else if (attack == SLIDE || attack == REBOUND) {
            tickSlide(level, attack, tick);
        } else if (attack == BREATH) {
            tickBreath(level, tick);
        } else if (attack == SLAM) {
            tickSlam(level, tick);
        } else if (attack == SHAKE) {
            tickShake(level, tick);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == SLIDE || attack == REBOUND) {
            toss(victim, aim(), SLIDE_THROW);
        } else if (attack == OTHER_PAW) {
            toss(victim, victim.position().subtract(position()), PAW_THROW);
        } else if (attack == BREATH && victim.canFreeze()) {
            // Leather keeps the cold out, as in powder snow.
            victim.setTicksFrozen(Math.min(victim.getTicksRequiredToFreeze() + CHILL, victim.getTicksFrozen() + CHILL));
        }
    }

    private void tickPaw(Attack paw, int tick) {
        if (paw == PAW && tick == 0) {
            playSound(AMBIENT, 1, getVoicePitch());
        } else if (tick == paw.windUp()) {
            playSound(SWING, 1, 1);
        }
        if (paw.isActive(tick)) {
            if (!isEdgeAhead(SLIDE_SPEED, 0, DEEPEST_DROP)) {
                dash(PAW_STEP);
            }
            strikeInFront(paw, PAW_DEGREES);
        } else if (paw == PAW && tick == PAW.length() - 1) {
            startAttack(OTHER_PAW);
        }
    }

    // Slide

    private void tickSlide(ServerLevel level, Attack slide, int tick) {
        int slid = tick - slide.windUp();
        if (slid < 0) {
            if (tick == 0) {
                playSound(ROAR, 1.5F, getVoicePitch());
            }
            if (tick % 3 == 0) {
                showLane(level, slide);
            }
        } else if (slide.isActive(tick)) {
            if (slid == 0) {
                playSound(SLIDING, 1.5F, 1);
            } else if (horizontalCollision && position().subtract(slidFrom).horizontalDistance() < STUCK) {
                hitWall(slide);
                return;
            }
            if (isEdgeAhead(SLIDE_SPEED, 0, DEEPEST_DROP)) {
                stopSliding();
                endEarly();
                return;
            }
            slidFrom = position();
            dash(isInWater() ? SLIDE_SPEED / 2 : SLIDE_SPEED);
            strikeAround(position(), SLIDE_HALF_WIDTH, slide);
            level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 0.2, getZ(), 8, 0.7, 0.1, 0.7, 0.05);
        } else if (isEdgeAhead(SLIDE_SPEED, 0, DEEPEST_DROP)) {
            // On ice it goes on by itself.
            stopSliding();
        }
    }

    private void stopSliding() {
        setDeltaMovement(0, getDeltaMovement().y, 0);
    }

    private void hitWall(Attack slide) {
        playSound(CRASH, 1.5F, 1);
        stopSliding();
        if (slide == SLIDE && isRare() && getTarget() != null) {
            startAttack(REBOUND);
        } else {
            endEarly();
        }
    }

    /** Frost along both edges of the way it is about to slide, up to the next wall. */
    private void showLane(ServerLevel level, Attack slide) {
        Vec3 from = position().add(0, 1.2, 0);
        double length = level.clip(new ClipContext(from, from.add(aim().scale(slide.reach())), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this)).getLocation().distanceTo(from);
        Vec3 aside = aim().yRot(Mth.HALF_PI).scale(SLIDE_HALF_WIDTH);
        for (double along = 1; along < length; along++) {
            Vec3 middle = position().add(aim().scale(along));
            for (int side = -1; side <= 1; side += 2) {
                WarningParticles.send(level, IceShards.FROST, middle.x + side * aside.x, getY() + 0.15, middle.z + side * aside.z, 1, 0.05, 0, 0.05, 0);
            }
        }
    }

    // Breath

    /** In its breath the aim is where its head looks, and the body follows. */
    @Override
    protected float facing(Attack attack) {
        return attack == BREATH ? -headTurn : 0;
    }

    private void tickBreath(ServerLevel level, int tick) {
        Vec3 way = aim();
        float looks = (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
        float turned = tick == 0 ? 0 : Mth.degreesDifference(lookedAt, looks);
        lookedAt = looks;
        headTurn = Math.clamp(turned + (Math.abs(headTurn) < BODY_LAGS ? 0 : headTurn - Math.signum(headTurn) * BODY_LAGS), -NECK, NECK);
        setYHeadRot(looks);
        LivingEntity target = getTarget();
        if (BREATH.isActive(tick) && (target == null || distanceTo(target) > BREATH.reach() + 2
                || way.dot(target.position().subtract(position()).multiply(1, 0, 1).normalize()) < Math.cos(Math.toRadians(LOST)))) {
            endEarly();
            return;
        }
        // From where its neck begins to the tip of its snout.
        Vec3 mouth = position().add(Vec3.directionFromRotation(0, getYRot()).scale(0.7)).add(way.scale(1.6)).add(0, 1.1, 0);
        if (tick == 0) {
            playSound(INHALE, 1.5F, 1);
        } else if (tick < BREATH.windUp()) {
            WarningParticles.send(level, ParticleTypes.SNOWFLAKE, mouth.x, mouth.y, mouth.z, 2, 0.4, 0.4, 0.4, 0);
        }
        if (!BREATH.isActive(tick)) {
            return;
        }
        turnAim(target.position(), BREATH_TURN);
        if ((tick - BREATH.windUp()) % BREATH_EVERY == 0) {
            playSound(COLD_BREATH, 1.5F, 1);
            nextStrike();
            strikeToward(way, BREATH, BREATH_DEGREES);
        }
        for (int i = 0; i < 8; i++) {
            // Without a count the three offsets are a direction.
            Vec3 flake = way.yRot((random.nextFloat() - 0.5F) * Mth.DEG_TO_RAD * BREATH_DEGREES).add(0, -0.1, 0);
            WarningParticles.send(level, ParticleTypes.SNOWFLAKE, mouth.x, mouth.y, mouth.z, 0, flake.x, flake.y, flake.z, 0.5);
        }
    }

    // What only the rare one does

    private void tickSlam(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(ROAR, 1.5F, getVoicePitch());
        } else if (tick == SLAM.windUp()) {
            playSound(CRASH, 2, 0.8F);
            Vec3 paws = position().add(aim().scale(1.3));
            level.sendParticles(IceShards.ICE, paws.x, paws.y + 0.2, paws.z, 40, 0.8, 0.1, 0.8, 0.1);
        }
        ring.tick(level, tick);
    }

    private void tickShake(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(COAT_GROWS, 1.5F, 0.8F);
        }
        shards.tick(level, tick);
    }

    private void startFan(ServerLevel level, int fan) {
        playSound(SHARDS, 1.5F, 1 + 0.1F * fan);
        // The ice that breaks off its rump, then its shoulders, and at last all over, as in the animation.
        Vec3 breaks = position().add(aim().scale(fan * 0.6 - 0.8));
        level.sendParticles(IceShards.ICE, breaks.x, getY(1), breaks.z, 40, 0.5, 0.4, 0.5, 0.2);
    }
}

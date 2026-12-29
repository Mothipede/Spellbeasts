package dev.spellbeasts.beast.icebear;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.GroundRing;
import dev.spellbeasts.util.ModSounds;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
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

    private static final SoundEvent AMBIENT = sound("ambient");
    private static final SoundEvent HURT = sound("hurt");
    private static final SoundEvent DEATH = sound("death");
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
    /** How far it turns while it breathes, in degrees a tick. Whoever runs round it close by is faster. */
    private static final float BREATH_TURN = 1.5F;
    /** The same while it breathes in. */
    private static final float BREATH_AIM = 2;
    private static final int BREATH_EVERY = 10;
    /** Three breaths freeze someone, as if they stood in powder snow. */
    private static final int CHILL = 60;

    // Shards
    private static final int FANS = 3;
    private static final int FAN_EVERY = 10;
    private static final int SHARDS_IN_FAN = 11;
    private static final float BETWEEN_SHARDS = 16.5F;
    private static final double SHARD_SPEED = 0.6;
    /** They fly this high over the ground. */
    private static final double SHARD_HEIGHT = 1;

    private static final ParticleOptions FROST = new DustParticleOptions(0xEAF9FE, 1.6F);
    private static final ParticleOptions ICE = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());

    /** One piece of ice in the air. */
    private record Shard(Vec3 from, Vec3 way, int thrownAt) {
        private Vec3 at(int tick) {
            return from.add(way.scale(SHARD_SPEED * (tick - thrownAt)));
        }
    }

    private final GroundRing ring = new GroundRing(this, SLAM);
    private final List<Shard> shards = new ArrayList<>();
    /** Ticks until its coat grows again. */
    private int bareTicks;
    private Vec3 slidFrom = Vec3.ZERO;
    private @Nullable Attack lastAttack;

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
        return currentAttack() == SHAKE && attackTicks() >= SHAKE.windUp() + (FANS - 1) * FAN_EVERY;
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
        level.sendParticles(ICE, getX(), getY(0.7), getZ(), 60, 0.8, 0.5, 0.8, 0.1);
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

    /** Never the same twice in a row, except for its paws. */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        List<Attack> options = new ArrayList<>();
        if (distance < PAW.reach() + 1) {
            options.add(PAW);
        }
        if (distance >= CLOSEST_SLIDE && distance < SLIDE.reach() - 1 && Math.abs(target.getY() - getY()) < DEEPEST_DROP) {
            // Twice, because it is what this bear is about.
            options.add(SLIDE);
            options.add(SLIDE);
        }
        if (distance < BREATH.reach() - 2) {
            // Further out nobody could get round it in time.
            options.add(BREATH);
        }
        if (isRare() && distance < SLAM.reach() - 1) {
            options.add(SLAM);
        }
        if (isRare() && distance < SHAKE.reach() - 2) {
            options.add(SHAKE);
        }
        options.removeIf(option -> option == lastAttack && option != PAW);
        return options.isEmpty() ? null : options.get(random.nextInt(options.size()));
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
        lastAttack = attack == REBOUND ? SLIDE : attack;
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
            if (!isDropAhead()) {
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
            if (isDropAhead()) {
                stopSliding();
                endEarly();
                return;
            }
            slidFrom = position();
            dash(isInWater() ? SLIDE_SPEED / 2 : SLIDE_SPEED);
            strikeAround(position(), SLIDE_HALF_WIDTH, slide);
            level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 0.2, getZ(), 8, 0.7, 0.1, 0.7, 0.05);
        } else if (isDropAhead()) {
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
                WarningParticles.send(level, FROST, middle.x + side * aside.x, getY() + 0.15, middle.z + side * aside.z, 1, 0.05, 0, 0.05, 0);
            }
        }
    }

    /** Whether the ground ends just in front of it, with a deep drop or lava behind the edge. */
    private boolean isDropAhead() {
        BlockPos.MutableBlockPos pos = BlockPos.containing(position().add(aim().scale(getBbWidth() / 2 + SLIDE_SPEED))).mutable();
        for (int down = 0; down <= DEEPEST_DROP + 1; down++) {
            BlockState state = level().getBlockState(pos);
            if (state.getFluidState().is(FluidTags.LAVA)) {
                return true;
            }
            if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level(), pos).isEmpty()) {
                return false;
            }
            pos.move(Direction.DOWN);
        }
        return true;
    }

    // Breath

    private void tickBreath(ServerLevel level, int tick) {
        Vec3 mouth = position().add(aim().scale(1.6)).add(0, 1.2, 0);
        if (tick == 0) {
            playSound(INHALE, 1.5F, 1);
        } else if (tick < BREATH.windUp()) {
            WarningParticles.send(level, ParticleTypes.SNOWFLAKE, mouth.x, mouth.y, mouth.z, 2, 0.4, 0.4, 0.4, 0);
        }
        if (!BREATH.isActive(tick)) {
            return;
        }
        if (getTarget() != null) {
            turnAim(getTarget().position(), BREATH_TURN);
        }
        if ((tick - BREATH.windUp()) % BREATH_EVERY == 0) {
            playSound(COLD_BREATH, 1.5F, 1);
            nextStrike();
            strikeInFront(BREATH, BREATH_DEGREES);
        }
        for (int i = 0; i < 8; i++) {
            // Without a count the three offsets are a direction.
            Vec3 way = aim().yRot((random.nextFloat() - 0.5F) * Mth.DEG_TO_RAD * BREATH_DEGREES).add(0, -0.1, 0);
            WarningParticles.send(level, ParticleTypes.SNOWFLAKE, mouth.x, mouth.y, mouth.z, 0, way.x, way.y, way.z, 0.5);
        }
    }

    // What only the rare one does

    private void tickSlam(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(ROAR, 1.5F, getVoicePitch());
        } else if (tick == SLAM.windUp()) {
            playSound(CRASH, 2, 0.8F);
            Vec3 paws = position().add(aim().scale(1.3));
            level.sendParticles(ICE, paws.x, paws.y + 0.2, paws.z, 40, 0.8, 0.1, 0.8, 0.1);
        }
        ring.tick(level, tick);
    }

    private void tickShake(ServerLevel level, int tick) {
        if (tick == 0) {
            shards.clear();
            playSound(COAT_GROWS, 1.5F, 0.8F);
        }
        int since = tick - SHAKE.windUp();
        if (since >= 0 && since % FAN_EVERY == 0 && since / FAN_EVERY < FANS) {
            throwFan(level, tick, since / FAN_EVERY);
        }
        if (shards.isEmpty()) {
            return;
        }
        List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SHAKE.reach() + 1), this::mayStrike);
        shards.removeIf(shard -> {
            Vec3 before = shard.at(tick);
            Vec3 now = shard.at(tick + 1);
            if (now.distanceTo(shard.from) > SHAKE.reach() || hits(level, before, now, victims)) {
                return true;
            }
            WarningParticles.send(level, FROST, now.x, now.y, now.z, 2, 0.05, 0.05, 0.05, 0);
            level.sendParticles(ICE, now.x, now.y, now.z, 1, 0, 0, 0, 0);
            return false;
        });
    }

    /** Every second fan is turned by half a gap, so that it flies through the gaps of the one before. */
    private void throwFan(ServerLevel level, int tick, int fan) {
        playSound(SHARDS, 1.5F, 1 + 0.1F * fan);
        // The ice that breaks off its rump, then its shoulders, and at last all over, as in the animation.
        Vec3 breaks = position().add(aim().scale(fan * 0.6 - 0.8));
        level.sendParticles(ICE, breaks.x, getY(1), breaks.z, 40, 0.5, 0.4, 0.5, 0.2);
        // The next fan can hurt someone again who was hit by the last.
        nextStrike();
        double middle = (SHARDS_IN_FAN - 1) / 2.0 + (fan % 2 == 0 ? 0 : 0.5);
        for (int i = 0; i < SHARDS_IN_FAN; i++) {
            Vec3 way = aim().yRot((float) (i - middle) * BETWEEN_SHARDS * Mth.DEG_TO_RAD);
            shards.add(new Shard(position().add(0, SHARD_HEIGHT, 0), way, tick));
        }
    }

    /** Whether a shard ends on this part of its way, at a wall or at somebody. */
    private boolean hits(ServerLevel level, Vec3 from, Vec3 to, List<LivingEntity> victims) {
        if (level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) {
            return true;
        }
        for (LivingEntity victim : victims) {
            AABB body = victim.getBoundingBox().inflate(0.15);
            if (body.contains(from) || body.clip(from, to).isPresent()) {
                strike(victim, SHAKE);
                return true;
            }
        }
        return false;
    }

    // Sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return DEATH;
    }
}

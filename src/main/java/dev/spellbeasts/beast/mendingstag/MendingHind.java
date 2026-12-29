package dev.spellbeasts.beast.mendingstag;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Fighter;
import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.BinaryAnimator;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Belongs to a {@link MendingStag} and heals it while she stands near. She isn't a beast: she holds no power, drops nothing
 * and can't die, only kneel for a while. Without her stag she leaves.
 */
public final class MendingHind extends PathfinderMob implements GrazeGoal.Grazer {
    static final int HEAL_INTERVAL = 20;
    private static final double HEAL_RANGE = 14;
    /** The part of the stag's health that one hind gives back in a second. */
    private static final float HEAL_PART = 0.015F;
    /** Her health and size, compared to her stag's. */
    private static final double HEALTH_PART = 0.24;
    private static final double SIZE_PART = 0.8;
    /** As long as the animation. */
    private static final int KNEEL_TICKS = 100;
    private static final int SCATTER_TICKS = 160;
    private static final int LEAVE_AFTER = 100;

    /** The entity id of the stag she is healing right now, or 0. Clients draw the line to it. */
    private static final EntityDataAccessor<Integer> DATA_HEALED =
            SynchedEntityData.defineId(MendingHind.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_KNEELING =
            SynchedEntityData.defineId(MendingHind.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_GRAZING =
            SynchedEntityData.defineId(MendingHind.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ASLEEP =
            SynchedEntityData.defineId(MendingHind.class, EntityDataSerializers.BOOLEAN);

    /** Client: how far her head has gone down to the grass. */
    public final BinaryAnimator grazing = new BinaryAnimator(GrazeGoal.HEAD_DOWN_TICKS);
    /** Client: how far she has lain down to sleep. */
    public final BinaryAnimator sleeping = new BinaryAnimator(GrazeGoal.HEAD_DOWN_TICKS);
    /** Client: how long she has been kneeling. */
    public final AnimationState kneeling = new AnimationState();

    private @Nullable EntityReference<MendingStag> stag;
    private int kneelTicks;
    private int scatterTicks;
    private Vec3 scatterSource = Vec3.ZERO;
    private int ticksWithoutStag;

    public MendingHind(EntityType<? extends MendingHind> type, Level level) {
        super(type, level);
    }

    static AttributeSupplier.Builder createAttributes() {
        // Health and size are set in join.
        return Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, Fighter.walkingSpeed(MendingStagModule.SPEED))
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_HEALED, 0);
        builder.define(DATA_KNEELING, false);
        builder.define(DATA_GRAZING, false);
        builder.define(DATA_ASLEEP, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new ScatterGoal());
        goalSelector.addGoal(2, new HerdGoal());
        goalSelector.addGoal(5, new GrazeGoal<>(this));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, GrazeGoal.SHY_RANGE, 0.3F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    // Her stag

    /** Makes her one of this stag's hinds, as strong as fits its level. */
    public void join(MendingStag newStag) {
        stag = EntityReference.of(newStag);
        getAttribute(Attributes.SCALE).setBaseValue(newStag.getScale() * SIZE_PART);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(newStag.getMaxHealth() * HEALTH_PART);
        setHealth(getMaxHealth());
    }

    /** Null while it isn't loaded, and for good when it is dead. */
    @Nullable MendingStag stag() {
        MendingStag found = EntityReference.get(stag, level(), MendingStag.class);
        return found != null && found.isAlive() && found.level() == level() ? found : null;
    }

    /** Whether she is on her feet and not running away. */
    boolean canHeal() {
        return kneelTicks == 0 && scatterTicks == 0;
    }

    private void healStag() {
        MendingStag father = stag();
        boolean isNear = father != null && canHeal() && distanceTo(father) < HEAL_RANGE;
        boolean heals = isNear && father.getHealth() < father.getMaxHealth();
        if (isNear) {
            father.guard();
        }
        if (heals) {
            father.heal(father.getMaxHealth() * HEAL_PART);
        }
        entityData.set(DATA_HEALED, heals ? father.getId() : 0);
    }

    /** Client: the stag she is healing right now, or null. */
    public @Nullable MendingStag healedStag() {
        return level().getEntity(entityData.get(DATA_HEALED)) instanceof MendingStag father ? father : null;
    }

    /** She lies down beside her sleeping stag, and gets up with it. */
    private void sleepWithStag() {
        MendingStag father = stag();
        boolean sleeps = father != null && father.isAsleep() && distanceTo(father) < HerdGoal.TOO_FAR && canHeal() && onGround();
        if (sleeps) {
            getNavigation().stop();
            entityData.set(DATA_GRAZING, false);
        }
        entityData.set(DATA_ASLEEP, sleeps);
    }

    /** Runs away from this point. She doesn't heal until she has calmed down. */
    void scatter(Vec3 source) {
        scatterTicks = SCATTER_TICKS;
        scatterSource = source;
        entityData.set(DATA_HEALED, 0);
        getNavigation().stop();
    }

    // Never dying

    @Override
    public void die(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // The void or /kill, which mean it.
            discard();
            return;
        }
        setHealth(1);
        clearFire();
        kneelTicks = KNEEL_TICKS;
        entityData.set(DATA_KNEELING, true);
        entityData.set(DATA_HEALED, 0);
        entityData.set(DATA_GRAZING, false);
        getNavigation().stop();
    }

    private void tickKneeling() {
        if (kneelTicks > 0 && --kneelTicks == 0) {
            setHealth(getMaxHealth());
            entityData.set(DATA_KNEELING, false);
        }
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || kneelTicks > 0 || entityData.get(DATA_ASLEEP);
    }

    /** Nothing more can happen to her while she kneels, and her own stag never hits her. */
    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return super.isInvulnerableTo(level, source) || source.getEntity() instanceof BeastEntity
                || kneelTicks > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    /** Whoever hurts her has the stag to deal with. */
    @Override
    public void setLastHurtByMob(@Nullable LivingEntity attacker) {
        super.setLastHurtByMob(attacker);
        MendingStag father = attacker == null ? null : stag();
        if (father != null) {
            father.setLastHurtByMob(attacker);
        }
    }

    /** She goes with her stag and never by herself. */
    @Override
    public void checkDespawn() {
        if (stag() != null) {
            ticksWithoutStag = 0;
            return;
        }
        ticksWithoutStag++;
        if (ticksWithoutStag == 20) {
            // Not at once: after loading a chunk the stag may come a moment later than she does.
            scatter(position());
        } else if (ticksWithoutStag > LEAVE_AFTER && level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.POOF, getX(), getY(0.5), getZ(), 10, 0.3, 0.3, 0.3, 0.02);
            discard();
        }
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    /** Boats and minecarts would be a cage. */
    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    // Every tick

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) {
            grazing.tick(entityData.get(DATA_GRAZING));
            sleeping.tick(entityData.get(DATA_ASLEEP));
            return;
        }
        tickKneeling();
        if (scatterTicks > 0) {
            scatterTicks--;
        }
        if (tickCount % 5 == 0) {
            sleepWithStag();
        }
        if (tickCount % HEAL_INTERVAL == 0) {
            healStag();
        }
    }

    @Override
    public void setGrazing(boolean isGrazing) {
        entityData.set(DATA_GRAZING, isGrazing);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_KNEELING.equals(accessor)) {
            kneeling.animateWhen(entityData.get(DATA_KNEELING), tickCount);
        }
    }

    /** Runs from a horn or bell. */
    private final class ScatterGoal extends Goal {
        private ScatterGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return scatterTicks > 0;
        }

        @Override
        public void tick() {
            if (getNavigation().isDone()) {
                Vec3 away = DefaultRandomPos.getPosAway(MendingHind.this, 16, 7, scatterSource);
                if (away != null) {
                    getNavigation().moveTo(away.x, away.y, away.z, 1.1);
                }
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }

    /** Keeps up with the stag. In a fight she stays behind its back, so that you have to get past it to reach her. */
    private final class HerdGoal extends Goal {
        private static final double SHELTER = 6;
        private static final double TOO_FAR = 8;
        private static final double NEAR_ENOUGH = 4;

        private HerdGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            MendingStag father = stag();
            return father != null && (father.getTarget() != null || distanceTo(father) > TOO_FAR);
        }

        @Override
        public boolean canContinueToUse() {
            MendingStag father = stag();
            return father != null && (father.getTarget() != null || distanceTo(father) > NEAR_ENOUGH);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            MendingStag father = stag();
            if (father == null) {
                return;
            }
            getLookControl().setLookAt(father);
            if (tickCount % 10 != 0) {
                return;
            }
            LivingEntity enemy = father.getTarget();
            if (enemy == null) {
                getNavigation().moveTo(father, distanceTo(father) > 16 ? 1 : 0.7);
            } else if (father.isRunningTo(MendingHind.this)) {
                getNavigation().stop();
            } else {
                // Left, middle and right, so that they rarely stand in each other's way.
                float side = (getId() % 3 - 1) * 0.8F;
                Vec3 behind = father.position().subtract(enemy.position()).multiply(1, 0, 1).normalize().yRot(side);
                Vec3 place = father.position().add(behind.scale(SHELTER));
                if (distanceToSqr(place) > 4) {
                    getNavigation().moveTo(place.x, place.y, place.z, 1);
                }
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }

    // Sounds. The stag's, but higher.

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 1.25F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return MendingStagModule.BREATHE;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 300;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return MendingStagModule.HURT;
    }

    /** Played when she goes down on her knees. */
    @Override
    protected SoundEvent getDeathSound() {
        return MendingStagModule.KNEEL;
    }

    // Saving

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        EntityReference.store(stag, output, "Stag");
        output.putInt("Kneeling", kneelTicks);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        stag = EntityReference.read(input, "Stag");
        kneelTicks = input.getIntOr("Kneeling", 0);
        entityData.set(DATA_KNEELING, kneelTicks > 0);
    }
}
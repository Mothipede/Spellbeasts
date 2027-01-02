package dev.spellbeasts.beast.lavalizard;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A lump of molten rock that a Slagmaw spits. It bursts where it comes down, and the ground burns there for a while. A column of
 * basalt from the back of a rare one flies in the same way, but it is only there to be seen: the eruption itself knows where
 * and when it hurts.
 */
public final class MoltenGlob extends ThrowableProjectile implements ItemSupplier {
    private static final double GRAVITY = 0.06;
    /** About how far it gets in a tick, along the ground. */
    private static final double SPEED = 0.85;
    /** Even from close by it can be seen coming, and there is time to step aside. */
    private static final int SHORTEST_FLIGHT = 12;
    /** One that has found no ground by then has fallen into a chasm. */
    private static final int LONGEST_FLIGHT = 100;

    private static final EntityDataAccessor<Boolean> DATA_COLUMN = SynchedEntityData.defineId(MoltenGlob.class, EntityDataSerializers.BOOLEAN);
    private int flightEnds = LONGEST_FLIGHT;

    public MoltenGlob(EntityType<? extends MoltenGlob> type, Level level) {
        super(type, level);
    }

    /** Spits one from this mouth so that it comes down at this place. */
    static void spit(ServerLevel level, LavaLizard lizard, Vec3 mouth, Vec3 at) {
        launch(level, lizard, mouth, at, flightTicks(at.subtract(mouth).horizontalDistance()), false);
    }

    /** Shoots a column up from its back that comes down at this place after so many ticks. */
    static void throwColumn(ServerLevel level, LavaLizard lizard, Vec3 back, Vec3 at, int ticks) {
        launch(level, lizard, back, at, ticks, true);
    }

    private static void launch(ServerLevel level, LavaLizard lizard, Vec3 from, Vec3 at, int ticks, boolean column) {
        MoltenGlob glob = new MoltenGlob(LavaLizardModule.GLOB, level);
        glob.setOwner(lizard);
        glob.setPos(from);
        glob.entityData.set(DATA_COLUMN, column);
        if (column) {
            glob.flightEnds = ticks;
        }
        Vec3 way = at.subtract(from);
        // Gravity acts before every step, so after so many ticks it has fallen this far.
        double fallen = GRAVITY * ticks * (ticks + 1) / 2;
        glob.setDeltaMovement(way.add(0, fallen, 0).scale(1.0 / ticks));
        level.addFreshEntity(glob);
    }

    /** How long it is in the air on its way to a place this far off. */
    static int flightTicks(double distance) {
        return Math.max(SHORTEST_FLIGHT, Mth.ceil(distance / SPEED));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            level().addParticle(ParticleTypes.FLAME, getX(), getY(0.5), getZ(), 0, 0, 0);
            level().addParticle(ParticleTypes.SMOKE, getX(), getY(0.5), getZ(), 0, 0.02, 0);
        } else if (tickCount > flightEnds) {
            discard();
        }
    }

    @Override
    protected double getDefaultGravity() {
        return GRAVITY;
    }

    @Override
    protected float getAirDrag() {
        return 1;
    }

    /** Flies past everyone the lizard may not hurt, such as other beasts and somebody's pet. */
    @Override
    protected boolean canHitEntity(Entity entity) {
        return !entityData.get(DATA_COLUMN) && super.canHitEntity(entity) && getOwner() instanceof LavaLizard lizard && entity instanceof LivingEntity victim
                && lizard.canScorch(victim);
    }

    @Override
    protected void onHit(HitResult hit) {
        if (entityData.get(DATA_COLUMN)) {
            return;
        }
        super.onHit(hit);
        if (level() instanceof ServerLevel level) {
            if (getOwner() instanceof LavaLizard lizard && lizard.isAlive()) {
                lizard.onGlobBurst(level, hit.getLocation());
            }
            discard();
        }
    }

    /** What it is drawn as. */
    @Override
    public ItemStack getItem() {
        return new ItemStack(entityData.get(DATA_COLUMN) ? Items.BASALT : Items.MAGMA_BLOCK);
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_COLUMN, false);
    }
}

package dev.spellbeasts.beast.lavalizard;

import net.minecraft.core.particles.ParticleTypes;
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

/** A lump of molten rock that a Slagmaw spits. It bursts where it comes down, and the ground burns there for a while. */
public final class MoltenGlob extends ThrowableProjectile implements ItemSupplier {
    private static final double GRAVITY = 0.06;
    /** About how far it gets in a tick, along the ground. */
    private static final double SPEED = 0.85;
    /** Even from close by it can be seen coming, and there is time to step aside. */
    private static final int SHORTEST_FLIGHT = 12;
    /** One that has found no ground by then has fallen into a chasm. */
    private static final int LONGEST_FLIGHT = 100;

    public MoltenGlob(EntityType<? extends MoltenGlob> type, Level level) {
        super(type, level);
    }

    /** Spits one from this mouth so that it comes down at this place. */
    static void spit(ServerLevel level, LavaLizard lizard, Vec3 mouth, Vec3 at) {
        MoltenGlob glob = new MoltenGlob(LavaLizardModule.GLOB, level);
        glob.setOwner(lizard);
        glob.setPos(mouth);
        Vec3 way = at.subtract(mouth);
        int ticks = flightTicks(way.horizontalDistance());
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
        } else if (tickCount > LONGEST_FLIGHT) {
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
        return super.canHitEntity(entity) && getOwner() instanceof LavaLizard lizard && entity instanceof LivingEntity victim
                && lizard.canScorch(victim);
    }

    @Override
    protected void onHit(HitResult hit) {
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
        return new ItemStack(Items.MAGMA_BLOCK);
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }
}

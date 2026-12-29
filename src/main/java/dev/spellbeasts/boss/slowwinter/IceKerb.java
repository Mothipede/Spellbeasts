package dev.spellbeasts.boss.slowwinter;

import dev.spellbeasts.boss.Boss;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One piece of the wall that Slow Winter raises in somebody's way. An entity and not a block, so that it can stand at any angle
 * and nothing has to be put back afterwards. It is as solid as a boat, one block high, and any blow breaks it.
 */
public final class IceKerb extends Entity {
    static final int STANDS_FOR = 60;

    /** Server only. */
    private @Nullable SlowWinter maker;

    public IceKerb(EntityType<? extends IceKerb> type, Level level) {
        super(type, level);
    }

    /** Raises one here, unless something or somebody is in the way. */
    static void raise(ServerLevel level, SlowWinter maker, Vec3 at) {
        IceKerb kerb = new IceKerb(SlowWinterModule.KERB, level);
        kerb.maker = maker;
        kerb.snapTo(at);
        if (level.noBlockCollision(kerb, kerb.getBoundingBox().deflate(0.01))
                && level.getEntities(kerb, kerb.getBoundingBox(), other -> other.isPickable() && !(other instanceof IceKerb)).isEmpty()) {
            level.addFreshEntity(kerb);
        }
    }

    void shatter() {
        if (level() instanceof ServerLevel level && isAlive()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
                    getX(), getY(0.5), getZ(), 15, 0.3, 0.3, 0.3, 0);
            playSound(SlowWinterModule.ICE_BREAKS, 0.6F, 1.2F);
            discard();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && (tickCount > STANDS_FOR || maker == null || !maker.isAlive())) {
            shatter();
        }
    }

    /** Everyone but the bear, which slides right through it. */
    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return isAlive() && !(other instanceof Boss);
    }

    @Override
    public boolean isPickable() {
        return isAlive();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        shatter();
        return true;
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    // Never saved, see SlowWinterModule.

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}

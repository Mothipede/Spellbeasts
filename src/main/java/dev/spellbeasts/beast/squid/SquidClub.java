package dev.spellbeasts.beast.squid;

import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The end of a {@link Squid}'s tentacle while its hooks are stuck in the floor. It is only there to be hit: what one sees is
 * part of the squid's own model.
 */
public final class SquidClub extends Entity {
    static final float WIDTH = 1.3F;
    static final float HEIGHT = 0.9F;

    /** Null on the client. */
    private @Nullable Squid squid;

    public SquidClub(EntityType<? extends SquidClub> type, Level level) {
        super(type, level);
    }

    SquidClub(ServerLevel level, Squid squid, Vec3 place) {
        this(SquidModule.CLUB, level);
        this.squid = squid;
        setPos(place);
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level) {
            if (squid == null || !squid.isHooked()) {
                discard();
            } else if (tickCount % 4 == 0) {
                // The same sign as over an open beast: here is where to strike.
                WarningParticles.send(level, ParticleTypes.CRIT, getX(), getY(0.6), getZ(), 3, 0.3, 0.1, 0.3, 0.05);
            }
        }
    }

    /** So that blows and arrows find it. */
    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (isRemoved() || squid == null || !squid.isHooked() || source.getEntity() == squid || !(source.getEntity() instanceof LivingEntity)) {
            return false;
        }
        discard();
        return squid.clubStruck(level, source, damage);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    /** Never saved, because it is part of the squid. */
    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}

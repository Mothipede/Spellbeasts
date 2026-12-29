package dev.spellbeasts.binder;

import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A ring of the Keymaster's keys that rises from the floor and snaps shut. If he can't turn the lock any more, it only sinks back. */
public final class KeyTrap extends Entity {
    public static final float RADIUS = 2.5F;
    /** One second to get out, once it shows. */
    public static final int SHUTS_AFTER = 20;
    /** The keys stay up a little, so that one sees what has happened. */
    public static final int GONE_AFTER = SHUTS_AFTER + 14;

    /** Only the server knows him, and traps are never saved. */
    private @Nullable Keymaster owner;

    public KeyTrap(EntityType<? extends KeyTrap> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** @param middle on the floor */
    static void set(Keymaster owner, Vec3 middle) {
        KeyTrap trap = new KeyTrap(BinderModule.KEY_TRAP, owner.level());
        trap.owner = owner;
        trap.snapTo(middle);
        owner.level().addFreshEntity(trap);
    }

    /** Whether this one stands in the ring, seen from above. */
    boolean holds(Entity entity) {
        return entity.position().subtract(position()).horizontalDistance() < RADIUS + entity.getBbWidth() / 2;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (tickCount == SHUTS_AFTER) {
            if (owner == null || !owner.isAlive() || owner.isOpen()) {
                discard();
                return;
            }
            playSound(BinderSounds.SHUT, 1.2F, 1);
            WarningParticles.send(level, ParticleTypes.CRIT, getX(), getY() + 0.8, getZ(), 24, RADIUS / 2, 0.3, RADIUS / 2, 0.2);
            owner.shut(this);
        } else if (tickCount >= GONE_AFTER) {
            discard();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}

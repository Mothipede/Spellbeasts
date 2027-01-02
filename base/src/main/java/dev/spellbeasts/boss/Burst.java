package dev.spellbeasts.boss;

import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.util.Fleeting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Where a super rare spell boss strikes, the ground cracks open with light for a moment. It only looks good and hurts nobody. */
public final class Burst extends Fleeting {
    public static final int LIFE = 16;

    private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(Burst.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_RADIUS = SynchedEntityData.defineId(Burst.class, EntityDataSerializers.FLOAT);

    Burst(EntityType<? extends Burst> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** @param at on the floor */
    public static void show(Fighter owner, Vec3 at, float radius) {
        Burst burst = new Burst(FloorMarks.BURST, owner.level());
        burst.entityData.set(DATA_OWNER, BuiltInRegistries.ENTITY_TYPE.getId(owner.getType()));
        burst.entityData.set(DATA_RADIUS, radius);
        burst.snapTo(at, owner.getRandom().nextFloat() * 360, 0);
        owner.level().addFreshEntity(burst);
    }

    /** Whose it is. Each kind has a light of its own. */
    public Identifier owner() {
        return BuiltInRegistries.ENTITY_TYPE.getKey(BuiltInRegistries.ENTITY_TYPE.byId(entityData.get(DATA_OWNER)));
    }

    public float radius() {
        return entityData.get(DATA_RADIUS);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount >= LIFE) {
            discard();
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return isSeenAcrossArena(distance);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER, 0);
        builder.define(DATA_RADIUS, 1F);
    }
}

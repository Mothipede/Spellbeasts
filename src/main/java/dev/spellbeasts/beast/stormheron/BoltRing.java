package dev.spellbeasts.beast.stormheron;

import dev.spellbeasts.beast.Attack;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The ring on the ground where a bolt is about to fall. An entity, so that every client draws it smoothly at the right
 * place. The Stormheron moves it and decides when the bolt comes; the ring goes away by itself when that attack ends.
 */
public final class BoltRing extends Entity {
    /** Whoever stands with the middle of the body inside is hit. */
    public static final float RADIUS = 1.8F;
    /** It stands still and fills up during its last ticks. Enough to notice it and walk out. */
    public static final int FILL = 15;

    private static final EntityDataAccessor<Integer> DATA_LIFE =
            SynchedEntityData.defineId(BoltRing.class, EntityDataSerializers.INT);

    private @Nullable Stormheron heron;
    private @Nullable Attack attack;

    public BoltRing(EntityType<? extends BoltRing> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** @param life ticks until the bolt falls */
    static BoltRing place(Stormheron heron, Attack attack, Vec3 at, int life) {
        BoltRing ring = new BoltRing(StormheronModule.RING, heron.level());
        ring.heron = heron;
        ring.attack = attack;
        ring.entityData.set(DATA_LIFE, life);
        ring.snapTo(onGround(heron.level(), at));
        heron.level().addFreshEntity(ring);
        return ring;
    }

    /** Glides after its target. A little behind it, so running always helps. */
    void follow(Vec3 target) {
        setPos(onGround(level(), position().lerp(target, 0.4)));
    }

    /** What lightning from above would hit in this column: ground, roof or water. Leaves let it through. */
    private static Vec3 onGround(Level level, Vec3 at) {
        return new Vec3(at.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z)), at.z);
    }

    /** How full it is, 0 to 1. Below 0 it hasn't started to fill and may still move. */
    public float filled(float age) {
        return (age - entityData.get(DATA_LIFE) + FILL) / FILL;
    }

    /** As far as the bolt itself. The game would go by the tiny hitbox and hide the ring from 6 blocks away. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double range = 64 * getViewScale();
        return distance < range * range;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && (heron == null || !heron.isAlive() || heron.currentAttack() != attack)) {
            discard();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LIFE, FILL);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    // Never saved: without its heron it means nothing.

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
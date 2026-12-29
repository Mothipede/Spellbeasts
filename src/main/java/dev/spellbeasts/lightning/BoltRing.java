package dev.spellbeasts.lightning;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Fighter;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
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

/**
 * The ring on the ground where a bolt is about to fall. An entity, so that every client draws it smoothly at the right
 * place. Its owner may move it, and decides when the bolt comes; the ring goes away by itself when that attack ends.
 */
public final class BoltRing extends Entity {
    /**
     * It fills up during its last ticks, this many unless {@link #fillFor} was called. A ring for a player must stand still
     * by then, so that there is time to walk out.
     */
    public static final int FILL = 15;

    private static final EntityDataAccessor<Integer> DATA_LIFE =
            SynchedEntityData.defineId(BoltRing.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(BoltRing.class, EntityDataSerializers.FLOAT);

    private static final EntityDataAccessor<Integer> DATA_FILL =
            SynchedEntityData.defineId(BoltRing.class, EntityDataSerializers.INT);

    private @Nullable Fighter owner;
    private @Nullable Attack attack;

    public BoltRing(EntityType<? extends BoltRing> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /**
     * Puts a new ring into the world.
     *
     * @param attack the owner's attack that it belongs to
     * @param at     a spot at about the height of the ground; each piece of the ring finds its own block from there
     * @param life   ticks until the bolt falls
     */
    public static BoltRing place(Fighter owner, Attack attack, Vec3 at, float radius, int life) {
        BoltRing ring = new BoltRing(LightningModule.RING, owner.level());
        ring.owner = owner;
        ring.attack = attack;
        ring.entityData.set(DATA_LIFE, life);
        ring.entityData.set(DATA_RADIUS, radius);
        ring.snapTo(at);
        owner.level().addFreshEntity(ring);
        return ring;
    }

    public float radius() {
        return entityData.get(DATA_RADIUS);
    }

    /** Starts to fill it now, for one that stands still earlier than usual. @param ticks until the bolt falls */
    public void fillFor(int ticks) {
        entityData.set(DATA_FILL, ticks);
    }

    /** Ticks until the bolt falls. */
    public float left(float age) {
        return entityData.get(DATA_LIFE) - age;
    }

    /** How full it is, 0 to 1. Below 0 it hasn't started to fill and may still move. */
    public float filled(float age) {
        return 1 - left(age) / entityData.get(DATA_FILL);
    }

    /**
     * What its bolt does to whoever stands in it. The ring touches the victim, not its owner far away: so it isn't a blow
     * that a shield can stop or armour can answer. Hurt them before the ring is discarded.
     */
    public DamageSource damage() {
        return new DamageSource(registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(LightningModule.BOLT_DAMAGE), this, owner);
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
        if (!level().isClientSide() && (owner == null || !owner.isAlive() || owner.currentAttack() != attack)) {
            discard();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LIFE, FILL);
        builder.define(DATA_RADIUS, 1F);
        builder.define(DATA_FILL, FILL);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    // Never saved: without its owner it means nothing.

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
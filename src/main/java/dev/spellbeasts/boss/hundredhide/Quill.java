package dev.spellbeasts.boss.hundredhide;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A quill that the heron throws. It flies straight to its place on the floor, through everyone on the way, and stands there
 * for a while. A bolt that falls beside it runs through it back into the heron.
 */
public final class Quill extends Entity {
    /** How long it stands in the floor. */
    private static final int STANDS_FOR = 200;
    /** How far it leans while it stands, in degrees from the level. */
    private static final float LEANS = 55;
    private static final double SPEED = 1.3;

    private static final EntityDataAccessor<Boolean> DATA_STUCK = SynchedEntityData.defineId(Quill.class, EntityDataSerializers.BOOLEAN);

    /** Client: since when it has been in the floor. */
    public final AnimationState stuck = new AnimationState();
    private @Nullable Hundredhide owner;
    private Vec3 goal = Vec3.ZERO;
    private int stoodFor;

    Quill(EntityType<? extends Quill> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** @param goal a place on the floor */
    static Quill launch(Hundredhide owner, Vec3 from, Vec3 goal) {
        Quill quill = new Quill(HundredhideModule.QUILL, owner.level());
        quill.owner = owner;
        quill.goal = goal;
        Vec3 way = goal.subtract(from);
        quill.snapTo(from, (float) Math.toDegrees(Mth.atan2(-way.x, way.z)), (float) Math.toDegrees(Mth.atan2(-way.y, way.horizontalDistance())));
        owner.level().addFreshEntity(quill);
        return quill;
    }

    public boolean isStuck() {
        return entityData.get(DATA_STUCK);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            stuck.animateWhen(isStuck(), tickCount);
            return;
        }
        if (owner == null || !owner.isAlive() || owner.isRemoved()) {
            discard();
        } else if (isStuck()) {
            if (++stoodFor >= STANDS_FOR) {
                discard();
            }
        } else {
            fly(level);
        }
    }

    private void fly(ServerLevel level) {
        Vec3 from = position();
        Vec3 way = goal.subtract(from);
        boolean arrives = way.length() <= SPEED;
        setPos(arrives ? goal : from.add(way.normalize().scale(SPEED)));
        owner.pierce(level, this, from);
        if (arrives) {
            entityData.set(DATA_STUCK, true);
            setXRot(LEANS);
            playSound(HundredhideModule.STICK, 1, 1);
        }
    }

    /** The game would go by the small hitbox and hide it from across the arena. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        double range = 64 * getViewScale();
        return distance < range * range;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_STUCK, false);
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

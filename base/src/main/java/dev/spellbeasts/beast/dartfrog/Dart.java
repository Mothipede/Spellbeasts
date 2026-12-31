package dev.spellbeasts.beast.dartfrog;

import dev.spellbeasts.beast.Attack;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What a {@link Dartfrog} spits. It flies straight and goes through everyone in its way, like an arrow with Piercing, and through
 * shields too. Only a block stops it.
 */
public final class Dart extends Projectile {
    static final float SIZE = 0.3F;
    /** So much wider than it looks, on each side. The game allows an arrow as much. */
    private static final double MARGIN = 0.2;
    private static final DustParticleOptions TRAIL = new DustParticleOptions(DartfrogModule.VENOM, 0.7F);
    private static final int VISIBLE_FROM = 48;

    private static final EntityDataAccessor<Boolean> DATA_BONE = SynchedEntityData.defineId(Dart.class, EntityDataSerializers.BOOLEAN);

    /** The attack it belongs to, and how many ticks it still flies. Server only. */
    private @Nullable Attack attack;
    private int ticksLeft;

    public Dart(EntityType<? extends Dart> type, Level level) {
        super(type, level);
    }

    /** Sends one off. @param way one block long @param speed in blocks a tick */
    static Dart spit(ServerLevel level, Dartfrog frog, Attack attack, Vec3 from, Vec3 way, double speed) {
        return spit(level, frog, attack, from, way, speed, attack.reach());
    }

    /** @param far how far it flies, in blocks */
    static Dart spit(ServerLevel level, Dartfrog frog, Attack attack, Vec3 from, Vec3 way, double speed, double far) {
        Dart dart = new Dart(DartfrogModule.DART, level);
        dart.setOwner(frog);
        dart.attack = attack;
        dart.ticksLeft = Mth.ceil(far / speed);
        dart.snapTo(from.x, from.y, from.z);
        dart.setDeltaMovement(way.scale(speed));
        // As mobs count it, with the tip ahead. The game counts arrows the other way round.
        dart.setYRot((float) Math.toDegrees(Mth.atan2(-way.x, way.z)));
        dart.setXRot((float) Math.toDegrees(-Mth.atan2(way.y, way.horizontalDistance())));
        level.addFreshEntity(dart);
        return dart;
    }

    /** This one didn't come out of the mouth but off the back of a rare one. */
    void makeBone() {
        entityData.set(DATA_BONE, true);
    }

    /** Works on both sides. */
    public boolean isBone() {
        return entityData.get(DATA_BONE);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 from = position();
        Vec3 to = from.add(getDeltaMovement());
        if (!(level() instanceof ServerLevel level)) {
            // A thin line in the air shows where the gaps are.
            level().addParticle(isBone() ? ParticleTypes.CRIT : TRAIL, getX(), getY(0.5), getZ(), 0, 0, 0);
            setPos(to);
            return;
        }
        if (attack == null || !(getOwner() instanceof Dartfrog frog) || !frog.isAlive()) {
            discard();
            return;
        }
        if (--ticksLeft < 0) {
            if (isBone()) {
                frog.boneSticks(position());
            }
            discard();
            return;
        }
        BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        // Nobody behind the wall.
        Vec3 end = wall.getLocation();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(end.subtract(from)).inflate(1))) {
            if (victim.getBoundingBox().inflate(MARGIN).contains(from) || victim.getBoundingBox().inflate(MARGIN).clip(from, end).isPresent()) {
                frog.dartHits(victim, this, attack);
            }
        }
        if (wall.getType() == HitResult.Type.MISS) {
            setPos(to);
        } else {
            setPos(end);
            // Also tells targets and the like that they were hit.
            onHit(wall);
            playSound(DartfrogModule.STICK, 0.5F, 1.1F + getRandom().nextFloat() * 0.3F);
            level.sendParticles(isBone() ? ParticleTypes.CRIT : TRAIL, end.x, end.y, end.z, 5, 0.08, 0.08, 0.08, 0);
            discard();
        }
    }

    /** {@link #tick} looks for its victims by itself, because it doesn't stop at the first. */
    @Override
    protected boolean canHitEntity(Entity entity) {
        return false;
    }

    /** Things this small usually vanish long before the beast does. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < VISIBLE_FROM * VISIBLE_FROM;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_BONE, false);
    }
}

package dev.spellbeasts.beast.webspider;

import dev.spellbeasts.beast.BeastEntity;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The thread a {@link WebSpider} throws. This is the knot on it: first at its flying end, and once it has caught someone,
 * between them and the spider, right in front of their hands. Any hit on the knot cuts the thread. The spider does the pulling.
 */
public final class SilkThread extends Projectile {
    /** Bigger than it looks, so that a swing at the thread nearly always finds it. */
    static final float SIZE = 0.9F;
    /** How far from its victim the knot sits, in blocks. */
    private static final double BEFORE_THEM = 1.9;

    /** The number of the entity it holds, or 0. */
    private static final EntityDataAccessor<Integer> DATA_HELD = SynchedEntityData.defineId(SilkThread.class, EntityDataSerializers.INT);

    /** Server only. */
    private int ticksLeft;

    public SilkThread(EntityType<? extends SilkThread> type, Level level) {
        super(type, level);
    }

    /** Throws one straight ahead. It is gone after this many ticks if it catches nobody. */
    static SilkThread shoot(ServerLevel level, WebSpider spider, Vec3 velocity, int ticks) {
        SilkThread thread = new SilkThread(WebSpiderModule.THREAD_ENTITY, level);
        thread.setOwner(spider);
        thread.ticksLeft = ticks;
        thread.setPos(handOf(spider, 1).subtract(0, SIZE / 2, 0));
        thread.setDeltaMovement(velocity);
        level.addFreshEntity(thread);
        return thread;
    }

    /** Where the spider holds it: between its raised front legs. */
    public static Vec3 handOf(Entity spider, float partialTicks) {
        return spider.getPosition(partialTicks).add(0, spider.getBbHeight() * 0.95, 0)
                .add(Vec3.directionFromRotation(0, spider.getVisualRotationYInDegrees()).scale(spider.getBbWidth() * 0.75));
    }

    /** Whom it has caught, or null. Works on both sides. */
    public @Nullable LivingEntity held() {
        int id = entityData.get(DATA_HELD);
        return id != 0 && level().getEntity(id) instanceof LivingEntity victim ? victim : null;
    }

    /** Where on its victim it sticks. */
    public static Vec3 chestOf(Entity victim, float partialTicks) {
        return victim.getPosition(partialTicks).add(0, victim.getBbHeight() * 0.65, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            // Once it holds someone, the server sends every move.
            if (entityData.get(DATA_HELD) == 0) {
                setPos(position().add(getDeltaMovement()));
            }
        } else if (!(getOwner() instanceof WebSpider spider) || !spider.isHauling(this)) {
            // Also when the spider was unloaded, caught or has died.
            discard();
        } else if (held() instanceof LivingEntity victim) {
            follow(spider, victim);
        } else {
            fly(spider);
        }
    }

    private void fly(WebSpider spider) {
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit instanceof EntityHitResult onEntity && onEntity.getEntity() instanceof LivingEntity victim) {
            victim.stopRiding();
            entityData.set(DATA_HELD, victim.getId());
            setDeltaMovement(Vec3.ZERO);
            follow(spider, victim);
            playSound(WebSpiderModule.TAUT, 1.2F, 1.2F);
        } else if (hit.getType() != HitResult.Type.MISS || --ticksLeft <= 0) {
            discard();
        } else {
            setPos(position().add(getDeltaMovement()));
        }
    }

    /** Puts the knot before its victim, on the line to the spider. */
    private void follow(WebSpider spider, LivingEntity victim) {
        Vec3 chest = chestOf(victim, 1);
        Vec3 way = handOf(spider, 1).subtract(chest);
        setPos(chest.add(way.normalize().scale(Math.min(BEFORE_THEM, way.length() / 2))).subtract(0, SIZE / 2, 0));
        needsSync = true;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return getOwner() instanceof WebSpider spider && spider.canCatch(entity) && super.canHitEntity(entity);
    }

    /** A blade, a fist or an arrow, from whomever, but not from a beast. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!isPickable() || source.getEntity() == null || source.getEntity() instanceof BeastEntity || !(getOwner() instanceof WebSpider spider)) {
            return false;
        }
        playSound(WebSpiderModule.SNAP, 1.5F, 1);
        discard();
        spider.threadCut(this);
        return true;
    }

    /** While it flies there is nothing to cut yet. */
    @Override
    public boolean isPickable() {
        return entityData.get(DATA_HELD) != 0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_HELD, 0);
    }
}

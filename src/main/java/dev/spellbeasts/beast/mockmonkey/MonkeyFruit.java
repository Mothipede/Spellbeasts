package dev.spellbeasts.beast.mockmonkey;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The fruit a Mockmonkey throws. It bursts on whatever it hits and leaves nothing behind. */
public final class MonkeyFruit extends ThrowableProjectile {
    /** Of a fruit and of an arrow that a monkey throws back, in blocks a tick. */
    static final double GRAVITY = 0.05;
    private static final double DRAG = 0.99;
    /** About how far something thrown gets in a tick. */
    private static final double SPEED = 1.1;
    /** Even from close by it can be seen coming, and there is time to stop. */
    private static final int SHORTEST_FLIGHT = 12;

    public MonkeyFruit(EntityType<? extends MonkeyFruit> type, Level level) {
        super(type, level);
    }

    /** Throws one from this hand so that it comes down at this place. */
    static void fling(ServerLevel level, Mockmonkey monkey, Vec3 hand, Vec3 at) {
        MonkeyFruit fruit = new MonkeyFruit(MockmonkeyModule.FRUIT, level);
        fruit.setOwner(monkey);
        fruit.setPos(hand);
        fruit.setDeltaMovement(throwTo(at.subtract(hand), true));
        level.addFreshEntity(fruit);
    }

    /** How long something thrown this far is in the air. */
    static int flightTicks(Vec3 way) {
        return Math.max(SHORTEST_FLIGHT, Mth.ceil(way.length() / SPEED));
    }

    /**
     * The speed with which something has to leave the hand to get this far, in an arc.
     *
     * @param fallsFirst whether gravity acts before the first step, as on a fruit, or after it, as on an arrow
     */
    static Vec3 throwTo(Vec3 way, boolean fallsFirst) {
        int ticks = flightTicks(way);
        double carried = 0;
        double fallen = 0;
        double share = 1;
        double falling = 0;
        for (int i = 0; i < ticks; i++) {
            if (fallsFirst) {
                falling = (falling + GRAVITY) * DRAG;
                share *= DRAG;
            }
            carried += share;
            fallen += falling;
            if (!fallsFirst) {
                falling = falling * DRAG + GRAVITY;
                share *= DRAG;
            }
        }
        return way.add(0, fallen, 0).scale(1 / carried);
    }

    @Override
    protected double getDefaultGravity() {
        return GRAVITY;
    }

    @Override
    protected float getAirDrag() {
        return (float) DRAG;
    }

    /**
     * Flies past the other monkeys, and that of a helper past everyone who isn't hostile. A pet or villager in the way of a
     * wild one's fruit isn't hurt either, but the fruit bursts there.
     */
    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !(getOwner() instanceof Mockmonkey monkey && !monkey.canPelt(entity));
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (hit.getEntity() instanceof LivingEntity victim && getOwner() instanceof Mockmonkey monkey) {
            monkey.onFruitHit(this, victim);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel level) {
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.MELON_SLICE), getX(), getY(0.5), getZ(), 12, 0.1, 0.1, 0.1, 0.08);
            playSound(MockmonkeyModule.SPLAT, 1, 0.9F + random.nextFloat() * 0.2F);
            discard();
        }
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }
}

package dev.spellbeasts.beast.webspider;

import dev.spellbeasts.beast.BeastEntity;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A ball of silk that flies in an arc and becomes a web where it comes down. Whoever stands in the web is slow. It lies on
 * the ground without changing a block, and any hit tears it.
 */
public final class SilkWeb extends Projectile {
    static final float WIDTH = 2.6F;
    static final float HEIGHT = 0.3F;
    private static final double GRAVITY = 0.06;
    private static final int LIFETIME = 240;
    /** Faster than in a cobweb, and one can still jump a little. */
    private static final Vec3 SLOWED = new Vec3(0.4, 0.5, 0.4);

    private static final EntityDataAccessor<Boolean> DATA_SPREAD = SynchedEntityData.defineId(SilkWeb.class, EntityDataSerializers.BOOLEAN);

    private int ticksLeft = LIFETIME;

    public SilkWeb(EntityType<? extends SilkWeb> type, Level level) {
        super(type, level);
    }

    /** Throws one in an arc that ends at this place after this many ticks, if nothing is in its way. */
    static void fling(ServerLevel level, WebSpider spider, Vec3 from, Vec3 to, int ticks) {
        SilkWeb web = new SilkWeb(WebSpiderModule.WEB_ENTITY, level);
        web.setOwner(spider);
        web.setPos(from);
        // It falls by one, two, three ... times the gravity, and that together has to be made up for.
        web.setDeltaMovement(to.subtract(from).scale(1.0 / ticks).add(0, GRAVITY * (ticks + 1) / 2, 0));
        level.addFreshEntity(web);
    }

    /** Whether it lies on the ground by now. Works on both sides. */
    public boolean isSpread() {
        return entityData.get(DATA_SPREAD);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && (--ticksLeft <= 0 || !(getOwner() instanceof WebSpider spider) || !spider.isAlive())) {
            // A spider that was unloaded or caught isn't alive either.
            tear();
        } else if (isSpread()) {
            slowWhoeverIsInIt();
        } else {
            fly();
        }
    }

    /** The same way on both sides, but only the server knows where it ends. */
    private void fly() {
        setDeltaMovement(getDeltaMovement().subtract(0, GRAVITY, 0));
        Vec3 to = position().add(getDeltaMovement());
        BlockHitResult hit = level().clip(new ClipContext(position(), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        if (hit.getType() == HitResult.Type.MISS) {
            setPos(to);
        } else if (!level().isClientSide()) {
            land(hit.getLocation().subtract(getDeltaMovement().normalize().scale(0.05)));
        }
    }

    /** Spreads on the ground here. Off a wall or a ceiling it drops down first. */
    private void land(Vec3 at) {
        setDeltaMovement(Vec3.ZERO);
        BlockHitResult ground = level().clip(new ClipContext(at, at.subtract(0, 0.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (ground.getType() == HitResult.Type.MISS) {
            setPos(at);
            if (!level().getFluidState(blockPosition()).isEmpty()) {
                // Water carries it off.
                discard();
            }
        } else {
            setPos(ground.getLocation());
            entityData.set(DATA_SPREAD, true);
            playSound(WebSpiderModule.WEB, 1, 0.9F + getRandom().nextFloat() * 0.2F);
        }
        needsSync = true;
    }

    /** On both sides, because players move themselves. A client only has to know about its own player. */
    private void slowWhoeverIsInIt() {
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox())) {
            if (level().isClientSide() ? victim instanceof Player : getOwner() instanceof WebSpider spider && spider.canCatch(victim)) {
                victim.makeStuckInBlock(Blocks.COBWEB.defaultBlockState(), SLOWED);
                if (!level().isClientSide() && getOwner() instanceof WebSpider spider) {
                    spider.feel(victim);
                }
            }
        }
    }

    private void tear() {
        if (isSpread() && level() instanceof ServerLevel level) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()),
                    getX(), getY(0.5), getZ(), 20, WIDTH / 3, 0.05, WIDTH / 3, 0);
            playSound(WebSpiderModule.TEAR, 1, 0.9F + getRandom().nextFloat() * 0.2F);
        }
        discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!isSpread() || source.getEntity() instanceof BeastEntity) {
            return false;
        }
        tear();
        return true;
    }

    /** Only the web on the ground can be hit, not the ball. */
    @Override
    public boolean isPickable() {
        return isSpread();
    }

    /** It flies past everyone and only spreads on the ground. */
    @Override
    protected boolean canHitEntity(Entity entity) {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SPREAD, false);
    }
}

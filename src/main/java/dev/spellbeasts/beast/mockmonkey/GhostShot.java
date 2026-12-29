package dev.spellbeasts.beast.mockmonkey;

import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.Targets;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * A see-through copy of an arrow or trident, flying beside the real one. It vanishes on whatever it hits, can't be picked
 * up and presses no buttons. Its damage is that of a power, so it sets off none of the weapon's beasts.
 */
public final class GhostShot extends AbstractArrow {
    /** What the game gives an arrow for each block a tick, and a trident at any speed. */
    private static final float ARROW_DAMAGE = 2;
    private static final float TRIDENT_DAMAGE = 8;

    private static final EntityDataAccessor<Boolean> DATA_TRIDENT =
            SynchedEntityData.defineId(GhostShot.class, EntityDataSerializers.BOOLEAN);

    /** What shot the real one. Not told to anyone who asks for the weapon behind a hit. */
    private ItemStack weapon = ItemStack.EMPTY;
    /** How much of the real one's damage it does. */
    private float share;

    public GhostShot(EntityType<? extends GhostShot> type, Level level) {
        super(type, level);
    }

    /**
     * Sends one along with a real shot.
     *
     * @param degrees how far to the side of it
     */
    static void beside(ServerPlayer shooter, AbstractArrow shot, float degrees, float share) {
        GhostShot ghost = new GhostShot(MockmonkeyModule.GHOST_SHOT, shooter.level());
        ghost.setOwner(shooter);
        // The game makes everything a player shoots an item to pick up.
        ghost.pickup = Pickup.DISALLOWED;
        ghost.weapon = shot.getWeaponItem().copy();
        ghost.share = share;
        ghost.entityData.set(DATA_TRIDENT, shot instanceof ThrownTrident);
        ghost.setCritArrow(shot.isCritArrow());
        ghost.setPos(shot.position());
        // To the side as the shooter sees it, also when shooting up or down. Multishot does the same.
        Quaternionf turn = new Quaternionf().setAngleAxis(degrees * Mth.DEG_TO_RAD, shooter.getUpVector(1).x, shooter.getUpVector(1).y, shooter.getUpVector(1).z);
        Vec3 way = new Vec3(shot.getDeltaMovement().toVector3f().rotate(turn));
        ghost.shoot(way.x, way.y, way.z, (float) way.length(), 0);
        shooter.level().addFreshEntity(ghost);
    }

    /** Whether it copies a trident. */
    public boolean isTrident() {
        return entityData.get(DATA_TRIDENT);
    }

    /** Flies through friends, pets and villagers. */
    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !(getOwner() instanceof ServerPlayer shooter && entity instanceof LivingEntity creature
                && !Targets.mayHarm(shooter, creature));
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (level() instanceof ServerLevel level) {
            if (getOwner() instanceof ServerPlayer shooter && hit.getEntity() instanceof LivingEntity victim) {
                PowerDamage.hurt(shooter, victim, share * fullDamage(level, shooter, victim));
            }
            vanish(level);
        }
    }

    /** What the real shot would do, with the middle of what chance adds to a critical one. */
    private float fullDamage(ServerLevel level, ServerPlayer shooter, LivingEntity victim) {
        DamageSource source = damageSources().arrow(this, shooter);
        float damage = EnchantmentHelper.modifyDamage(level, weapon, victim, source, isTrident() ? TRIDENT_DAMAGE : ARROW_DAMAGE);
        if (isTrident()) {
            return damage;
        }
        damage *= (float) getDeltaMovement().length();
        return isCritArrow() ? damage * 1.25F : damage;
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        if (level() instanceof ServerLevel level) {
            vanish(level);
        }
    }

    private void vanish(ServerLevel level) {
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 3, 0.1, 0.1, 0.1, 0.02);
        discard();
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.ARROW);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TRIDENT, false);
    }
}

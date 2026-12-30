package dev.spellbeasts.beast.mockmonkey;

import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.PowerTargets;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.ModEntities;
import java.util.HashSet;
import java.util.Set;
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
import net.minecraft.world.entity.player.Player;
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
    /** Never saved either. */
    public static final EntityType<GhostShot> TYPE = ModEntities.fleeting("mockmonkey_ghost_shot", GhostShot::new, 0.5F, 0.5F, 4, 20);

    /** What the game gives an arrow for each block a tick, and a trident at any speed. */
    private static final float ARROW_DAMAGE = 2;
    private static final float TRIDENT_DAMAGE = 8;

    private static final EntityDataAccessor<Boolean> DATA_TRIDENT =
            SynchedEntityData.defineId(GhostShot.class, EntityDataSerializers.BOOLEAN);

    /** What shot the real one. Not told to anyone who asks for the weapon behind a hit. */
    private ItemStack weapon = ItemStack.EMPTY;
    /** How much of the real one's damage it does. */
    private float share;
    /** Whom the ghosts of the same shot have hit already. They share this set, so that they don't add up on one creature. */
    private Set<LivingEntity> struck = new HashSet<>();

    /** Loads this class, which registers {@link #TYPE}. Later the game takes no new kinds. */
    static void register() {
    }

    public GhostShot(EntityType<? extends GhostShot> type, Level level) {
        super(type, level);
    }

    /**
     * Sends one along with a real shot.
     *
     * @param degrees how far to the side of it
     * @param struck  the same empty set for all ghosts of one shot
     */
    static void beside(ServerPlayer shooter, AbstractArrow shot, float degrees, float share, Set<LivingEntity> struck) {
        GhostShot ghost = new GhostShot(TYPE, shooter.level());
        ghost.setOwner(shooter);
        // The game makes everything a player shoots an item to pick up.
        ghost.pickup = Pickup.DISALLOWED;
        ghost.weapon = shot.getWeaponItem().copy();
        ghost.share = share;
        ghost.struck = struck;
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

    /** Flies through everyone who isn't an enemy, because the player only aims the real one. */
    @Override
    protected boolean canHitEntity(Entity entity) {
        if (!super.canHitEntity(entity) || !(getOwner() instanceof ServerPlayer shooter)) {
            // Clients can't tell. There it only flies on until the server takes it away.
            return false;
        }
        LivingEntity creature = MockmonkeyPower.creature(entity);
        return creature instanceof Player ? PowerTargets.mayHarm(shooter, creature) : creature != null && Targets.isHostile(creature);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (level() instanceof ServerLevel level) {
            LivingEntity victim = MockmonkeyPower.creature(hit.getEntity());
            if (getOwner() instanceof ServerPlayer shooter && victim != null && struck.add(victim)) {
                float damage = Math.min(MockmonkeyPower.MOST_DAMAGE, share * fullDamage(level, shooter, victim));
                PowerDamage.hurt(shooter, this, victim, hit.getEntity(), damage);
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

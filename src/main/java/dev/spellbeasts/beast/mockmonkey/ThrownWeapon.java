package dev.spellbeasts.beast.mockmonkey;

import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.ByLevel;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A weapon with a Mockmonkey on its way through the air and back. It is only a picture: the real one never leaves the
 * player's hand, so nothing can be lost. It hits in the player's name, with everything the weapon can do.
 */
public final class ThrownWeapon extends Entity {
    static final ByLevel RANGE = new ByLevel(10, 11, 12, 14, 16, 18, 22);
    /** Of the weapon's own damage, in percent. */
    static final ByLevel DAMAGE = new ByLevel(70, 75, 80, 85, 90, 95, 100);
    static final int PAUSE = 60;
    private static final int MOST_HITS = 3;
    private static final double SPEED = 1.25;
    /** Its half width for hitting. */
    private static final double MARGIN = 0.4;
    /** By then it is back, unless its player flew away from it. */
    private static final int LONGEST = 60;

    private static final EntityDataAccessor<ItemStack> DATA_ITEM =
            SynchedEntityData.defineId(ThrownWeapon.class, EntityDataSerializers.ITEM_STACK);

    // Server only.
    private @Nullable ServerPlayer thrower;
    /** The real weapon in the player's hand. */
    private ItemStack weapon = ItemStack.EMPTY;
    private Vec3 direction = Vec3.ZERO;
    private double left;
    private float share;
    private final Set<LivingEntity> hit = new HashSet<>();
    private boolean isReturning;

    public ThrownWeapon(EntityType<? extends ThrownWeapon> type, Level level) {
        super(type, level);
    }

    /** Whether this player can throw the weapon in the hand now. Asked on both sides. */
    public static boolean canThrow(Player player) {
        ItemStack stack = player.getMainHandItem();
        return player.isShiftKeyDown() && player.isAlive() && !player.isSpectator() && !player.isUsingItem()
                && Family.of(stack).contains(Family.MELEE) && BeastItems.level(stack, MockmonkeyModule.TYPE.id()) > 0
                && !AnvilbackPower.isWornOut(stack) && !player.getCooldowns().isOnCooldown(stack)
                // Like a full blow, so throwing isn't faster than hitting.
                && player.getAttackStrengthScale(0.5F) > 0.9F;
    }

    /** Called when a client says that its player has swung at nothing. */
    static void throwFor(ServerPlayer player) {
        if (!canThrow(player)) {
            return;
        }
        ItemStack weapon = player.getMainHandItem();
        int beastLevel = BeastItems.level(weapon, MockmonkeyModule.TYPE.id());
        ThrownWeapon thrown = new ThrownWeapon(MockmonkeyModule.THROWN_WEAPON, player.level());
        thrown.thrower = player;
        thrown.weapon = weapon;
        thrown.entityData.set(DATA_ITEM, weapon.copy());
        thrown.direction = player.getLookAngle();
        thrown.left = RANGE.at(beastLevel);
        thrown.share = DAMAGE.at(beastLevel) / 100;
        // A little ahead, or it would fill the player's view. Nothing is this close, or it wouldn't be a swing at nothing.
        thrown.snapTo(player.getEyePosition().add(thrown.direction.scale(0.8)).subtract(0, 0.2, 0), player.getYRot(), player.getXRot());
        player.level().addFreshEntity(thrown);
        player.getCooldowns().addCooldown(weapon, PAUSE);
        // The client has done this for itself, but the others haven't seen it.
        player.swing(InteractionHand.MAIN_HAND, weapon.getAttackAnimation(), false);
        player.resetAttackStrengthTicker();
        player.level().playSound(null, thrown.blockPosition(), MockmonkeyModule.POWER, SoundSource.PLAYERS, 1, 1);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        // Put away, dropped or broken: then there is nothing to hit with. And nobody hits from the grave.
        if (thrower == null || !thrower.isAlive() || thrower.isRemoved() || thrower.level() != level || tickCount > LONGEST
                || weapon.isEmpty() || thrower.getMainHandItem() != weapon) {
            level.sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 3, 0.1, 0.1, 0.1, 0.02);
            discard();
        } else if (isReturning) {
            Vec3 way = thrower.getEyePosition().subtract(0, 0.4, 0).subtract(position());
            if (way.length() <= SPEED * 1.2) {
                discard();
            } else {
                setPos(position().add(way.normalize().scale(SPEED * 1.2)));
            }
        } else {
            flyOut(level);
        }
    }

    private void flyOut(ServerLevel level) {
        Vec3 from = position();
        Vec3 to = from.add(direction.scale(Math.min(SPEED, left)));
        HitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        to = wall.getLocation();
        left -= SPEED;
        isReturning = left <= 0 || wall.getType() != HitResult.Type.MISS;
        for (Entity body : inTheWay(level, from, to)) {
            LivingEntity victim = MockmonkeyPower.creature(body);
            if (!hit.add(victim)) {
                // Another part of the same dragon.
                continue;
            }
            strike(level, victim, body);
            if (hit.size() >= MOST_HITS || weapon.isEmpty()) {
                isReturning = true;
                to = body.getBoundingBox().getCenter();
                break;
            }
        }
        setPos(to);
        if (tickCount % 2 == 0) {
            level.sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
        }
    }

    /** Everyone it may hurt and hasn't hit yet between these two points, nearest first. Of the Ender Dragon it finds the parts. */
    private List<Entity> inTheWay(ServerLevel level, Vec3 from, Vec3 to) {
        return level.getEntities(thrower, new AABB(from, to).inflate(MARGIN + 0.1), body -> {
            LivingEntity victim = MockmonkeyPower.creature(body);
            AABB box = body.getBoundingBox().inflate(MARGIN);
            return victim != null && body.canBeHitByProjectile() && !hit.contains(victim) && Targets.mayHarm(thrower, victim)
                    && (box.contains(from) || box.clip(from, to).isPresent());
        }).stream().sorted(Comparator.comparingDouble(body -> body.distanceToSqr(from))).toList();
    }

    /**
     * A blow as if by hand, so the weapon's beasts take part in it, and a hot weapon can take a beast.
     *
     * @param body the victim itself, or the part of the dragon that was hit
     */
    private void strike(ServerLevel level, LivingEntity victim, Entity body) {
        DamageSource source = level.damageSources().playerAttack(thrower);
        float full = EnchantmentHelper.modifyDamage(level, weapon, victim, source, (float) thrower.getAttributeValue(Attributes.ATTACK_DAMAGE));
        if (!body.hurtServer(level, source, full * share)) {
            return;
        }
        thrower.setLastHurtMob(victim);
        // Before the weapon wears off, because that may break it.
        EnchantmentHelper.doPostAttackEffectsWithItemSource(level, victim, source, weapon);
        Weapon wear = weapon.get(DataComponents.WEAPON);
        if (wear != null) {
            weapon.hurtAndBreak(wear.itemDamagePerAttack(), thrower, EquipmentSlot.MAINHAND);
        }
    }

    /** What it looks like. */
    public ItemStack item() {
        return entityData.get(DATA_ITEM);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ITEM, ItemStack.EMPTY);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    // Never saved, see MockmonkeyModule.

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}

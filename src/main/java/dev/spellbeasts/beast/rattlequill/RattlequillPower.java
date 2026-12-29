package dev.spellbeasts.beast.rattlequill;

import dev.spellbeasts.item.Family;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.Hurt;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.ByLevel;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Quills in all directions: Thorns, a coat that stops arrows and blasts, blows that prick the others too, and spare arrows. */
public final class RattlequillPower extends BeastPower {
    /** Parts of the weapon's damage. Sweeping Edge gives 50, 67 and 75 %, but only a sword sweeps, and only from standing. */
    private static final ByLevel SCATTER = new ByLevel(0.15F, 0.2F, 0.25F, 0.3F, 0.4F, 0.5F, 0.65F);
    private static final ByLevel SCATTER_AT = new ByLevel(2, 2, 3, 3, 4, 5, 6);
    /** How often a plain arrow isn't used up. Infinity, which never uses any, is what an Elder gives. */
    private static final ByLevel SPARED = new ByLevel(0.3F, 0.4F, 0.5F, 0.6F, 0.75F, 0.9F, 1);
    private static final ByLevel REACH = new ByLevel(0.5F, 0.75F, 1, 1.25F, 1.5F, 2, 2.5F);
    private static final ByLevel GUARD = new ByLevel(1.5F, 2, 2.5F, 3, 4, 5, 6.5F);
    /** Health points. Thorns III does 1 to 5, but not every time. */
    private static final ByLevel THORNS = new ByLevel(1, 1.5F, 2, 2.5F, 3, 4, 5);
    /** Chestplate only, and leggings only. One piece with Projectile or Blast Protection IV gives 32 %. */
    private static final ByLevel COAT = new ByLevel(0.12F, 0.16F, 0.2F, 0.24F, 0.28F, 0.34F, 0.42F);

    /** Weaker swings scatter nothing, so that clicking fast doesn't pay. */
    private static final float FULL_SWING = 0.9F;
    private static final double SCATTER_RANGE = 2.5;
    private static final double GUARD_RANGE = 5;
    private static final int GUARD_PAUSE = 60;
    private static final int THORNS_PAUSE = 20;

    @Override
    public void onHit(PowerUse use, Hit hit) {
        if (hit.charge() < FULL_SWING) {
            return;
        }
        LivingEntity target = hit.target();
        hit.afterwards(() -> {
            int left = (int) use.at(SCATTER_AT);
            for (LivingEntity other : Targets.hostilesNear(use.world(), target.position(), SCATTER_RANGE)) {
                if (left > 0 && other != target && PowerDamage.hurt(use.player(), other, hit.damage() * use.at(SCATTER))) {
                    show(use.world(), target.getBoundingBox().getCenter(), other);
                    left--;
                }
            }
        });
    }

    /** Only plain arrows, as with Infinity. The one in the air can't be picked up then, or there would be two of it. */
    @Override
    public void onShot(PowerUse use, AbstractArrow shot) {
        ServerPlayer player = use.player();
        if (shot.pickup == AbstractArrow.Pickup.ALLOWED && shot.getPickupItemStackOrigin().is(Items.ARROW) && !player.hasInfiniteMaterials()
                && player.getRandom().nextFloat() < use.at(SPARED)) {
            shot.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            player.getInventory().placeItemBackInInventory(new ItemStack(Items.ARROW), Prediction.SERVER_ONLY);
        }
    }

    /** Tools reach further, for as long as they are in the main hand. */
    @Override
    public void wornTick(PowerUse use) {
        if (use.stack() == use.player().getMainHandItem() && Family.of(use.stack()).contains(Family.TOOLS)) {
            use.modify(Attributes.BLOCK_INTERACTION_RANGE, use.at(REACH), AttributeModifier.Operation.ADD_VALUE);
        }
    }

    /** At the creature, and at every other enemy in front of the player. */
    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        if (!Targets.mayHarm(use.player(), creature) || !use.tryUse(GUARD_PAUSE)) {
            return;
        }
        ServerPlayer player = use.player();
        Set<LivingEntity> victims = new LinkedHashSet<>();
        victims.add(creature);
        for (LivingEntity other : Targets.hostilesNear(use.world(), player.position(), GUARD_RANGE)) {
            // The half in front of the player, where the shield is.
            if (other.position().subtract(player.position()).dot(Vec3.directionFromRotation(0, player.getYRot())) > 0) {
                victims.add(other);
            }
        }
        for (LivingEntity victim : victims) {
            if (PowerDamage.hurt(player, victim, use.at(GUARD))) {
                show(use.world(), player.getBoundingBox().getCenter(), victim);
            }
        }
    }

    @Override
    public void onHurt(PowerUse use, Hurt hurt) {
        LivingEntity attacker = hurt.meleeAttacker();
        if (attacker != null && Targets.mayHarm(use.player(), attacker) && use.tryUse(THORNS_PAUSE)
                && PowerDamage.hurt(use.player(), attacker, use.at(THORNS))) {
            show(use.world(), use.player().getBoundingBox().getCenter(), attacker);
        }
        int chest = use.levelIn(EquipmentSlot.CHEST);
        if (chest > 0 && hurt.source().is(DamageTypeTags.IS_PROJECTILE)) {
            hurt.multiply(1 - COAT.at(chest));
        }
        int legs = use.levelIn(EquipmentSlot.LEGS);
        if (legs > 0 && hurt.source().is(DamageTypeTags.IS_EXPLOSION)) {
            hurt.multiply(1 - COAT.at(legs));
        }
    }

    /** A line of sparks to whoever was pricked, and the sound of it. */
    private static void show(ServerLevel level, Vec3 from, LivingEntity victim) {
        Vec3 to = victim.getBoundingBox().getCenter();
        for (int i = 1; i <= 4; i++) {
            Vec3 at = from.lerp(to, i / 4.0);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0.05);
        }
        level.playSound(null, victim.blockPosition(), RattlequillModule.POWER, SoundSource.PLAYERS, 0.7F, 1.2F);
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE -> new Object[] {SCATTER_AT.text(level), percent(SCATTER, level)};
            case RANGED -> new Object[] {percent(SPARED, level)};
            case TOOLS -> new Object[] {REACH.text(level)};
            case GUARD -> new Object[] {GUARD.text(level)};
            case ARMOUR -> new Object[] {THORNS.text(level)};
        };
    }

    @Override
    protected Object @Nullable [] pieceNumbers(EquipmentSlot slot, int level) {
        return slot == EquipmentSlot.CHEST || slot == EquipmentSlot.LEGS ? new Object[] {percent(COAT, level)} : null;
    }

    private static int percent(ByLevel table, int level) {
        return Math.round(table.at(level) * 100);
    }
}

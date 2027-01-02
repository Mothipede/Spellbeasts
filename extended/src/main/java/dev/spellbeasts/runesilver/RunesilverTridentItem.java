package dev.spellbeasts.runesilver;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildItems;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

/**
 * Riptide goes together with Loyalty and Channeling on this trident, and in the game Riptide means that it can't be thrown. With both,
 * it pulls the player along in water and rain, and is thrown where it is dry or when the player sneaks.
 */
public class RunesilverTridentItem extends TridentItem {
    /** A thrown trident only tells players how it looks with this. */
    private static final AttachmentType<Boolean> RUNESILVER = AttachmentRegistry.create(Spellbeasts.id("runesilver_trident"),
            builder -> builder.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

    public RunesilverTridentItem(Properties properties) {
        super(properties);
    }

    static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof ThrownTrident trident && trident.getWeaponItem().is(BookwildItems.RUNESILVER_TRIDENT)) {
                trident.setAttached(RUNESILVER, true);
            }
        });
    }

    public static boolean isRunesilver(ThrownTrident trident) {
        return trident.getAttachedOrElse(RUNESILVER, false);
    }

    private static boolean isThrownInsteadOfRiptide(ItemStack trident, Player player) {
        return EnchantmentHelper.getTridentSpinAttackStrength(trident, player) > 0
                && trident.getEnchantments().keySet().stream().anyMatch(one -> one.is(Enchantments.LOYALTY) || one.is(Enchantments.CHANNELING))
                && (!player.isInWaterOrRain() || player.isPassenger() || player.isShiftKeyDown());
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack trident = player.getItemInHand(hand);
        if (trident.nextDamageWillBreak() || !isThrownInsteadOfRiptide(trident, player)) {
            return super.use(level, player, hand);
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean releaseUsing(ItemStack trident, Level level, LivingEntity entity, int remainingTime) {
        if (!(entity instanceof Player player) || !isThrownInsteadOfRiptide(trident, player)) {
            return super.releaseUsing(trident, level, entity, remainingTime);
        }
        if (getUseDuration(trident, player) - remainingTime < THROW_THRESHOLD_TIME || trident.nextDamageWillBreak()) {
            return false;
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        trident.hurtWithoutBreaking(1, player);
        ThrownTrident thrown = Projectile.spawnProjectileFromRotation(ThrownTrident::new, serverLevel, trident.consumeAndReturn(1, player), player,
                0, PROJECTILE_SHOOT_POWER, 1);
        if (player.hasInfiniteMaterials()) {
            thrown.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        }
        level.playSound(null, thrown, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS);
        return true;
    }
}

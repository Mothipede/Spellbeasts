package dev.spellbeasts.power;

import dev.spellbeasts.item.BeastItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The item a player used to hurt something.
 *
 * @param stack      the item as it was when it hit. Often a copy; see {@link #original}
 * @param projectile what hit, or null for a blow by hand
 */
public record Weapon(ServerPlayer player, ItemStack stack, @Nullable Projectile projectile) {

    /** Finds the weapon behind some damage, or null if no player used one. */
    public static @Nullable Weapon of(DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return null;
        }
        if (source.getDirectEntity() == player) {
            // Thorns also names the player, but isn't a blow.
            boolean blow = source.is(DamageTypeTags.IS_PLAYER_ATTACK) || source.is(PowerDamage.BEAST_POWER);
            return blow ? new Weapon(player, player.getMainHandItem(), null) : null;
        }
        if (source.getDirectEntity() instanceof Projectile projectile) {
            ItemStack stack = projectile.getWeaponItem();
            if (stack == null && projectile instanceof FireworkRocketEntity) {
                stack = heldCrossbow(player);
            }
            return stack == null ? null : new Weapon(player, stack, projectile);
        }
        return null;
    }

    /** Rockets don't remember what fired them, so take the crossbow the player is holding. */
    private static @Nullable ItemStack heldCrossbow(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (player.getItemInHand(hand).getItem() instanceof CrossbowItem) {
                return player.getItemInHand(hand);
            }
        }
        return null;
    }

    /**
     * The real item, where it is now, so that changes to it last. It may have moved since it hit: into another slot, or
     * from the ground into the player's hand, and the game makes a new stack each time. Null if the player no longer has
     * it.
     */
    public @Nullable ItemStack original() {
        if (projectile instanceof ThrownTrident && !projectile.isRemoved()) {
            return projectile.getWeaponItem();
        }
        return BeastItems.findOriginal(player, stack);
    }
}

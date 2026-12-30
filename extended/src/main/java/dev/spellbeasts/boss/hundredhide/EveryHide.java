package dev.spellbeasts.boss.hundredhide;

import dev.spellbeasts.beast.Capture;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.power.Weapon;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * What Hundredhide leaves instead of an Elder: the weapon that kills it can hold one of every beast from then on. It needn't
 * be hot, because nobody should lose this over a cold blade after four keys.
 */
final class EveryHide {
    static void give(ServerLevel level, Hundredhide beast, DamageSource source) {
        Weapon weapon = Capture.lastWeapon(level, beast, source);
        // The last blow may be a helper's, or a burn that no weapon can be found for.
        Player killer = weapon != null ? weapon.player() : source.getEntity() instanceof Player helped ? helped : beast.getLastHurtByPlayer();
        ItemStack holder = killer == null ? null : holder(killer, weapon);
        if (holder == null) {
            return;
        }
        BeastItems.openToEveryBeast(holder);
        killer.sendOverlayMessage(Component.translatable("spellbeasts.every_hide", holder.getHoverName()));
        level.playSound(null, killer.blockPosition(), HundredhideModule.EVERY_HIDE, SoundSource.PLAYERS, 1, 1);
        level.sendParticles(ParticleTypes.ENCHANT, killer.getX(), killer.getY(1), killer.getZ(), 80, 0.5, 0.5, 0.5, 1);
    }

    /** The real item behind the last blow. */
    private static @Nullable ItemStack holder(Player player, @Nullable Weapon weapon) {
        if (weapon != null && weapon.projectile() == null && BeastItems.canHold(weapon.stack())) {
            return weapon.stack();
        }
        ItemStack original = weapon == null ? null : BeastItems.original(weapon);
        if (original != null && BeastItems.canHold(original)) {
            return original;
        }
        // A cold bow can't be told from another, and a helper from a book has no weapon. Then it is what the player holds.
        for (InteractionHand hand : InteractionHand.values()) {
            if (BeastItems.canHold(player.getItemInHand(hand))) {
                return player.getItemInHand(hand);
            }
        }
        return null;
    }

    private EveryHide() {
    }
}

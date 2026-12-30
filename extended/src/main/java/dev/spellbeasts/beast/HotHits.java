package dev.spellbeasts.beast;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.power.Weapon;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Remembers which hot weapon hit a beast, Binder or boss last. It burns what it hits, and the fire often kills later than the blade. */
public final class HotHits {
    /** @param stack a copy, because the player may move the item before the end, and that empties the old stack */
    private record HotHit(UUID player, ItemStack stack, @Nullable Projectile projectile, long time) {
    }

    private static final AttachmentType<HotHit> LAST = AttachmentRegistry.create(Spellbeasts.id("hot_hit"));

    /** Called for every hit by a player, just before it lands. */
    public static void remember(Fighter victim, Weapon weapon) {
        Capture.warn(victim, weapon);
        // A cold hit changes nothing: it may still be burning from the hot one before.
        if (BeastItems.isHot(weapon.stack(), victim.level())) {
            victim.setAttached(LAST, new HotHit(weapon.player().getUUID(), weapon.stack().copy(), weapon.projectile(), victim.level().getGameTime()));
        }
    }

    /**
     * The weapon that set it alight, which gets its power if it dies from the fire. Null if that was too long ago or its player
     * has left.
     */
    static @Nullable Weapon recent(Fighter victim) {
        HotHit hit = victim.getAttached(LAST);
        if (hit == null || victim.level().getGameTime() - hit.time >= Fighter.BURN_CREDIT) {
            return null;
        }
        // Looked up again, because the game makes a new player object after a death or a new login.
        ServerPlayer player = victim.level().getServer().getPlayerList().getPlayer(hit.player);
        return player == null ? null : new Weapon(player, hit.stack, hit.projectile);
    }

    private HotHits() {
    }
}

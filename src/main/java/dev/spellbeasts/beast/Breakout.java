package dev.spellbeasts.beast;

import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;

/** When a player dies, the strongest beast in their gear breaks out and stands over what they dropped. */
public final class Breakout {

    /** Called just before the player's inventory is dropped. */
    public static void onDeath(ServerPlayer player) {
        ServerLevel level = player.level();
        if (!SpellbeastsConfig.get().breakoutOnDeath || level.getGameRules().get(GameRules.KEEP_INVENTORY)) {
            return;
        }
        ItemStack holder = ItemStack.EMPTY;
        BoundBeast strongest = null;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (BeastItems.canHold(stack)) {
                for (BoundBeast beast : BeastItems.beasts(stack)) {
                    if (beast.resolve() != null && (strongest == null || beast.isStrongerThan(strongest))) {
                        holder = stack;
                        strongest = beast;
                    }
                }
            }
        }
        if (strongest == null) {
            return;
        }
        BeastItems.remove(holder, strongest.type());
        BeastEntity beast = player.getY() < level.getMinY() ? null : strongest.resolve().entity().create(level, EntitySpawnReason.TRIGGERED);
        if (beast != null) {
            beast.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
            beast.escapeFrom(player, strongest);
        }
        if (beast == null || !level.addFreshEntity(beast)) {
            // Nothing can stand here, so the beast is simply given back.
            LostBeasts.giveBack(level.getServer(), player.getUUID(), strongest);
            return;
        }
        level.playSound(null, beast.blockPosition(), ModSounds.BEAST_BREAKOUT, SoundSource.HOSTILE, 1.5F, 1);
        level.sendParticles(ParticleTypes.POOF, beast.getX(), beast.getY(0.5), beast.getZ(), 30, 0.5, 0.5, 0.5, 0.1);
        player.sendSystemMessage(Component.translatable("spellbeasts.breakout", strongest.displayName()));
    }

    private Breakout() {
    }
}

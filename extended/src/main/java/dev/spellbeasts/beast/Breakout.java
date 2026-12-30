package dev.spellbeasts.beast;

import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.util.ExtendedSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

/**
 * When a player dies, the strongest beast in their gear breaks out and stands over what they dropped. When an item breaks, all
 * its beasts do, one after another.
 */
public final class Breakout {
    /** The message for beasts whose item broke. */
    static final String ITEM_BROKE = "spellbeasts.breakout.item";

    /** Called just before the player's inventory is dropped. */
    public static void onDeath(ServerPlayer player) {
        ServerLevel level = player.level();
        if (!ExtendedConfig.get().breakoutOnDeath || level.getGameRules().get(GameRules.KEEP_INVENTORY)) {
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
        letOut(level, player.position(), player.getUUID(), List.of(strongest), "spellbeasts.breakout");
    }

    /** Called when an item breaks in a player's hands or on their body, while it still holds its beasts. */
    public static void onItemBreak(ServerPlayer player, ItemStack stack) {
        List<BoundBeast> beasts = new ArrayList<>(BeastItems.beasts(stack));
        beasts.sort((one, other) -> one.isStrongerThan(other) ? -1 : other.isStrongerThan(one) ? 1 : 0);
        letOut(player.level(), player.position(), player.getUUID(), beasts, ITEM_BROKE);
    }

    /**
     * Lets the first of these beasts out here. The others wait until a player has killed or caught it.
     *
     * @param player who they belong to
     * @param message the key of what the player is told, with the beast as its argument
     */
    static void letOut(ServerLevel level, Vec3 at, UUID player, List<BoundBeast> beasts, String message) {
        if (beasts.isEmpty()) {
            return;
        }
        BoundBeast first = beasts.getFirst();
        List<BoundBeast> next = List.copyOf(beasts.subList(1, beasts.size()));
        BeastType<?> type = first.resolve();
        BeastEntity beast = type == null || at.y < level.getMinY() ? null : type.entity().create(level, EntitySpawnReason.TRIGGERED);
        if (beast != null) {
            beast.snapTo(at);
            ExtendedBeast.of(beast).escapeFrom(player, first, next);
        }
        if (beast == null || !level.addFreshEntity(beast)) {
            // Nothing can stand here, so the beast is simply given back.
            LostBeasts.giveBack(level.getServer(), player, first);
            letOut(level, at, player, next, message);
            return;
        }
        level.playSound(null, beast.blockPosition(), ExtendedSounds.BEAST_BREAKOUT, SoundSource.HOSTILE, 1.5F, 1);
        level.sendParticles(ParticleTypes.POOF, beast.getX(), beast.getY(0.5), beast.getZ(), 30, 0.5, 0.5, 0.5, 0.1);
        ServerPlayer online = level.getServer().getPlayerList().getPlayer(player);
        if (online != null) {
            online.sendSystemMessage(Component.translatable(message, first.displayName()));
        }
    }

    private Breakout() {
    }
}

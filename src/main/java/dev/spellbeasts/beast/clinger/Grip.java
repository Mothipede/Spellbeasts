package dev.spellbeasts.beast.clinger;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.BeastItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Ties an item that holds a Clinger to its owner. It can't be thrown away or taken off, and it stays with the owner through
 * death. Fire frees it, as with every curse; see {@link dev.spellbeasts.beast.CurseRemoval}.
 *
 * <p>The item always is in exactly one place. If it can't be kept, it falls to the ground like any other.
 */
public final class Grip {
    /** What a dead player keeps. Saved with the player, who may log out before the respawn. */
    private static final AttachmentType<List<ItemStackWithSlot>> KEPT =
            AttachmentRegistry.createPersistent(Spellbeasts.id("kept_by_clinger"), ItemStackWithSlot.CODEC.listOf());

    static void register() {
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> giveBack(oldPlayer, newPlayer));
    }

    /** Whether a Clinger holds this item. A beast book only stores it, so that one is free. Works on both sides. */
    public static boolean holds(ItemStack stack) {
        return BeastItems.canHold(stack) && BeastItems.level(stack, ClingerModule.TYPE.id()) > 0;
    }

    /**
     * Called when a player is about to drop something. Puts it back into the inventory if a Clinger holds it.
     *
     * @return whether it is back; if not, it must be dropped, or it would be gone
     */
    public static boolean refusesToDrop(ServerPlayer player, ItemStack stack) {
        if (!holds(stack) || !player.isAlive() || player.hasInfiniteMaterials()) {
            return false;
        }
        Inventory inventory = player.getInventory();
        // Back into the hand it was thrown from, if it was.
        int slot = inventory.getSelectedItem().isEmpty() ? inventory.getSelectedSlot() : -1;
        if (!inventory.add(slot, stack)) {
            return false;
        }
        player.sendOverlayMessage(Component.translatable("spellbeasts.clinger.holds_on"));
        player.level().playSound(null, player.blockPosition(), ClingerModule.GRIP, SoundSource.PLAYERS, 0.8F, 0.8F);
        return true;
    }

    // Through death

    /** Called just before a dead player's things are dropped. Takes away what stays with them, so nothing else gets it. */
    public static void beforeDeath(ServerPlayer player) {
        if (player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
            return;
        }
        Inventory inventory = player.getInventory();
        List<ItemStackWithSlot> kept = new ArrayList<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (holds(inventory.getItem(slot))) {
                kept.add(new ItemStackWithSlot(slot, inventory.removeItemNoUpdate(slot)));
            }
        }
        if (!kept.isEmpty()) {
            player.setAttached(KEPT, kept);
        }
    }

    private static void giveBack(ServerPlayer oldPlayer, ServerPlayer newPlayer) {
        List<ItemStackWithSlot> kept = oldPlayer.removeAttached(KEPT);
        if (kept == null) {
            return;
        }
        Inventory inventory = newPlayer.getInventory();
        for (ItemStackWithSlot item : kept) {
            if (inventory.getItem(item.slot()).isEmpty()) {
                inventory.setItem(item.slot(), item.stack());
            } else {
                inventory.placeItemBackInInventory(item.stack(), Prediction.SERVER_ONLY);
            }
        }
    }

    private Grip() {
    }
}

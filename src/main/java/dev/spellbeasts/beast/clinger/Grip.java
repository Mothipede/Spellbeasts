package dev.spellbeasts.beast.clinger;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.LostBeasts;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Ties an item that holds a Clinger to its owner. It can't be taken off, dropped or put into a container, and it stays
 * with the owner through death, until the owner has burned for 10 seconds with it on or in hand.
 *
 * <p>The item always is in exactly one place. If it can't be kept, it falls to the ground like any other.
 */
public final class Grip {
    private static final int BURN = 200;
    /** What a dead player keeps. Saved with the player, who may log out before the respawn. */
    private static final AttachmentType<List<ItemStackWithSlot>> KEPT =
            AttachmentRegistry.createPersistent(Spellbeasts.id("kept_by_clinger"), ItemStackWithSlot.CODEC.listOf());
    /** Since when the player has been on fire with such an item. */
    private static final AttachmentType<Long> BURNING_SINCE = AttachmentRegistry.create(Spellbeasts.id("clinger_burning_since"));

    static void register() {
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> giveBack(oldPlayer, newPlayer));
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
                // The whole word needs the rights: whoever registers it first decides that for all its parts.
                Commands.literal(Spellbeasts.MOD_ID).requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("unbind")
                                .executes(command -> unbind(command.getSource(), command.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(command -> unbind(command.getSource(), EntityArgument.getPlayer(command, "player")))))));
    }

    /** Whether a Clinger holds this item. Works on both sides. */
    public static boolean holds(ItemStack stack) {
        return BeastItems.level(stack, ClingerModule.TYPE.id()) > 0;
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

    // Getting rid of it

    /** Called every 10 ticks for each such item that is worn or in a hand. */
    static void burn(ServerPlayer player, ItemStack stack) {
        if (!player.isOnFire()) {
            player.removeAttached(BURNING_SINCE);
            return;
        }
        long now = player.level().getGameTime();
        long burned = now - player.getAttachedOrSet(BURNING_SINCE, now);
        // It creaks higher and higher, so that the player knows it is working.
        player.level().playSound(null, player.blockPosition(), ClingerModule.GRIP, SoundSource.PLAYERS, 0.5F, 1 + burned / (float) BURN);
        if (burned >= BURN) {
            // Another item needs another 10 seconds.
            player.removeAttached(BURNING_SINCE);
            jumpOff(player, stack);
        }
    }

    private static void jumpOff(ServerPlayer player, ItemStack stack) {
        BoundBeast beast = BeastItems.remove(stack, ClingerModule.TYPE.id());
        ServerLevel level = player.level();
        Clinger clinger = ClingerModule.TYPE.entity().create(level, EntitySpawnReason.TRIGGERED);
        if (clinger != null) {
            clinger.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
            clinger.release(beast);
            clinger.setTarget(player);
        }
        if (clinger == null || !level.addFreshEntity(clinger)) {
            LostBeasts.giveBack(level.getServer(), player.getUUID(), beast);
        }
        player.clearFire();
        player.sendOverlayMessage(Component.translatable("spellbeasts.clinger.lets_go", stack.getHoverName()));
    }

    /** The way out for an operator: the item is free, and the player gets the Clinger in a book. */
    private static int unbind(CommandSourceStack source, ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (holds(stack)) {
                LostBeasts.giveBack(source.getServer(), player.getUUID(), BeastItems.remove(stack, ClingerModule.TYPE.id()));
                source.sendSuccess(() -> Component.translatable("spellbeasts.clinger.lets_go", stack.getHoverName()), true);
                return 1;
            }
        }
        source.sendFailure(Component.translatable("spellbeasts.clinger.none", player.getDisplayName()));
        return 0;
    }

    private Grip() {
    }
}

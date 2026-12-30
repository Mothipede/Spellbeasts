package dev.spellbeasts.beast;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.util.ModSounds;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * How to get rid of a curse, the same for all of them: burn for 10 seconds in a row with the item worn or in hand, and it
 * jumps off, wild. Also from a beast book. Operators have a command.
 */
public final class CurseRemoval {
    private static final int CHECK_EVERY = 10;
    private static final int BURN = 200;
    /** Since when the player has been on fire with a cursed item. */
    private static final AttachmentType<Long> BURNING_SINCE = AttachmentRegistry.create(Spellbeasts.id("curse_burning_since"));
    private static final SoundEvent STRUGGLE = ModSounds.register("curse.struggle");

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if ((server.getTickCount() + player.getId()) % CHECK_EVERY == 0) {
                    burn(player);
                }
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
                // The whole word needs the rights: whoever registers it first decides that for all its parts.
                Commands.literal(Spellbeasts.MOD_ID).requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("unbind")
                                .executes(command -> unbind(command.getSource(), command.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(command -> unbind(command.getSource(), EntityArgument.getPlayer(command, "player")))))));
    }

    /** The first curse in this item, or null. */
    private static @Nullable BoundBeast curseIn(ItemStack stack) {
        return BeastItems.beasts(stack).stream()
                .filter(beast -> beast.resolve() instanceof BeastType<?> type && BeastTraits.of(type).curse()).findFirst().orElse(null);
    }

    /** Where the player wears or holds something cursed, hands first, or null. */
    private static @Nullable EquipmentSlot cursedSlot(ServerPlayer player) {
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (curseIn(player.getItemBySlot(slot)) != null) {
                return slot;
            }
        }
        return null;
    }

    private static void burn(ServerPlayer player) {
        EquipmentSlot slot = player.isOnFire() && player.isAlive() ? cursedSlot(player) : null;
        if (slot == null) {
            // Putting the fire out or the item away starts it over.
            player.removeAttached(BURNING_SINCE);
            return;
        }
        long now = player.level().getGameTime();
        long burned = now - player.getAttachedOrSet(BURNING_SINCE, now);
        // Higher and higher, so that the player knows it is working.
        player.level().playSound(null, player.blockPosition(), STRUGGLE, SoundSource.PLAYERS, 0.5F, 1 + burned / (float) BURN);
        if (burned >= BURN) {
            // Another curse needs another 10 seconds.
            player.removeAttached(BURNING_SINCE);
            free(player, slot);
        }
    }

    /** Lets the curse out of the item in this slot, which must hold one. */
    static void free(ServerPlayer player, EquipmentSlot slot) {
        ServerLevel level = player.level();
        ItemStack stack = player.getItemBySlot(slot);
        BoundBeast beast = curseIn(stack);
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            // It would vanish at once, and the player would have lost it.
            player.sendOverlayMessage(Component.translatable("spellbeasts.curse.peaceful", beast.displayName()));
            return;
        }
        BeastItems.remove(stack, beast.type());
        if (stack.is(ExtendedItems.BEAST_BOOK)) {
            player.setItemSlot(slot, new ItemStack(Items.BOOK));
        }
        BeastEntity wild = beast.resolve().entity().create(level, EntitySpawnReason.TRIGGERED);
        if (wild != null) {
            wild.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
            ExtendedBeast.of(wild).release(beast);
            wild.setTarget(player);
        }
        if (wild == null || !level.addFreshEntity(wild)) {
            LostBeasts.giveBack(level.getServer(), player.getUUID(), beast);
        }
        player.clearFire();
        player.sendOverlayMessage(Component.translatable("spellbeasts.curse.lets_go", beast.displayName(),
                player.getItemBySlot(slot).getHoverName()));
    }

    /** The way out for an operator: frees one item, the one in the hand first, and the player gets the curse in a book. */
    private static int unbind(CommandSourceStack source, ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int i = -1; i < inventory.getContainerSize(); i++) {
            ItemStack stack = i < 0 ? player.getMainHandItem() : inventory.getItem(i);
            BoundBeast beast = curseIn(stack);
            // Not out of a book, only to put it into another one.
            if (beast != null && BeastItems.canHold(stack)) {
                BeastItems.remove(stack, beast.type());
                LostBeasts.giveBack(source.getServer(), player.getUUID(), beast);
                source.sendSuccess(() -> Component.translatable("spellbeasts.curse.lets_go", beast.displayName(), stack.getHoverName()), true);
                return 1;
            }
        }
        source.sendFailure(Component.translatable("commands.spellbeasts.unbind.none", player.getDisplayName()));
        return 0;
    }

    private CurseRemoval() {
    }
}

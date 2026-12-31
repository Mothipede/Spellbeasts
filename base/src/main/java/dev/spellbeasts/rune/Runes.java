package dev.spellbeasts.rune;

import dev.spellbeasts.config.SpellbeastsConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.jspecify.annotations.Nullable;

/** Which items have a rune, and how long it lasts. A rune is what lets a win over a beast into an item. */
public final class Runes {
    /** How many wins a new rune lasts. On a book it is always one. */
    public static final int USES = 3;

    /**
     * Whether a rune can go on this item: one of a kind, and something that enchantments are for. Books only one at a time,
     * because an anvil uses up the whole stack, and enchanted ones only while something on them can still rise.
     */
    public static boolean canHold(ItemStack stack) {
        if (isBook(stack)) {
            return stack.getCount() == 1 && (stack.is(Items.BOOK) || EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet().stream()
                    .anyMatch(one -> one.getIntValue() < one.getKey().value().getMaxLevel()));
        }
        return stack.getMaxStackSize() == 1 && (stack.isDamageableItem() || stack.has(DataComponents.ENCHANTABLE)) && !stack.is(RuneItems.RUNE);
    }

    private static boolean isBook(ItemStack stack) {
        return stack.is(Items.BOOK) || stack.is(Items.ENCHANTED_BOOK);
    }

    private static int fullUses(ItemStack stack) {
        return isBook(stack) ? 1 : USES;
    }

    /** How many wins the rune on it still lasts, 0 without one. */
    public static int uses(ItemStack stack) {
        return stack.getOrDefault(RuneItems.USES, 0);
    }

    public static boolean isRuned(ItemStack stack) {
        return uses(stack) > 0;
    }

    /** Puts a new rune on it, in place of a worn one. */
    public static void apply(ItemStack stack) {
        stack.set(RuneItems.USES, fullUses(stack));
        // Or books with a rune would share a stack.
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
    }

    /** Puts an enchanted book in place of a plain one that the player carries. @return the new book, or any other item as it is */
    static ItemStack asEnchantable(ServerPlayer player, ItemStack stack) {
        if (!stack.is(Items.BOOK)) {
            return stack;
        }
        ItemStack book = stack.transmuteCopy(Items.ENCHANTED_BOOK);
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot) == stack) {
                inventory.setItem(slot, book);
            }
        }
        return book;
    }

    /** One win less. The last one takes the rune away. */
    static void wear(ItemStack stack) {
        int left = uses(stack) - 1;
        if (left > 0) {
            stack.set(RuneItems.USES, left);
        } else {
            stack.remove(RuneItems.USES);
        }
    }

    /** Every rune that the player carries loses a use, and books with one get a curse. @return how many there were */
    public static int loseUse(ServerPlayer player) {
        List<ItemStack> runed = carried(player);
        var enchantments = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        for (ItemStack stack : runed) {
            ItemStack worn = asEnchantable(player, stack);
            if (isBook(worn)) {
                worn.enchant(enchantments.getOrThrow(player.getRandom().nextBoolean() ? Enchantments.BINDING_CURSE : Enchantments.VANISHING_CURSE), 1);
            }
            wear(worn);
        }
        return runed.size();
    }

    /** All items with a rune that the player carries: in the hands first, then worn, then the hotbar, then the rest. */
    static List<ItemStack> carried(ServerPlayer player) {
        List<ItemStack> stacks = new ArrayList<>();
        stacks.add(player.getMainHandItem());
        for (EquipmentSlot slot : List.of(EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            stacks.add(player.getItemBySlot(slot));
        }
        Inventory inventory = player.getInventory();
        // The hotbar comes first in it.
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (slot != inventory.getSelectedSlot()) {
                stacks.add(inventory.getItem(slot));
            }
        }
        return stacks.stream().filter(Runes::isRuned).toList();
    }

    /**
     * What an anvil makes of these two, or null if this is no matter of runes.
     *
     * @return the item with a fresh rune, or an empty stack if it can't take one now
     */
    public static @Nullable ItemStack onAnvil(ItemStack input, ItemStack addition) {
        if (!addition.is(RuneItems.RUNE) || input.isEmpty() || !SpellbeastsConfig.get().runes) {
            return null;
        }
        if (!canHold(input) || uses(input) >= fullUses(input)) {
            return ItemStack.EMPTY;
        }
        ItemStack result = input.copy();
        apply(result);
        return result;
    }

    private Runes() {
    }
}

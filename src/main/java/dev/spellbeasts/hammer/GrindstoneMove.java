package dev.spellbeasts.hammer;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.BeastBook;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jspecify.annotations.Nullable;

/**
 * One enchantment (tier 1) or one beast (tier 2) going from an item into the empty book beside it.
 *
 * @param result     the filled book
 * @param rest       the item afterwards
 * @param sourceSlot the input slot of the item, 0 or 1; the books are in the other one
 * @param index      which of the things that can move this is, from 0
 * @param count      how many things can move
 */
public record GrindstoneMove(ItemStack result, ItemStack rest, int sourceSlot, int index, int count) {
    /** Chained books without a beast. */
    private static final TagKey<Item> EMPTY_CHAINED_BOOKS = TagKey.create(Registries.ITEM, Spellbeasts.id("empty_chained_books"));

    /** Added to the grindstone's menu, for its result slot and its screen. */
    public interface Menu {
        @Nullable
        GrindstoneMove spellbeasts$move();

        /** The player took the result. Returns false if that was no move, so that vanilla deals with it. */
        boolean spellbeasts$finishMove(Player player);
    }

    /** Whether a grindstone of the current tier takes this as the book to fill. */
    public static boolean isEmptyBook(ItemStack stack) {
        int tier = TieredBlock.GRINDSTONE.tier();
        return tier >= 1 && stack.is(Items.BOOK) && !EnchantmentHelper.hasAnyEnchantments(stack)
                || tier >= 2 && stack.is(EMPTY_CHAINED_BOOKS);
    }

    /**
     * @param choice how often the player asked for the next one; goes round and round
     * @return null if these two don't make a move
     */
    @Nullable
    public static GrindstoneMove find(ItemStack first, ItemStack second, int choice) {
        int sourceSlot = isEmptyBook(second) ? 0 : 1;
        ItemStack source = sourceSlot == 0 ? first : second;
        ItemStack book = sourceSlot == 0 ? second : first;
        if (!isEmptyBook(book) || source.getCount() != 1) {
            return null;
        }
        return book.is(Items.BOOK) ? moveEnchantment(source, book, sourceSlot, choice) : moveBeast(source, sourceSlot, choice);
    }

    @Nullable
    private static GrindstoneMove moveEnchantment(ItemStack source, ItemStack book, int sourceSlot, int choice) {
        // Curses stay where they are, as on every grindstone.
        // Sorted, because the game keeps them in an order that differs between the server and each client.
        List<Holder<Enchantment>> all = EnchantmentHelper.getEnchantmentsForCrafting(source).keySet().stream()
                .filter(enchantment -> !enchantment.is(EnchantmentTags.CURSE))
                .sorted(Comparator.comparing(Holder::getRegisteredName)).toList();
        if (all.isEmpty()) {
            return null;
        }
        int index = Math.floorMod(choice, all.size());
        Holder<Enchantment> chosen = all.get(index);
        ItemStack result = book.transmuteCopy(Items.ENCHANTED_BOOK, 1);
        result.enchant(chosen, EnchantmentHelper.getEnchantmentsForCrafting(source).getLevel(chosen));
        ItemStack rest = source.copy();
        EnchantmentHelper.updateEnchantments(rest, enchantments -> enchantments.removeIf(chosen::equals));
        if (rest.is(Items.ENCHANTED_BOOK) && !EnchantmentHelper.hasAnyEnchantments(rest)) {
            rest = rest.transmuteCopy(Items.BOOK);
        }
        return new GrindstoneMove(result, rest, sourceSlot, index, all.size());
    }

    @Nullable
    private static GrindstoneMove moveBeast(ItemStack source, int sourceSlot, int choice) {
        // Elders don't fit in a book, and a beast of a missing add-on couldn't be used from one.
        List<BoundBeast> all = !BeastItems.canHold(source) ? List.of()
                : BeastItems.beasts(source).stream().filter(beast -> !beast.elder() && beast.resolve() != null).toList();
        if (all.isEmpty()) {
            return null;
        }
        int index = Math.floorMod(choice, all.size());
        BoundBeast chosen = all.get(index);
        ItemStack rest = source.copy();
        BeastItems.remove(rest, chosen.type());
        return new GrindstoneMove(BeastBook.of(chosen), rest, sourceSlot, index, all.size());
    }
}

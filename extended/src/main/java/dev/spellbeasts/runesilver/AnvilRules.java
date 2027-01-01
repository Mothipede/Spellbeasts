package dev.spellbeasts.runesilver;

import dev.spellbeasts.item.BeastItems;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** What anvils do differently, and which combinations no anvil or grindstone makes. Used on both sides. */
public final class AnvilRules {
    /**
     * The highest level of this enchantment that an anvil leaves on the result, where vanilla has {@code usual}. It never makes a
     * higher level than vanilla, but keeps one that beasts have given. From a book only runesilver takes one.
     */
    public static int limit(ItemStack input, ItemStack addition, Holder<Enchantment> enchantment, int usual) {
        int there = EnchantmentHelper.getEnchantmentsForCrafting(input).getLevel(enchantment);
        if (Runesilver.isGear(input) || !addition.is(Items.ENCHANTED_BOOK)) {
            there = Math.max(there, EnchantmentHelper.getEnchantmentsForCrafting(addition).getLevel(enchantment));
        }
        return Math.max(usual, Math.min(there, Runesilver.highest(input, enchantment)));
    }

    /** Whether beasts would be gone if the second item were used up to repair the first. */
    public static boolean wouldLoseBeasts(ItemStack kept, ItemStack used) {
        return !kept.isEmpty() && ItemStack.isSameItem(kept, used) && BeastItems.hasBeasts(used);
    }

    private AnvilRules() {
    }
}

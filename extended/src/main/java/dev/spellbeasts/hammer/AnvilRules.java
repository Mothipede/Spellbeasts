package dev.spellbeasts.hammer;

import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.runesilver.Runesilver;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jspecify.annotations.Nullable;

/** What improved anvils do differently, and which combinations no anvil or grindstone makes. Used on both sides. */
public final class AnvilRules {
    private static final int VANILLA_LIMIT = 40;

    /** The price from which an anvil says "Too Expensive!". */
    public static int costLimit(ItemStack input) {
        // Vanilla uses the limit to stop one book from enchanting a whole stack. That has to stay.
        return TieredBlock.ANVIL.tier() >= 1 && input.getCount() <= 1 ? Integer.MAX_VALUE : VANILLA_LIMIT;
    }

    /**
     * The highest level of this enchantment that an anvil leaves on the result, where vanilla has {@code usual}. Apart from
     * that one level of an improved anvil, it never makes a higher level than vanilla, but keeps one that beasts have given. From a book
     * only runesilver takes one.
     */
    public static int limit(ItemStack input, ItemStack addition, Holder<Enchantment> enchantment, int usual) {
        int limit = enchantment.equals(pastLimit(input, addition)) ? usual + 1 : usual;
        int there = EnchantmentHelper.getEnchantmentsForCrafting(input).getLevel(enchantment);
        if (Runesilver.isGear(input) || !addition.is(Items.ENCHANTED_BOOK)) {
            there = Math.max(there, EnchantmentHelper.getEnchantmentsForCrafting(addition).getLevel(enchantment));
        }
        return Math.max(limit, Math.min(there, Runesilver.highest(input, enchantment)));
    }

    /**
     * The one enchantment that may be a level past its limit when these two are combined: the one that already is, or the
     * only one that both books hold at its limit. Null if there is none.
     */
    @Nullable
    static Holder<Enchantment> pastLimit(ItemStack input, ItemStack addition) {
        if (TieredBlock.ANVIL.tier() < 2) {
            return null;
        }
        Holder<Enchantment> past = findPast(input);
        if (past == null) {
            past = findPast(addition);
        }
        if (past != null || !input.is(Items.ENCHANTED_BOOK) || !addition.is(Items.ENCHANTED_BOOK)) {
            return past;
        }
        ItemEnchantments other = EnchantmentHelper.getEnchantmentsForCrafting(addition);
        List<Holder<Enchantment>> ready = new ArrayList<>();
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : EnchantmentHelper.getEnchantmentsForCrafting(input).entrySet()) {
            int limit = entry.getKey().value().getMaxLevel();
            // Enchantments with a single level, like Mending, would gain nothing from a second one.
            if (limit > 1 && entry.getIntValue() == limit && other.getLevel(entry.getKey()) == limit) {
                ready.add(entry.getKey());
            }
        }
        return ready.size() == 1 ? ready.getFirst() : null;
    }

    @Nullable
    private static Holder<Enchantment> findPast(ItemStack stack) {
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
            if (entry.getIntValue() > entry.getKey().value().getMaxLevel()) {
                return entry.getKey();
            }
        }
        return null;
    }

    /** Why an anvil refuses this combination, or null. It refuses what would destroy something the player can't get back. */
    @Nullable
    public static Component refusal(ItemStack input, ItemStack addition, boolean creative) {
        Component loss = loss(input, addition);
        if (loss != null || TieredBlock.ANVIL.tier() < 2 || Runesilver.isGear(input)) {
            return loss;
        }
        Holder<Enchantment> held = findPast(input);
        Holder<Enchantment> offered = findPast(addition);
        boolean second = held != null && offered != null && !held.equals(offered) && applies(offered, input, creative);
        return second ? Component.translatable("spellbeasts.refusal.past_limit") : null;
    }

    /** Whether vanilla would put this enchantment on the item. */
    private static boolean applies(Holder<Enchantment> enchantment, ItemStack input, boolean creative) {
        return (creative || input.is(Items.ENCHANTED_BOOK) || enchantment.value().canEnchant(input))
                && EnchantmentHelper.getEnchantmentsForCrafting(input).keySet().stream()
                .allMatch(other -> other.equals(enchantment) || Enchantment.areCompatible(enchantment, other));
    }

    /** What would be lost if the second item were used up to repair the first, or null. */
    @Nullable
    public static Component loss(ItemStack kept, ItemStack used) {
        if (kept.isEmpty() || !ItemStack.isSameItem(kept, used)) {
            return null;
        }
        if (BeastItems.hasBeasts(used)) {
            return Component.translatable("spellbeasts.refusal.beasts");
        }
        return Tempering.isTempered(used) && !Tempering.isTempered(kept) ? Component.translatable("spellbeasts.refusal.tempering") : null;
    }

    private AnvilRules() {
    }
}

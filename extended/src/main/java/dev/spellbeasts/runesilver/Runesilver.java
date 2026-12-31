package dev.spellbeasts.runesilver;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.rune.EnchantmentRules;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * What makes runesilver the best gear although its metal is only as strong as diamond: its enchantments go one level past their normal
 * maximum, and one more for whoever has the {@link LastLevel}. Enchantments that clash elsewhere go together on it.
 */
public final class Runesilver {
    private static final TagKey<Item> GEAR = TagKey.create(Registries.ITEM, Spellbeasts.id("runesilver_gear"));
    /** Those that a higher level would do nothing for, and curses. */
    private static final TagKey<Enchantment> STAYS_AT_MAXIMUM = TagKey.create(Registries.ENCHANTMENT, Spellbeasts.id("stays_at_maximum"));

    /** What a win over a beast can do to runesilver. Everything else keeps the rules of the game. */
    private static final class Rules extends EnchantmentRules {
        @Override
        protected int limit(ServerPlayer player, ItemStack stack, Holder<Enchantment> enchantment) {
            return !isGear(stack) ? super.limit(player, stack, enchantment)
                    : LastLevel.has(player) ? highest(enchantment) : Math.min(enchantment.value().getMaxLevel() + 1, highest(enchantment));
        }

        @Override
        protected boolean goTogether(ItemStack stack, Holder<Enchantment> one, Holder<Enchantment> other) {
            return super.goTogether(stack, one, other) || mixes(stack, one, other);
        }
    }

    public static void register() {
        LastLevel.register();
        EnchantmentRules.use(new Rules());
    }

    public static boolean isGear(ItemStack stack) {
        return stack.is(GEAR);
    }

    /** The highest level there is on runesilver, with the last level. */
    public static int highest(Holder<Enchantment> enchantment) {
        return enchantment.value().getMaxLevel() + (enchantment.is(STAYS_AT_MAXIMUM) ? 0 : 2);
    }

    /** Whether these two go together on this item although they clash elsewhere. Not Fortune and Silk Touch: with both, Fortune would do nothing. */
    public static boolean mixes(ItemStack stack, Holder<Enchantment> one, Holder<Enchantment> other) {
        return isGear(stack) && !one.equals(other) && !(one.is(EnchantmentTags.MINING_EXCLUSIVE) && other.is(EnchantmentTags.MINING_EXCLUSIVE));
    }

    private Runesilver() {
    }
}

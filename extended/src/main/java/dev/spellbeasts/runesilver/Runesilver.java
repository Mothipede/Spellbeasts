package dev.spellbeasts.runesilver;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.rune.EnchantmentRules;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * What makes runesilver the best gear although its metal is only as strong as diamond: its enchantments go one level past their normal
 * maximum, and all of them go together on it, also those that clash elsewhere. For whoever has the {@link LastLevel}, every kind of
 * gear goes one level further. So only runesilver ever gets two past the maximum.
 */
public final class Runesilver {
    private static final TagKey<Item> GEAR = TagKey.create(Registries.ITEM, Spellbeasts.id("runesilver_gear"));
    /** Those that a higher level would do nothing for, and curses. */
    private static final TagKey<Enchantment> STAYS_AT_MAXIMUM = TagKey.create(Registries.ENCHANTMENT, Spellbeasts.id("stays_at_maximum"));

    /** What a win over a beast can do. Books keep the rules of the game. */
    private static final class Rules extends EnchantmentRules {
        @Override
        protected int limit(ServerPlayer player, ItemStack stack, Holder<Enchantment> enchantment) {
            return Runesilver.limit(player, stack, enchantment);
        }

        @Override
        protected boolean goTogether(ItemStack stack, Holder<Enchantment> one, Holder<Enchantment> other) {
            return super.goTogether(stack, one, other) || isGear(stack);
        }
    }

    public static void register() {
        LastLevel.register();
        RunesilverTridentItem.register();
        EnchantmentRules.use(new Rules());
    }

    public static boolean isGear(ItemStack stack) {
        return stack.is(GEAR);
    }

    private static boolean goesPast(ItemStack stack, Holder<Enchantment> enchantment) {
        return !stack.is(Items.BOOK) && !stack.is(Items.ENCHANTED_BOOK) && !enchantment.is(STAYS_AT_MAXIMUM);
    }

    /** The highest level that beasts can ever bring this item to, for a player with the last level. */
    public static int highest(ItemStack stack, Holder<Enchantment> enchantment) {
        return enchantment.value().getMaxLevel() + (!goesPast(stack, enchantment) ? 0 : isGear(stack) ? 2 : 1);
    }

    /** The highest level that beasts can bring this item to for this player now. Used on both sides. */
    public static int limit(Player player, ItemStack stack, Holder<Enchantment> enchantment) {
        int highest = highest(stack, enchantment);
        return LastLevel.has(player) || !goesPast(stack, enchantment) ? highest : highest - 1;
    }

    /** Whether the tool has both Fortune and Silk Touch, which only goes on runesilver. */
    public static boolean hasBothMiningEnchantments(ItemStack stack) {
        return isGear(stack) && stack.getEnchantments().keySet().stream().filter(one -> one.is(EnchantmentTags.MINING_EXCLUSIVE)).count() > 1;
    }

    /**
     * In the game Silk Touch beats Fortune. With both on runesilver, a player gets Silk Touch while sneaking and Fortune otherwise.
     *
     * @return the tool to work out the drops with
     */
    public static ItemStack toolForDrops(Player player, ItemStack tool) {
        if (!hasBothMiningEnchantments(tool)) {
            return tool;
        }
        ItemStack chosen = tool.copy();
        EnchantmentHelper.updateEnchantments(chosen, all -> all.removeIf(one ->
                one.is(EnchantmentTags.MINING_EXCLUSIVE) && one.is(Enchantments.SILK_TOUCH) != player.isShiftKeyDown()));
        return chosen;
    }

    private Runesilver() {
    }
}

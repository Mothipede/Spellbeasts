package dev.spellbeasts.rune;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/** How far a win can raise the enchantments of an item, and which go together. The ones here are the game's own; a mod built on this one can use others. */
public class EnchantmentRules {
    private static EnchantmentRules rules = new EnchantmentRules();

    /** From now on wins go by these. Call it while the game starts. */
    public static void use(EnchantmentRules rules) {
        EnchantmentRules.rules = rules;
    }

    static EnchantmentRules get() {
        return rules;
    }

    /** The highest level that this player can bring the enchantment to on this item. */
    protected int limit(ServerPlayer player, ItemStack stack, Holder<Enchantment> enchantment) {
        return enchantment.value().getMaxLevel();
    }

    /** Whether both can be on this item. */
    protected boolean goTogether(ItemStack stack, Holder<Enchantment> one, Holder<Enchantment> other) {
        return Enchantment.areCompatible(one, other);
    }
}

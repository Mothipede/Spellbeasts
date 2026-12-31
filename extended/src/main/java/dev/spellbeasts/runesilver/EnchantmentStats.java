package dev.spellbeasts.runesilver;

import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jspecify.annotations.Nullable;

/**
 * What an enchantment does on an item, in numbers. They are worked out by the same formulas as in the game's enchantment files, and go
 * on past the normal maximum.
 */
public final class EnchantmentStats {
    /** How much of the damage one of the game's points of protection blocks. */
    private static final int PERCENT_A_POINT = 4;

    /** @return null for an enchantment that isn't one of the game's own */
    public static @Nullable Component describe(ItemStack stack, Holder<Enchantment> enchantment, int level) {
        var id = enchantment.unwrapKey().map(key -> key.identifier()).orElse(null);
        if (id == null || !id.getNamespace().equals("minecraft")) {
            return null;
        }
        String name = id.getPath();
        double[] numbers = switch (name) {
            // Armor
            case "protection" -> of((level + OwnValues.protectionPoints(stack, enchantment)) * PERCENT_A_POINT);
            case "fire_protection", "blast_protection" -> of(2 * level * PERCENT_A_POINT, Math.min(100, 15 * level));
            case "projectile_protection" -> of(2 * level * PERCENT_A_POINT);
            case "feather_falling" -> of(3 * level * PERCENT_A_POINT);
            case "thorns" -> of(Math.min(100, 15 * level));
            case "respiration" -> of(15 * (level + 1));
            case "depth_strider" -> of(Math.min(100, level * 100 / 3.0));
            case "aqua_affinity" -> of(20 * (1 + 4 * level));
            case "frost_walker" -> of(2 + level);
            case "soul_speed" -> of(40.5 + 10.5 * (level - 1));
            case "swift_sneak" -> of(Math.min(100, 30 + 15 * level));
            // Weapons in the hand
            case "sharpness" -> of(0.5 + 0.5 * level + OwnValues.sharpnessDamage(stack, enchantment));
            case "smite", "bane_of_arthropods", "impaling" -> of(2.5 * level);
            case "fire_aspect" -> of(4 * level);
            case "knockback", "punch", "looting", "loyalty" -> of(level);
            case "sweeping_edge" -> of(100.0 * level / (level + 1));
            case "lunge" -> of(0.458 * level, level);
            case "density" -> of(0.5 * level);
            case "breach" -> of(Math.min(100, 15 * level));
            case "wind_burst" -> of(level == 1 ? 1.2 : level == 2 ? 1.75 : level == 3 ? 2.2 : 1.5 + 0.35 * (level - 1));
            case "riptide" -> of(1.5 + 0.75 * (level - 1));
            // Weapons that shoot. An arrow does its damage times its speed, which is 3 at full draw.
            case "power" -> of(3 * (0.5 + 0.5 * level));
            case "flame" -> of(5);
            case "quick_charge" -> of(Math.max(0, 1.25 - 0.25 * level));
            case "multishot" -> of(1 + 2 * level);
            case "piercing" -> of(1 + level);
            // Tools
            case "efficiency" -> of(level * level + 1);
            case "fortune" -> of(1.0 / (level + 2) + (level + 1) / 2.0);
            case "luck_of_the_sea" -> of(treasureChance(level));
            case "lure" -> of(5 * level);
            case "unbreaking" -> of(stack.is(ItemTags.ARMOR_ENCHANTABLE) ? 1 / (1 - 2.0 * level / (5 * level + 5)) : level + 1);
            case "infinity", "silk_touch", "mending", "channeling", "binding_curse", "vanishing_curse" -> of();
            default -> null;
        };
        return numbers == null ? null : Component.translatable("spellbeasts.stat." + name, texts(numbers));
    }

    /** In open water, by the weights in the game's fishing loot: junk 10, fish 85 and treasure 5, shifted by luck. */
    private static double treasureChance(int luck) {
        double treasure = 5 + 2 * luck;
        return 100 * treasure / (treasure + Math.max(0, 85 - luck) + Math.max(0, 10 - 2 * luck));
    }

    private static double[] of(double... numbers) {
        return numbers;
    }

    /** With at most two decimals, and none that aren't needed. */
    private static Object[] texts(double[] numbers) {
        Object[] texts = new Object[numbers.length];
        for (int i = 0; i < numbers.length; i++) {
            texts[i] = String.format(Locale.ROOT, "%.2f", numbers[i]).replaceAll("\\.?0+$", "");
        }
        return texts;
    }

    private EnchantmentStats() {
    }
}

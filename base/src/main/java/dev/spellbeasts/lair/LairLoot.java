package dev.spellbeasts.lair;

import dev.spellbeasts.map.MapsModule;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The chest of a lair is always worth the same. Its loot table gives more than that: the most there may be of each item, and by
 * luck something great. Every item has a price in points, and chance picks what stays until the points are spent. Great things
 * come first, so the more of them there are, the poorer the rest.
 */
final class LairLoot {
    static final int POINTS = 80;
    /** From this price on something is great. */
    private static final int GREAT = 20;
    private static final Map<Item, Integer> PRICES = Map.ofEntries(Map.entry(Items.ARROW, 1), Map.entry(Items.IRON_INGOT, 2),
            Map.entry(Items.COOKED_BEEF, 3), Map.entry(Items.APPLE, 3), Map.entry(Items.GOLD_INGOT, 4), Map.entry(Items.EXPERIENCE_BOTTLE, 5),
            Map.entry(Items.GOLDEN_CARROT, 8), Map.entry(Items.EMERALD, 10), Map.entry(Items.DIAMOND, 20), Map.entry(MapsModule.LAIR_MAP, 25),
            Map.entry(Items.GOLDEN_APPLE, 25), Map.entry(Items.ENCHANTED_GOLDEN_APPLE, 54));
    /** One of each of these that the table gives always stays. */
    private static final Set<Item> ALWAYS = Set.of(Items.COOKED_BEEF, Items.IRON_INGOT, Items.GOLD_INGOT, Items.APPLE, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE);

    static void register() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            if (table.is(Lairs.LOOT)) {
                limit(drops, context.getRandom());
            }
        });
    }

    static int price(ItemStack stack) {
        return PRICES.getOrDefault(stack.getItem(), 1);
    }

    /** One item of a stack, and when it is its turn. */
    private record One(ItemStack stack, float turn) {
    }

    private static void limit(List<ItemStack> drops, RandomSource random) {
        List<One> all = new ArrayList<>();
        for (ItemStack stack : drops) {
            // Partly the same for the whole stack, so that chests differ in what they have much of.
            float luck = random.nextFloat() + (price(stack) >= GREAT ? 0 : 2);
            for (int i = 0; i < stack.getCount(); i++) {
                all.add(new One(stack, i == 0 && ALWAYS.contains(stack.getItem()) ? -1 : luck + random.nextFloat()));
            }
        }
        all.sort(Comparator.comparingDouble(One::turn));
        int left = POINTS;
        for (One one : all) {
            if (price(one.stack) <= left) {
                left -= price(one.stack);
            } else {
                one.stack.shrink(1);
            }
        }
        drops.removeIf(ItemStack::isEmpty);
    }

    private LairLoot() {
    }
}

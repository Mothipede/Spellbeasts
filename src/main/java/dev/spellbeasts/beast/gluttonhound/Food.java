package dev.spellbeasts.beast.gluttonhound;

import dev.spellbeasts.Spellbeasts;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.UseRemainder;

/** What the hound and its power take for food. */
final class Food {
    /** Golden food, which it leaves to its owner. */
    private static final TagKey<Item> TOO_GOOD = tag("too_good_for_glutton_hound");
    private static final TagKey<Item> SPOILED = tag("spoiled_food");

    /** Something it may eat. A bucket with a fish counts as food in the game, but nobody can eat it, so it isn't. */
    static boolean isFood(ItemStack stack) {
        return stack.has(DataComponents.FOOD) && stack.has(DataComponents.CONSUMABLE)
                && !stack.has(DataComponents.CUSTOM_NAME) && !stack.is(TOO_GOOD);
    }

    static boolean isSpoiled(ItemStack stack) {
        return stack.is(SPOILED);
    }

    /** Food that does nothing but fill, so that eating it for a player never poisons, teleports or wastes anything. */
    static boolean isOrdinary(ItemStack stack) {
        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        return isFood(stack) && !isSpoiled(stack) && consumable.onConsumeEffects().isEmpty()
                && !stack.has(DataComponents.SUSPICIOUS_STEW_EFFECTS);
    }

    /** The first stack from the left. */
    static Optional<ItemStack> findInHotbar(ServerPlayer player, Predicate<ItemStack> wanted) {
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (wanted.test(stack)) {
                return Optional.of(stack);
            }
        }
        return Optional.empty();
    }

    /** The bowls or bottles that are left of a meal. */
    static Optional<ItemStack> remainder(ItemStack meal) {
        UseRemainder remainder = meal.get(DataComponents.USE_REMAINDER);
        return Optional.ofNullable(remainder).map(left -> {
            ItemStack rest = left.convertInto().create();
            return rest.copyWithCount(rest.getCount() * meal.getCount());
        });
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, Spellbeasts.id(path));
    }

    private Food() {
    }
}

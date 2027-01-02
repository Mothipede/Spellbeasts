package dev.spellbeasts.map;

import dev.spellbeasts.beast.BeastGroup;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

/**
 * An enchanted map, which leads to one lair. It is the game's own map in all else, with the same number and the same land on it, and
 * becomes that again at the lair. Whoever holds it sees the trail; see {@link MapTrail}. The lair isn't marked on it.
 */
public final class LairMapItem extends MapItem {
    LairMapItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(BeastGroup group) {
        ItemStack stack = new ItemStack(MapsModule.LAIR_MAP);
        stack.set(MapsModule.GROUP, group);
        return stack;
    }

    /** As an enchanting table makes them. */
    public static ItemStack of(BeastGroup group, MapStrength strength) {
        ItemStack stack = of(group);
        stack.set(MapsModule.STRENGTH, strength);
        return stack;
    }

    /** Maps that weren't made at a table are as good as the best. */
    public static MapStrength strengthOf(ItemStack stack) {
        return stack.getOrDefault(MapsModule.STRENGTH, MapStrength.STRONG);
    }

    /** Whether it can be enchanted: an empty map or any that was drawn, but none that leads somewhere already, such as a treasure map. */
    static boolean canEnchant(ItemStack stack) {
        return stack.is(Items.MAP) || stack.is(Items.FILLED_MAP) && stack.has(DataComponents.MAP_ID)
                && stack.getOrDefault(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY).decorations().isEmpty()
                // Those of villagers and treasures have a name of their own, and not one that a player gave them.
                && Objects.equals(stack.get(DataComponents.ITEM_NAME), Items.FILLED_MAP.components().get(DataComponents.ITEM_NAME));
    }

    /** One of these maps, enchanted. Everything that it is besides stays. */
    static ItemStack enchant(ItemStack map, BeastGroup group, MapStrength strength, LairTarget target) {
        ItemStack stack = map.is(Items.MAP) ? of(group) : map.transmuteCopy(MapsModule.LAIR_MAP, 1);
        stack.set(MapsModule.GROUP, group);
        stack.set(MapsModule.STRENGTH, strength);
        stack.set(MapsModule.TARGET, target);
        return stack;
    }

    /** How far away a lair may be for this map to find it, in blocks. */
    static int range(ItemStack stack) {
        return strengthOf(stack).range();
    }

    /** Gives it the land around the player, if it has none yet. A better map shows more. */
    static void draw(ServerLevel level, Player player, ItemStack stack) {
        if (!stack.has(DataComponents.MAP_ID)) {
            applyNewSavedData(level, stack, player.getBlockX(), player.getBlockZ(), strengthOf(stack).mapScale(), true, false);
        }
    }

    /** What is left of it at the lair: the map of the land, without the magic. */
    static ItemStack withoutMagic(ItemStack stack) {
        ItemStack map = stack.transmuteCopy(Items.FILLED_MAP);
        map.remove(MapsModule.GROUP);
        map.remove(MapsModule.STRENGTH);
        map.remove(MapsModule.TARGET);
        return map;
    }

    /** The lairs it leads to, or null if this is no such map. */
    public static @Nullable BeastGroup groupOf(ItemStack stack) {
        return stack.get(MapsModule.GROUP);
    }

    @Override
    public Component getName(ItemStack stack) {
        BeastGroup group = groupOf(stack);
        if (group == null) {
            return super.getName(stack);
        }
        return Component.translatable("item.spellbeasts.lair_map").withColor(group.color());
    }

    /** The game itself adds the number of the map. */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        if (groupOf(stack) != null) {
            lines.accept(Component.translatable("item.spellbeasts.lair_map.level", strengthOf(stack).displayName()).withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, context, display, lines, flag);
    }
}

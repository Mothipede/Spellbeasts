package dev.spellbeasts.map;

import dev.spellbeasts.beast.BeastGroup;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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

    public static int levelOf(ItemStack stack) {
        return stack.getOrDefault(MapsModule.LEVEL, MapLevels.FROM_CHESTS);
    }

    /** Whether it can be enchanted: an empty map or any that was drawn, but none that leads somewhere already, such as a treasure map. */
    public static boolean canEnchant(ItemStack stack) {
        return stack.is(Items.MAP) || stack.is(Items.FILLED_MAP) && stack.has(DataComponents.MAP_ID)
                && stack.getOrDefault(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY).decorations().isEmpty()
                // Those of villagers and treasures have a name of their own, and not one that a player gave them.
                && Objects.equals(stack.get(DataComponents.ITEM_NAME), Items.FILLED_MAP.components().get(DataComponents.ITEM_NAME));
    }

    /** One of these maps, enchanted. Everything that it is besides stays. */
    static ItemStack enchant(ItemStack map, BeastGroup group, int level, LairTarget target) {
        ItemStack stack = map.is(Items.MAP) ? of(group) : map.transmuteCopy(MapsModule.LAIR_MAP, 1);
        stack.set(MapsModule.GROUP, group);
        stack.set(MapsModule.LEVEL, level);
        stack.set(MapsModule.TARGET, target);
        return stack;
    }

    /** Gives it the land that its lair is in, if it has none yet. One from a chest may show a land far away, so it always tells where its owner is. */
    static void draw(ServerLevel level, ItemStack stack) {
        LairTarget target = stack.get(MapsModule.TARGET);
        if (!stack.has(DataComponents.MAP_ID) && target != null) {
            applyNewSavedData(level, stack, target.at().getX(), target.at().getZ(), (byte) levelOf(stack), true, !stack.has(MapsModule.LEVEL));
        }
    }

    /** What is left of it at the lair: the map of the land, without the magic. */
    static ItemStack withoutMagic(ItemStack stack) {
        ItemStack map = stack.transmuteCopy(Items.FILLED_MAP);
        map.remove(MapsModule.GROUP);
        map.remove(MapsModule.LEVEL);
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
            lines.accept(MapLevels.name(levelOf(stack)).copy().withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, context, display, lines, flag);
    }
}

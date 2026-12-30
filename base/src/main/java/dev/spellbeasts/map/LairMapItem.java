package dev.spellbeasts.map;

import dev.spellbeasts.beast.BeastGroup;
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
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

/**
 * A map to one lair: the game's own map of the land around the place where it was held for the first time, but enchanted. Whoever
 * holds it sees the trail; see {@link MapTrail}. The lair isn't marked on it.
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

    public static @Nullable MapStrength strengthOf(ItemStack stack) {
        return stack.get(MapsModule.STRENGTH);
    }

    /** How far away a lair may be for this map to find it, in blocks. */
    static int range(ItemStack stack) {
        MapStrength strength = strengthOf(stack);
        return strength == null ? LairSearch.FARTHEST : strength.range();
    }

    /** Gives it the land around the player, if it has none yet. A better map shows more. */
    static void draw(ServerLevel level, Player player, ItemStack stack) {
        if (!stack.has(DataComponents.MAP_ID)) {
            MapStrength strength = strengthOf(stack);
            applyNewSavedData(level, stack, player.getBlockX(), player.getBlockZ(), (strength == null ? MapStrength.STRONG : strength).mapScale(), true, false);
        }
    }

    /** What is left of it at the lair: the map of the land, without the magic. */
    static ItemStack withoutMagic(ItemStack stack) {
        if (!stack.has(DataComponents.MAP_ID)) {
            return ItemStack.EMPTY;
        }
        ItemStack map = new ItemStack(Items.FILLED_MAP);
        map.set(DataComponents.MAP_ID, stack.get(DataComponents.MAP_ID));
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
        Component name = Component.translatable("item.spellbeasts.lair_map.of", group.displayName());
        MapStrength strength = strengthOf(stack);
        return strength == null ? name : Component.translatable("item.spellbeasts.lair_map.strength", name, strength.displayName());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("spellbeasts.tooltip.lair_map").withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("spellbeasts.tooltip.lair_map.range", range(stack)).withStyle(ChatFormatting.GRAY));
    }
}

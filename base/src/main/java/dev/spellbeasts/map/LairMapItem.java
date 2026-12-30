package dev.spellbeasts.map;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.item.ModItems;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

/** A map to one lair. Whoever holds it sees the trail; see {@link MapTrail}. */
public final class LairMapItem extends Item {
    LairMapItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(BeastGroup group) {
        ItemStack stack = new ItemStack(MapsModule.LAIR_MAP);
        stack.set(MapsModule.GROUP, group);
        stack.set(DataComponents.CUSTOM_MODEL_DATA, ModItems.tint(group.color()));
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

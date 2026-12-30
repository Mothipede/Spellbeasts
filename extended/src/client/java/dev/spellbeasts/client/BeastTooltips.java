package dev.spellbeasts.client;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import dev.spellbeasts.boss.Elders;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.item.WeaponKind;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Shows under an item's name how long it stays hot, and what each beast in it does. */
final class BeastTooltips {
    /** From this many beasts on, only their names are shown until the player holds Shift: all the lines wouldn't fit on the screen. */
    private static final int NAMES_ONLY_FROM = 3;

    static void register() {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            Level level = Minecraft.getInstance().level;
            if (level != null && BeastItems.canHold(stack)) {
                // Right after the name.
                lines.addAll(Math.min(1, lines.size()), linesFor(stack, level));
            }
        });
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (AnvilbackPower.isWornOut(stack)) {
                // Right below the name.
                lines.add(Math.min(1, lines.size()), Component.translatable("spellbeasts.anvilback.worn_out.tooltip").withStyle(ChatFormatting.RED));
            }
        });
    }

    private static List<Component> linesFor(ItemStack stack, Level level) {
        List<Component> lines = new ArrayList<>();
        long seconds = BeastItems.heatLeft(stack, level) / 20;
        boolean hot = BeastItems.isHot(stack, level);
        if (hot) {
            lines.add(Component.translatable("spellbeasts.tooltip.hot", "%d:%02d".formatted(seconds / 60, seconds % 60))
                    .withStyle(ChatFormatting.RED));
        }
        boolean namesOnly = BeastItems.beasts(stack).size() >= NAMES_ONLY_FROM && !Minecraft.getInstance().hasShiftDown();
        for (BoundBeast beast : BeastItems.beasts(stack)) {
            BeastType<?> type = beast.resolve();
            if (type == null || namesOnly) {
                lines.add(beast.displayName());
                continue;
            }
            if (BeastTraits.of(type).curse()) {
                lines.add(Component.translatable("spellbeasts.tooltip.beast", beast.displayName(),
                        BeastTraits.of(type).power().describeGift(type, beast.level())).withStyle(ChatFormatting.GRAY));
                lines.add(BeastTraits.of(type).power().describeCatch(type).copy().withStyle(ChatFormatting.DARK_RED));
            }
            // An axe is a weapon and a tool, so it gets a line for each.
            for (Family family : Family.of(stack)) {
                lines.add(Component.translatable("spellbeasts.tooltip.beast", beast.displayName(),
                        BeastTraits.of(type).power().describe(type, family, beast.level())).withStyle(ChatFormatting.GRAY));
                Component own = ownLine(type, stack, family, beast.level());
                if (own != null) {
                    lines.add(Component.translatable("spellbeasts.tooltip.beast", beast.displayName(), own).withStyle(ChatFormatting.GRAY));
                }
                Component pair = BeastTraits.of(type).power().describePair(stack, family, beast.level());
                if (pair != null) {
                    lines.add(pair);
                }
            }
            Component elder = Elders.describe(beast);
            if (elder != null) {
                lines.add(elder.copy().withStyle(ChatFormatting.GOLD));
            }
        }
        if (namesOnly) {
            lines.add(Component.translatable("spellbeasts.tooltip.more").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (BeastItems.beasts(stack).stream().anyMatch(beast -> beast.resolve() instanceof BeastType<?> type && BeastTraits.of(type).curse())) {
            lines.add(Component.translatable("spellbeasts.tooltip.curse").withStyle(ChatFormatting.DARK_RED));
        }
        int free = BeastItems.freePlaces(stack);
        if (BeastItems.isOpenToEveryBeast(stack)) {
            // Instead of a number of free places, which wouldn't mean anything here.
            lines.add(Component.translatable("spellbeasts.tooltip.every_hide").withStyle(ChatFormatting.GOLD));
        } else if (free > 0 && (hot || BeastItems.hasBeasts(stack))) {
            lines.add(Component.translatable("spellbeasts.tooltip.free", free).withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    /** What the beast does only in this piece of armour or this kind of weapon, or null. */
    private static @Nullable Component ownLine(BeastType<?> type, ItemStack stack, Family family, int level) {
        if (family == Family.ARMOUR) {
            return BeastTraits.of(type).power().describePiece(type, slotOf(stack), level);
        }
        WeaponKind kind = WeaponKind.of(stack);
        return kind == null || kind.family() != family ? null : BeastTraits.of(type).power().describeWeapon(type, kind, level);
    }

    private static EquipmentSlot slotOf(ItemStack armour) {
        Equippable equippable = armour.get(DataComponents.EQUIPPABLE);
        // Wings of another mod may lack it, and wings are worn on the back.
        return equippable == null ? EquipmentSlot.CHEST : equippable.slot();
    }

    private BeastTooltips() {
    }
}

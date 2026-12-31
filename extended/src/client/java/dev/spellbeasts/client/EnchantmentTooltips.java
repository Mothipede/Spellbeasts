package dev.spellbeasts.client;

import dev.spellbeasts.rune.Runes;
import dev.spellbeasts.runesilver.LastLevel;
import dev.spellbeasts.runesilver.Runesilver;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * Shows every enchantment on gear out of the highest level that the player can reach with it, such as Sharpness V / VI. Runesilver
 * also says whether its max potential is unlocked, instead of counting how long its rune lasts.
 */
final class EnchantmentTooltips {
    static void register() {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            Player player = Minecraft.getInstance().player;
            if (player == null || stack.is(Items.ENCHANTED_BOOK)) {
                return;
            }
            boolean runesilver = Runesilver.isGear(stack);
            boolean unlocked = runesilver && LastLevel.has(player);
            stack.getEnchantments().entrySet().forEach(one -> showLimit(lines, one.getKey(), one.getIntValue(),
                    Runesilver.limit(player, stack, one.getKey()), unlocked ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY));
            if (runesilver) {
                lines.removeIf(EnchantmentTooltips::countsWins);
                lines.addAll(Math.min(1, lines.size()), linesFor(stack, unlocked));
            }
        });
    }

    private static List<Component> linesFor(ItemStack stack, boolean unlocked) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("spellbeasts.runesilver.potential", unlocked
                ? Component.translatable("spellbeasts.runesilver.unlocked").withStyle(ChatFormatting.GOLD)
                : Component.translatable("spellbeasts.runesilver.locked")).withStyle(ChatFormatting.GRAY));
        if (Runes.isRuned(stack)) {
            lines.add(Component.translatable("spellbeasts.runesilver.runed").withStyle(ChatFormatting.GRAY));
        }
        if (Runesilver.hasBothMiningEnchantments(stack)) {
            lines.add(Component.translatable("spellbeasts.runesilver.sneak").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private static void showLimit(List<Component> lines, Holder<Enchantment> enchantment, int level, int limit, ChatFormatting color) {
        // Nothing to say about Mending or a curse: they only have one level.
        int index = limit == 1 ? -1 : lines.indexOf(Enchantment.getFullname(enchantment, level));
        if (index < 0) {
            return;
        }
        MutableComponent shown = lines.get(index).copy();
        if (level == 1 && enchantment.value().getMaxLevel() == 1) {
            // The game leaves this number out.
            shown.append(" ").append(numeral(1));
        }
        // Someone else's gear can be past what this player can reach.
        lines.set(index, Component.translatable("spellbeasts.enchantment.out_of", shown,
                numeral(Math.max(level, limit)).withStyle(color)).withStyle(ChatFormatting.DARK_GRAY));
    }

    private static MutableComponent numeral(int level) {
        return Component.translatable("enchantment.level." + level);
    }

    /** The line of the base mod about the rune. */
    private static boolean countsWins(Component line) {
        return line.getContents() instanceof TranslatableContents text && text.getKey().startsWith("spellbeasts.rune.");
    }

    private EnchantmentTooltips() {
    }
}

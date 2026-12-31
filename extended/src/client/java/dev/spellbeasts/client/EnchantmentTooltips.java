package dev.spellbeasts.client;

import dev.spellbeasts.runesilver.LastLevel;
import dev.spellbeasts.runesilver.Runesilver;
import java.util.List;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Shows every enchantment on gear out of the highest level that the player can reach with it, such as Sharpness V / VI. Runesilver
 * also says whether its max potential is unlocked, and that Silk Touch beside Fortune needs sneaking.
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
                // Right below the name.
                lines.add(Math.min(1, lines.size()), Component.translatable("spellbeasts.runesilver.potential", unlocked
                        ? Component.translatable("spellbeasts.runesilver.unlocked").withStyle(ChatFormatting.GOLD)
                        : Component.translatable("spellbeasts.runesilver.locked")).withStyle(ChatFormatting.GRAY));
            }
            if (Runesilver.hasBothMiningEnchantments(stack)) {
                stack.getEnchantments().keySet().stream().filter(one -> one.is(Enchantments.SILK_TOUCH)).forEach(silkTouch ->
                        lines.replaceAll(line -> line.equals(Enchantment.getFullname(silkTouch, 1))
                                ? Component.translatable("spellbeasts.runesilver.sneak", line).withStyle(ChatFormatting.DARK_GRAY) : line));
            }
        });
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

    private EnchantmentTooltips() {
    }
}

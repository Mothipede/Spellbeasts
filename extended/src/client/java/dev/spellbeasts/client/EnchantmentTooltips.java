package dev.spellbeasts.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spellbeasts.runesilver.EnchantmentStats;
import dev.spellbeasts.runesilver.LastLevel;
import dev.spellbeasts.runesilver.Runesilver;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;

/**
 * The tooltip of enchanted gear. Below the name comes the max potential of runesilver and the rune, then a list of the enchantments, each
 * out of the highest level that the player can reach with it, such as Sharpness V / VI. While a key is held it also says what each one does.
 */
final class EnchantmentTooltips {
    private static final KeyMapping STATS = new KeyMapping("key.spellbeasts.enchantment_stats", InputConstants.KEY_H, KeyMapping.Category.INVENTORY);

    /** With more enchantments than this, only they are shown with the stats: the rest wouldn't fit on the screen. */
    private static final int MOST_WITH_ALL = 6;

    static void register() {
        KeyMappingHelper.registerKeyMapping(STATS);
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            Player player = Minecraft.getInstance().player;
            if (player == null || stack.is(Items.ENCHANTED_BOOK)) {
                return;
            }
            boolean unlocked = Runesilver.isGear(stack) && LastLevel.has(player);
            header(stack, lines, unlocked);
            enchantments(player, stack, lines, unlocked);
        });
    }

    /** Right below the name, above the beasts in the item. */
    private static void header(ItemStack stack, List<Component> lines, boolean unlocked) {
        int top = Math.min(1, lines.size());
        lines.stream().filter(line -> key(line).equals("spellbeasts.rune.uses")).findFirst().ifPresent(rune -> {
            lines.remove(rune);
            lines.add(top, rune);
        });
        if (Runesilver.isGear(stack)) {
            lines.add(top, Component.translatable("spellbeasts.runesilver.potential", unlocked
                    ? Component.translatable("spellbeasts.runesilver.unlocked").withStyle(ChatFormatting.GOLD)
                    : Component.translatable("spellbeasts.runesilver.locked")).withStyle(ChatFormatting.GRAY));
        }
    }

    private static void enchantments(Player player, ItemStack stack, List<Component> lines, boolean unlocked) {
        boolean withStats = isHeld();
        int first = Integer.MAX_VALUE;
        int last = -1;
        Set<String> explained = new HashSet<>();
        for (var one : stack.getEnchantments().entrySet()) {
            Holder<Enchantment> enchantment = one.getKey();
            int level = one.getIntValue();
            int index = lines.indexOf(Enchantment.getFullname(enchantment, level));
            if (index < 0) {
                // Hidden by a component of the item.
                continue;
            }
            first = Math.min(first, index);
            // Those below it move down a line when stats go in between.
            last = Math.max(last, index);
            MutableComponent line = Component.literal(" ").append(outOfLimit(lines.get(index), enchantment, level,
                    Runesilver.limit(player, stack, enchantment), unlocked));
            Component stats = EnchantmentStats.describe(stack, enchantment, level);
            if (stats != null) {
                enchantment.value().getEffects(EnchantmentEffectComponents.ATTRIBUTES)
                        .forEach(effect -> explained.add(effect.attribute().value().getDescriptionId()));
                if (withStats) {
                    // On a line of its own, or the game would break it in the middle.
                    lines.add(index + 1, Component.literal("   ").append(stats).withStyle(ChatFormatting.DARK_GREEN));
                    last = Math.max(last, index) + 1;
                }
            }
            lines.set(index, line);
        }
        if (last < 0) {
            return;
        }
        if (Runesilver.hasBothMiningEnchantments(stack)) {
            lines.add(last + 1, Component.translatable("spellbeasts.runesilver.sneak").withStyle(ChatFormatting.GRAY));
            lines.add(last + 1, CommonComponents.EMPTY);
        }
        lines.add(first, Component.translatable("spellbeasts.enchantment.list").withStyle(ChatFormatting.GRAY));
        lines.add(first, CommonComponents.EMPTY);
        removeAttributes(lines, explained);
        if (withStats && stack.getEnchantments().size() > MOST_WITH_ALL) {
            Component name = lines.getFirst();
            // Without the empty line and the heading above it.
            List<Component> list = List.copyOf(lines.subList(first + 2, last + 3));
            lines.clear();
            lines.add(name);
            lines.addAll(list);
            return;
        }
        if (!withStats && !STATS.isUnbound()) {
            lines.add(CommonComponents.EMPTY);
            lines.add(Component.translatable("spellbeasts.enchantment.hold", STATS.getTranslatedKeyMessage()).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static Component outOfLimit(Component name, Holder<Enchantment> enchantment, int level, int limit, boolean unlocked) {
        // Nothing to add to Mending or a curse: they only have one level.
        if (limit == 1) {
            return name;
        }
        MutableComponent shown = name.copy();
        if (level == 1 && enchantment.value().getMaxLevel() == 1) {
            // The game leaves this number out.
            shown.append(" ").append(numeral(1));
        }
        // Someone else's gear can be past what this player can reach.
        return Component.translatable("spellbeasts.enchantment.out_of", shown, numeral(Math.max(level, limit))
                .withStyle(unlocked ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY)).withStyle(ChatFormatting.DARK_GRAY);
    }

    private static MutableComponent numeral(int level) {
        return Component.translatable("enchantment.level." + level);
    }

    /** Takes out what the game lists for enchantments, such as Mining Efficiency, because their stats say it better. A heading left without lines goes too. */
    private static void removeAttributes(List<Component> lines, Set<String> attributes) {
        lines.removeIf(line -> line.getContents() instanceof TranslatableContents text && text.getKey().startsWith("attribute.modifier.")
                && text.getArgs().length > 1 && text.getArgs()[1] instanceof Component attribute && attributes.contains(key(attribute)));
        for (int i = lines.size() - 1; i > 0; i--) {
            boolean empty = i == lines.size() - 1 || !isAttribute(lines.get(i + 1));
            if (key(lines.get(i)).startsWith("item.modifiers.") && empty) {
                lines.remove(i);
                if (lines.get(i - 1).getString().isEmpty()) {
                    lines.remove(i - 1);
                    i--;
                }
            }
        }
    }

    /** Also the green lines for the damage and speed of a weapon, which start with a space. */
    private static boolean isAttribute(Component line) {
        return key(line).startsWith("attribute.modifier.")
                || line.getSiblings().stream().anyMatch(part -> key(part).startsWith("attribute.modifier."));
    }

    /** The key of its text, or nothing. */
    private static String key(Component line) {
        return line.getContents() instanceof TranslatableContents text ? text.getKey() : "";
    }

    /** The game doesn't follow key mappings while a screen is open. */
    private static boolean isHeld() {
        InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(STATS);
        return !STATS.isUnbound() && key.getType() == InputConstants.Type.KEYBOARD && InputConstants.isKeyDown(key.getValue());
    }

    private EnchantmentTooltips() {
    }
}

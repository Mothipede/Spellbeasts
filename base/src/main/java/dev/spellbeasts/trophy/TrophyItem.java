package dev.spellbeasts.trophy;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/** A trophy in a hand. It is called after its beast. */
public final class TrophyItem extends BlockItem {
    public TrophyItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        Trophy trophy = Trophies.in(stack);
        return trophy == null ? super.getName(stack) : trophy.name();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        Trophy trophy = Trophies.in(stack);
        if (trophy != null) {
            trophy.win().ifPresent(win -> lines.accept(
                    Component.translatable("spellbeasts.trophy.win", win.player(), win.day()).withStyle(ChatFormatting.GRAY)));
        }
    }
}

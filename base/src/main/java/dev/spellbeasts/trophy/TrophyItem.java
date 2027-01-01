package dev.spellbeasts.trophy;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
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
}

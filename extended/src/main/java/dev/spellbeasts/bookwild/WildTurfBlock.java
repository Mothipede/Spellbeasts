package dev.spellbeasts.bookwild;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.SpreadingSnowyBlock;

/** Grass of the Rune Wilds, with the game's own rules for grass: in the light it spreads over Wild Soil, and under something solid it turns back into it. */
final class WildTurfBlock extends SpreadingSnowyBlock {
    WildTurfBlock(Properties properties) {
        super(properties, BuiltInRegistries.BLOCK.getResourceKey(BookwildBlocks.PAPER_SOIL).orElseThrow());
    }
}

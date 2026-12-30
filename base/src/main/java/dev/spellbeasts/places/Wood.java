package dev.spellbeasts.places;

import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The wood that people find where they build. */
record Wood(Block log, Block bark, Block planks, Block stairs, Block slab, Block fence, Block trapdoor, Block leaves) {
    private static final Wood OAK = new Wood(Blocks.OAK_LOG, Blocks.OAK_WOOD, Blocks.OAK_PLANKS, Blocks.OAK_STAIRS,
            Blocks.OAK_SLAB, Blocks.OAK_FENCE, Blocks.OAK_TRAPDOOR, Blocks.OAK_LEAVES);
    private static final Wood SPRUCE = new Wood(Blocks.SPRUCE_LOG, Blocks.SPRUCE_WOOD, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_STAIRS,
            Blocks.SPRUCE_SLAB, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_TRAPDOOR, Blocks.SPRUCE_LEAVES);
    private static final Wood BIRCH = new Wood(Blocks.BIRCH_LOG, Blocks.BIRCH_WOOD, Blocks.BIRCH_PLANKS, Blocks.BIRCH_STAIRS,
            Blocks.BIRCH_SLAB, Blocks.BIRCH_FENCE, Blocks.BIRCH_TRAPDOOR, Blocks.BIRCH_LEAVES);
    private static final Wood ACACIA = new Wood(Blocks.ACACIA_LOG, Blocks.ACACIA_WOOD, Blocks.ACACIA_PLANKS, Blocks.ACACIA_STAIRS,
            Blocks.ACACIA_SLAB, Blocks.ACACIA_FENCE, Blocks.ACACIA_TRAPDOOR, Blocks.ACACIA_LEAVES);
    private static final Wood DARK_OAK = new Wood(Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_WOOD, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_STAIRS,
            Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_FENCE, Blocks.DARK_OAK_TRAPDOOR, Blocks.DARK_OAK_LEAVES);

    static Wood of(Holder<Biome> biome) {
        if (biome.is(BiomeTags.IS_SAVANNA)) {
            return ACACIA;
        }
        if (biome.is(BiomeTags.IS_TAIGA) || biome.value().getBaseTemperature() < 0.2F) {
            return SPRUCE;
        }
        if (biome.is(Biomes.BIRCH_FOREST) || biome.is(Biomes.OLD_GROWTH_BIRCH_FOREST)) {
            return BIRCH;
        }
        return biome.is(Biomes.DARK_FOREST) ? DARK_OAK : OAK;
    }
}

package dev.spellbeasts.bookwild;

import dev.spellbeasts.Spellbeasts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/** Bits shared by the small sights and the places outside: loot containers, shelves, lights. */
public final class Finds {
    /** Chests on the bed of an ink lake: the best, because you have to feel for them. */
    static final ResourceKey<LootTable> INK_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/bookwild_ink"));

    static final BlockState HANGING_LANTERN = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);

    private Finds() {
    }

    /** Places a container that rolls its loot when first opened. */
    static void container(WorldGenLevel level, BlockPos pos, BlockState state, ResourceKey<LootTable> loot, RandomSource random) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        RandomizableContainer.setBlockEntityLootTable(level, random, pos, loot);
    }

    static BlockState shelf(Direction facing) {
        return Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(ChiseledBookShelfBlock.FACING, facing);
    }
}

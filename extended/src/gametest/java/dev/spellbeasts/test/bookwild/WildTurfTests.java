package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.bookwild.BookwildBlocks;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Golden Turf and Crimson Moss grow like the game's grass, but on Wild Soil. */
public final class WildTurfTests {
    private static final List<Block> KINDS = List.of(BookwildBlocks.PAPER_TURF, BookwildBlocks.CRIMSON_MOSS);
    private static final int OFTEN = 400;

    private static void grow(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(pos);
        for (int i = 0; i < OFTEN; i++) {
            level.getBlockState(at).randomTick(level, at, level.getRandom());
        }
    }

    @GameTest
    public void itSpreadsOverWildSoilOnly(GameTestHelper helper) {
        for (int i = 0; i < KINDS.size(); i++) {
            int z = 1 + 4 * i;
            helper.setBlock(new BlockPos(2, 1, z), KINDS.get(i));
            helper.setBlock(new BlockPos(3, 1, z), BookwildBlocks.PAPER_SOIL);
            helper.setBlock(new BlockPos(1, 1, z), Blocks.DIRT);
            helper.setBlock(new BlockPos(2, 3, z), Blocks.GLOWSTONE);
        }
        helper.runAfterDelay(10, () -> {
            for (int i = 0; i < KINDS.size(); i++) {
                int z = 1 + 4 * i;
                grow(helper, new BlockPos(2, 1, z));
                helper.assertBlockPresent(KINDS.get(i), new BlockPos(3, 1, z));
                helper.assertBlockPresent(Blocks.DIRT, new BlockPos(1, 1, z));
            }
            helper.succeed();
        });
    }

    @GameTest
    public void underSomethingSolidItTurnsBackIntoSoil(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        for (Block kind : KINDS) {
            helper.setBlock(at, kind);
            helper.setBlock(at.above(), Blocks.STONE);
            grow(helper, at);
            helper.assertBlockPresent(BookwildBlocks.PAPER_SOIL, at);
        }
        helper.succeed();
    }
}

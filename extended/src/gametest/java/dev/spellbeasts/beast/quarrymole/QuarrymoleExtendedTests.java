package dev.spellbeasts.beast.quarrymole;

import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** What Extended adds to {@link QuarrymoleTests}. */
public final class QuarrymoleExtendedTests {
    // What it leaves behind

    @GameTest
    public void twentyFourStonesCallIt(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.hold(player, Items.IRON_PICKAXE);
        BlockPos pos = Fixtures.middleBlock().east();
        for (int i = 0; i < MinedStone.ENOUGH; i++) {
            helper.assertFalse(MinedStone.hasMinedEnough(player), "Too soon, after " + i);
            helper.setBlock(pos, Blocks.OAK_PLANKS);
            player.gameMode.destroyBlock(helper.absolutePos(pos));
            helper.setBlock(pos, Blocks.DEEPSLATE);
            player.gameMode.destroyBlock(helper.absolutePos(pos));
        }
        helper.assertTrue(MinedStone.hasMinedEnough(player), "24 blocks of stone are enough");
        Fixtures.leave(player);
        helper.succeed();
    }

    // Helping
}

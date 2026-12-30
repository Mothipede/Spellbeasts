package dev.spellbeasts.test;

import dev.spellbeasts.test.ExtendedTestMod.TestPower;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** Powers that break more than one block. The test beast mines what is below the block. */
public final class ExtraBlocksTests {
    private static final BlockPos TOP = new BlockPos(4, 7, 4);

    @GameTest
    public void minesFourATickAndNeverSetsOffItself(GameTestHelper helper) {
        ServerPlayer player = miner(helper);
        TestPower.depth = 5;
        player.gameMode.destroyBlock(helper.absolutePos(TOP));
        // Back to normal at once, for the other tests. It also shows whether a later tick calls the power again: then the
        // block below the last one would go as well.
        TestPower.depth = 1;
        assertStanding(helper, 2);
        helper.runAfterDelay(4, () -> {
            assertStanding(helper, 1);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void stopsWhenTheToolIsPutAway(GameTestHelper helper) {
        ServerPlayer player = miner(helper);
        TestPower.depth = 5;
        player.gameMode.destroyBlock(helper.absolutePos(TOP));
        TestPower.depth = 1;
        player.setItemInHand(InteractionHand.MAIN_HAND, Items.STICK.getDefaultInstance());
        helper.runAfterDelay(4, () -> {
            assertStanding(helper, 2);
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void offWhileSneakingAndWithoutMobGriefing(GameTestHelper helper) {
        ServerPlayer player = miner(helper);
        player.setShiftKeyDown(true);
        player.gameMode.destroyBlock(helper.absolutePos(TOP));
        assertStanding(helper, 6);
        player.setShiftKeyDown(false);
        GameRules rules = helper.getLevel().getGameRules();
        rules.set(GameRules.MOB_GRIEFING, false, helper.getLevel().getServer());
        player.gameMode.destroyBlock(helper.absolutePos(TOP.below()));
        rules.set(GameRules.MOB_GRIEFING, true, helper.getLevel().getServer());
        assertStanding(helper, 5);
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void leavesOutWhatTheToolCantHarvest(GameTestHelper helper) {
        ServerPlayer player = miner(helper);
        // Too hard for iron.
        helper.setBlock(TOP.below(), Blocks.OBSIDIAN);
        player.gameMode.destroyBlock(helper.absolutePos(TOP));
        helper.assertBlockPresent(Blocks.OBSIDIAN, TOP.below());
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest
    public void leavesTheLastUseOfTheTool(GameTestHelper helper) {
        ServerPlayer player = miner(helper);
        ItemStack pickaxe = player.getMainHandItem();
        pickaxe.setDamageValue(pickaxe.getMaxDamage() - 3);
        TestPower.depth = 5;
        TestPower.savesDurability = false;
        player.gameMode.destroyBlock(helper.absolutePos(TOP));
        TestPower.depth = 1;
        TestPower.savesDurability = true;
        // One more block by the power, and the player's own.
        assertStanding(helper, 5);
        helper.assertValueEqual(player.getMainHandItem().getMaxDamage() - player.getMainHandItem().getDamageValue(), 1, "uses left");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** A player with the test beast in an iron pickaxe, and a stone column from {@link #TOP} down to 1. */
    private static ServerPlayer miner(GameTestHelper helper) {
        for (int y = 1; y <= TOP.getY(); y++) {
            helper.setBlock(TOP.atY(y), Blocks.STONE);
        }
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(-1, 0, 0));
        player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_PICKAXE, ExtendedTestMod.testBeast, 3));
        return player;
    }

    /** Checks that the column still reaches exactly this high. */
    private static void assertStanding(GameTestHelper helper, int height) {
        for (int y = 1; y <= TOP.getY(); y++) {
            helper.assertBlockPresent(y <= height ? Blocks.STONE : Blocks.AIR, TOP.atY(y));
        }
    }
}

package dev.spellbeasts.beast.mockmonkey;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.item.BeastTrophies;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** What Extended adds to {@link MockmonkeyTests}. */
public final class MockmonkeyExtendedTests {
    @GameTest(structure = MockmonkeyTests.ARENA)
    public void onlyTheLastOneGivesATrophy(GameTestHelper helper) {
        ServerPlayer player = MockmonkeyTests.arena(helper);
        Fixtures.hold(player, Items.IRON_SWORD);
        List<Mockmonkey> troop = MockmonkeyTests.troop(helper, 3);
        for (int i = 0; i < 2; i++) {
            helper.assertTrue(troop.stream().noneMatch(Mockmonkey::holdsPower), "Nobody holds it yet");
            Fixtures.kill(player, troop.get(i));
            helper.assertValueEqual(player.getInventory().countItem(BeastTrophies.ITEM), 0, "trophies while one is left");
        }
        Fixtures.kill(player, troop.get(2));
        helper.assertValueEqual(player.getInventory().countItem(BeastTrophies.ITEM), 1, "trophies");
        MockmonkeyTests.done(helper, player);
    }

    // The helper

    @GameTest(structure = MockmonkeyTests.ARENA)
    public void theyOnlyLiveWhereThreePerchesAre(GameTestHelper helper) {
        ServerPlayer player = MockmonkeyTests.arena(helper);
        BlockPos ground = helper.absolutePos(BlockPos.containing(MockmonkeyTests.CENTRE));
        MockmonkeyTests.perch(helper, 8, 8);
        MockmonkeyTests.perch(helper, 16, 8);
        // Too low, and too far away.
        helper.setBlock(14, 3, 14, Blocks.OAK_LOG);
        MockmonkeyTests.perch(helper, 23, 23);
        helper.assertFalse(BeastTraits.of(MockmonkeyModule.TYPE).spawns().fits(helper.getLevel(), ground, player), "Two perches aren't enough");
        MockmonkeyTests.perch(helper, 12, 16);
        helper.assertTrue(BeastTraits.of(MockmonkeyModule.TYPE).spawns().fits(helper.getLevel(), ground, player), "Three are");
        MockmonkeyTests.done(helper, player);
    }
}

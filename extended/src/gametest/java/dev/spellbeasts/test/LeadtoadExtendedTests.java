package dev.spellbeasts.test;

import net.minecraft.world.phys.Vec3;
import dev.spellbeasts.beast.BeastEntity;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What Extended adds to {@link LeadtoadTests}. */
public final class LeadtoadExtendedTests {
    // What it leaves, where it lives, and how it helps

    @GameTest
    public void leavesNuggetsAndCream(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD);
        Fixtures.kill(player, LeadtoadTests.leadtoad(helper, MIDDLE));
        helper.assertValueInBetween(3, Fixtures.count(helper, Items.IRON_NUGGET), 7, "iron nuggets");
        helper.assertValueInBetween(1, Fixtures.count(helper, Items.MAGMA_CREAM), 2, "magma cream");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(maxTicks = 100, skyAccess = true)
    public void itHurriesWhenItsTargetIsFar(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(7.5, 2, 7.5));
        BeastEntity toad = LeadtoadTests.spawnAgainst(helper, player, 1);
        double[] fastest = {0};
        Vec3[] before = {toad.position()};
        helper.onEachTick(() -> {
            fastest[0] = Math.max(fastest[0], toad.position().subtract(before[0]).horizontalDistance());
            before[0] = toad.position();
            if (toad.distanceTo(player) < 7) {
                // 4.6 blocks a second: a player walks 4.3 and sprints 5.6.
                helper.assertTrue(fastest[0] > 4.3 / 20 && fastest[0] < 5.6 / 20, "Its speed was " + fastest[0] * 20);
                toad.discard();
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(maxTicks = 700, skyAccess = true)
    public void belowLevelThreeItNeverHopsHigh(GameTestHelper helper) {
        LeadtoadTests.assertNoHighHop(helper, 2);
    }
}

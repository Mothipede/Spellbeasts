package dev.spellbeasts.beast.gravemare;

import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** What Extended adds to {@link GravemareTests}. */
public final class GravemareExtendedTests {
    /** The game would save it with its rider, and then there would be two. */
    @GameTest(structure = GravemareTests.ARENA, maxTicks = 600)
    public void nobodyRidesABorrowedOne(GameTestHelper helper) {
        ServerPlayer player = GravemareTests.arena(helper, GravemareTests.BESIDE);
        Gravemare mare = GravemareTests.mare(helper, player, GravemareTests.CENTRE, 3);
        ExtendedFixtures.borrow(mare);
        int[] rested = {0};
        helper.onEachTick(() -> {
            player.setHealth(player.getMaxHealth());
            GravemareTests.touch(player, mare);
            helper.assertFalse(player.isPassenger(), "Nobody should get on");
            boolean rears = mare.currentAttack() == Gravemare.REAR;
            rested[0] += rears ? 1 : 0;
            if (!rears && rested[0] > Gravemare.REAR.windUp() + Gravemare.REAR.active()) {
                // It has hung its head and got up again.
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }
}

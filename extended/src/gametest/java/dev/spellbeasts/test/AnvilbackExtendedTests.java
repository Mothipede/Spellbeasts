package dev.spellbeasts.test;

import dev.spellbeasts.beast.anvilback.Anvilback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What Extended adds to {@link AnvilbackTests}. */
public final class AnvilbackExtendedTests {
    // What it leaves, and how it helps

    @GameTest
    public void leavesIron(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Anvilback beast = AnvilbackTests.anvilback(helper, MIDDLE);
        Fixtures.kill(player, beast);
        helper.assertTrue(Fixtures.count(helper, Items.IRON_INGOT) > 0, "iron is missing");
        Fixtures.leave(player);
        helper.succeed();
    }
}

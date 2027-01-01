package dev.spellbeasts.test;

import dev.spellbeasts.beast.razorback.RazorbackModule;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What Extended adds to {@link RazorbackTests}. */
public final class RazorbackExtendedTests {
    @GameTest
    public void leavesMeatAndLeather(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        Fixtures.hold(player, Items.IRON_SWORD);
        Fixtures.kill(player, Fixtures.beast(helper, RazorbackModule.TYPE, 3, MIDDLE.add(1, 0, 0)));
        int meat = Fixtures.count(helper, Items.PORKCHOP);
        helper.assertTrue(meat >= 2 && meat <= 4, "Expected 2 to 4 porkchops, got " + meat);
        helper.assertTrue(Fixtures.count(helper, Items.LEATHER) >= 1, "No leather");
        Fixtures.leave(player);
        helper.succeed();
    }
}

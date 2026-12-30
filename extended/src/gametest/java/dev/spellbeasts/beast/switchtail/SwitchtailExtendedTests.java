package dev.spellbeasts.beast.switchtail;

import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** What Extended adds to {@link SwitchtailTests}. */
public final class SwitchtailExtendedTests {
    @GameTest
    public void itLeavesEssence(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        Fixtures.kill(player, Fixtures.beast(helper, SwitchtailModule.TYPE, 3, Fixtures.MIDDLE.add(1, 0, 0)));
        helper.assertTrue(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE) >= 4, "Too little essence");
        Fixtures.leave(player);
        helper.succeed();
    }
}

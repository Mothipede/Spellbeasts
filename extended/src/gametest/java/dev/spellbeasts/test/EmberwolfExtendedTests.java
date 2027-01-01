package dev.spellbeasts.test;

import dev.spellbeasts.beast.emberwolf.Emberwolf;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.item.BeastTrophies;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** What Extended adds to {@link EmberwolfTests}. */
public final class EmberwolfExtendedTests {
    @GameTest(structure = EmberwolfTests.ARENA)
    public void aKillMakesAnotherTheLeader(GameTestHelper helper) {
        ServerPlayer player = EmberwolfTests.arena(helper);
        Fixtures.hold(player, Items.IRON_SWORD);
        List<Emberwolf> pack = EmberwolfTests.pack(helper, 3);
        for (int left = 3; left > 0; left--) {
            Fixtures.kill(player, EmberwolfTests.leader(pack));
            pack.removeIf(wolf -> !wolf.isAlive());
            helper.assertValueEqual(pack.size(), left, "wolves left");
            helper.assertValueEqual(EmberwolfTests.leader(pack).getMaxHealth(), Fixtures.healthOf(EmberwolfModule.TYPE), "health a leader can have");
            helper.assertTrue(EmberwolfTests.leader(pack).getHealth() < 42.01F, "The new leader isn't healed");
        }
        Fixtures.kill(player, EmberwolfTests.leader(pack));
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(structure = EmberwolfTests.ARENA)
    public void aPackmateGivesNoTrophy(GameTestHelper helper) {
        ServerPlayer player = EmberwolfTests.arena(helper);
        Fixtures.hold(player, Items.IRON_SWORD);
        List<Emberwolf> pack = EmberwolfTests.pack(helper, 2);
        Fixtures.kill(player, pack.getLast());
        helper.assertValueEqual(player.getInventory().countItem(BeastTrophies.ITEM), 0, "trophies for a packmate");
        helper.assertTrue(EmberwolfTests.leader(pack).isAlive() && !EmberwolfTests.leader(pack).isSoaked(), "The others fight on");
        Fixtures.leave(player);
        helper.succeed();
    }
}

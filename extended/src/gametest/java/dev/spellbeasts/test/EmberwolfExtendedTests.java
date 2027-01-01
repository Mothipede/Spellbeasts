package dev.spellbeasts.test;

import dev.spellbeasts.beast.ExtendedPoses;
import dev.spellbeasts.beast.emberwolf.Emberwolf;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.ExtendedItems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What Extended adds to {@link EmberwolfTests}. */
public final class EmberwolfExtendedTests {
    @GameTest(structure = EmberwolfTests.ARENA)
    public void aColdKillPassesThePowerOn(GameTestHelper helper) {
        ServerPlayer player = EmberwolfTests.arena(helper);
        Fixtures.hold(player, Items.IRON_SWORD);
        List<Emberwolf> pack = EmberwolfTests.pack(helper, 3);
        for (int left = 3; left > 0; left--) {
            Fixtures.kill(player, EmberwolfTests.leader(pack));
            pack.removeIf(wolf -> !wolf.isAlive());
            helper.assertValueEqual(pack.size(), left, "wolves left");
            helper.assertValueEqual(EmberwolfTests.leader(pack).getMaxHealth(), Fixtures.healthOf(EmberwolfModule.TYPE), "health a leader can have");
            helper.assertTrue(EmberwolfTests.leader(pack).getHealth() < 42.01F, "The new leader isn't healed");
            helper.assertValueEqual(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE), 0, "essence while the power lives on");
        }
        Fixtures.kill(player, EmberwolfTests.leader(pack));
        helper.assertTrue(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE) >= 4, "The last one leaves essence");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(structure = EmberwolfTests.ARENA, maxTicks = 60)
    public void aHotKillSendsTheRestRunning(GameTestHelper helper) {
        ServerPlayer player = EmberwolfTests.arena(helper);
        ItemStack sword = ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        List<Emberwolf> pack = EmberwolfTests.pack(helper, 2);
        Emberwolf leader = pack.getFirst();
        leader.setTarget(player);
        // Close to the player, so that there is room to run.
        List<Emberwolf> others = pack.subList(1, pack.size());
        others.forEach(wolf -> wolf.snapTo(player.getX() + 2, player.getY(), player.getZ()));
        Fixtures.kill(player, leader);
        helper.assertValueEqual(BeastItems.level(sword, EmberwolfModule.TYPE.id()), 2, "level in the sword");
        helper.runAfterDelay(45, () -> {
            for (Emberwolf wolf : others) {
                helper.assertTrue(wolf.isSoaked() && !wolf.isLeader() && wolf.getTarget() == null, "It should have given up");
                helper.assertFalse(wolf.shouldBeSaved(), "It is as good as gone");
                helper.assertTrue(wolf.distanceTo(player) > 5, "It ran only " + wolf.distanceTo(player) + " blocks away");
            }
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = EmberwolfTests.ARENA)
    public void aBookCatchesOnlyTheLeader(GameTestHelper helper) {
        EmberwolfTests.floor(helper);
        List<Emberwolf> pack = EmberwolfTests.pack(helper, 2);
        // Weak enough for a book.
        pack.forEach(wolf -> wolf.setHealth(1));
        Emberwolf mate = pack.getLast();
        helper.assertTrue(ExtendedPoses.catchInBook(mate) == null && mate.isAlive(), "A packmate has nothing for a book");
        helper.assertTrue(ExtendedPoses.catchInBook(EmberwolfTests.leader(pack)) != null, "The leader fits");
        helper.assertTrue(mate.isSoaked() && !mate.isLeader() && !mate.shouldBeSaved(), "The others should run");
        helper.succeed();
    }

    @GameTest(structure = EmberwolfTests.ARENA)
    public void aPackmateHoldsNoPower(GameTestHelper helper) {
        ServerPlayer player = EmberwolfTests.arena(helper);
        ItemStack sword = ExtendedFixtures.hold(player, Items.IRON_SWORD, true);
        List<Emberwolf> pack = EmberwolfTests.pack(helper, 2);
        Fixtures.kill(player, pack.getLast());
        helper.assertFalse(BeastItems.hasBeasts(sword), "Only the leader goes into the sword");
        helper.assertValueEqual(Fixtures.count(helper, ExtendedItems.BEAST_ESSENCE), 0, "essence");
        helper.assertTrue(EmberwolfTests.leader(pack).isAlive() && !EmberwolfTests.leader(pack).isSoaked(), "The others fight on");
        Fixtures.leave(player);
        helper.succeed();
    }
}

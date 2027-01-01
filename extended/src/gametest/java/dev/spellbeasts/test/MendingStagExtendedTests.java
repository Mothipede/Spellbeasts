package dev.spellbeasts.test;

import dev.spellbeasts.beast.mendingstag.MendingHind;
import dev.spellbeasts.beast.mendingstag.MendingStag;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Items;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

/** What Extended adds to {@link MendingStagTests}. */
public final class MendingStagExtendedTests {
    @GameTest(maxTicks = 200)
    public void hindsLeaveWithTheirStag(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        MendingStag stag = MendingStagTests.stag(helper, MIDDLE.add(1, 0, 0));
        MendingHind hind = MendingStagTests.hind(helper, stag, MIDDLE.add(0, 0, 2));
        MendingHind other = MendingStagTests.hind(helper, stag, MIDDLE.add(0, 0, -2));
        other.kill(helper.getLevel());
        helper.assertTrue(other.isRemoved(), "/kill should remove even a hind");
        helper.assertTrue(helper.getEntities(EntityTypes.ITEM).isEmpty(), "Hinds drop nothing");
        Fixtures.kill(player, stag);
        helper.assertValueInBetween(1, Fixtures.count(helper, Items.LEATHER), 3, "leather");
        helper.assertFalse(hind.isRemoved(), "She needs a moment to notice");
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(hind.isRemoved(), "She should have left");
            Fixtures.leave(player);
            helper.succeed();
        });
    }
}

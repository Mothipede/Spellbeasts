package dev.spellbeasts.test;

import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.beast.goldwing.Goldwing;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.item.BoundBeast;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** What Extended adds to {@link GoldwingTests}. */
public final class GoldwingExtendedTests {
    /** One that the Keymaster has pulled out of an item fights, but it isn't saved, so it must not hold anyone's things. */
    @GameTest(maxTicks = 60)
    public void aBorrowedBirdFightsButNeverSteals(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = GoldwingTests.rich(helper, Items.DIAMOND, 5);
        Goldwing bird = GoldwingTests.bird(helper, 3, GoldwingTests.IN_THE_AIR);
        ExtendedBeast.of(bird).pullOut(new BoundBeast(GoldwingModule.TYPE, 3), 1);
        helper.assertTrue(bird.canAttack(player), "It should fight");
        GoldwingTests.begin(bird, player, "swoop");
        helper.runAfterDelay(35, () -> {
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "The dive should have hurt");
            helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 5, "diamonds left");
            GoldwingTests.finish(helper, player, bird);
        });
    }
}

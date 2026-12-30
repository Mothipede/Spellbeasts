package dev.spellbeasts.beast;

import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.power.Weapon;
import dev.spellbeasts.test.ExtendedFixtures;
import dev.spellbeasts.test.Fixtures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** A fighter remembers the hot weapon that hit it, but not for ever. */
public final class HotWeaponTests {

    @GameTest(maxTicks = 340)
    public void isForgottenAfterFifteenSeconds(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE.add(2, 0, 0));
        // Stands still, but its clocks run.
        BeastEntity wolf = helper.spawnWithNoFreeWill(EmberwolfModule.TYPE.entity(), Fixtures.MIDDLE);
        HotHits.remember(wolf, new Weapon(player, ExtendedFixtures.hold(player, Items.IRON_SWORD, true), null));
        helper.runAfterDelay(290, () -> helper.assertTrue(HotHits.recent(wolf) != null, "A burning beast still belongs to it"));
        helper.runAfterDelay(310, () -> {
            helper.assertTrue(HotHits.recent(wolf) == null, "It is let go after 300 ticks");
            wolf.discard();
            Fixtures.leave(player);
            helper.succeed();
        });
    }
}

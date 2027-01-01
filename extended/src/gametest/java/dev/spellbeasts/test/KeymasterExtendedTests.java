package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Keymaster;
import dev.spellbeasts.gate.GateModule;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;

/** What Extended adds to {@link KeymasterTests}. */
public final class KeymasterExtendedTests {
    @GameTest
    public void heLeavesAPieceOfTheGateKeyBesideTheCageKey(GameTestHelper helper) {
        Keymaster keymaster = KeymasterTests.keymaster(helper, MIDDLE.add(0, 0, -2));
        keymaster.keepHold();
        ServerPlayer player = Fixtures.player(helper, MIDDLE.add(0, 0, 2));
        BinderTests.inPeaceful(helper, () -> {
            KeymasterTests.beat(player, keymaster);
            return null;
        });
        for (Item item : new Item[] {GateModule.KEY_FRAGMENT, BinderModule.CAGE_KEY}) {
            long dropped = KeymasterTests.near(helper, ItemEntity.class).stream().filter(drop -> drop.getItem().is(item)).count();
            helper.assertValueEqual(dropped, 1L, "drops of " + item);
        }
        Fixtures.leave(player);
        helper.succeed();
    }
}

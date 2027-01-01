package dev.spellbeasts.test;

import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.item.ExtendedItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** What Extended adds to {@link CampTests}. */
public final class CampExtendedTests {
    @GameTest
    public void keymastersDropAChainedBook(GameTestHelper helper) {
        CampTests.drops(helper, BinderModule.KEYMASTER, ExtendedItems.CHAINED_BOOK, 40, 40);
    }
}

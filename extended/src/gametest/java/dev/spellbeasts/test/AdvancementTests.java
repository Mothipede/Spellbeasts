package dev.spellbeasts.test;

import static dev.spellbeasts.test.Fixtures.MIDDLE;

import dev.spellbeasts.journal.Deed;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** The advancements of Extended. */
public final class AdvancementTests {
    @GameTest
    public void everyDeedGivesItsAdvancement(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, MIDDLE);
        expect(helper, player, "something_out_there", Deed.TRACKED);
        expect(helper, player, "between_the_lines", Deed.BOOKWILD_ENTERED);
        expect(helper, player, "founder", Deed.FOUNDER_BEATEN);
        Fixtures.leave(player);
        helper.succeed();
    }

    /** Each one the tab shows, so that a file with a mistake doesn't just go missing. */
    @GameTest
    public void everyAdvancementLoads(GameTestHelper helper) {
        for (String name : new String[] {"something_out_there", "rune_key", "between_the_lines", "runesilver", "tablet", "all_tablets", "founder"}) {
            var advancement = helper.getLevel().getServer().getAdvancements().get(id(name));
            helper.assertTrue(advancement != null, "Didn't load: " + name);
            var tree = helper.getLevel().getServer().getAdvancements().tree();
            helper.assertValueEqual(tree.get(advancement).root().holder().id(), id("root"), "the tab of " + name);
            var display = advancement.value().display().orElseThrow();
            for (Component text : new Component[] {display.title(), display.description()}) {
                helper.assertFalse(text.getString().startsWith("advancements."), "No text: " + text.getString());
            }
        }
        helper.succeed();
    }

    private static void expect(GameTestHelper helper, ServerPlayer player, String advancement, Deed deed) {
        helper.assertFalse(Fixtures.has(player, advancement), "Too early for " + advancement);
        deed.done(player);
        helper.assertTrue(Fixtures.has(player, advancement), "Not granted: " + advancement);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("spellbeasts", path);
    }
}

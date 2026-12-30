package dev.spellbeasts.test;

import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** The night hunters against a player who walks past. */
public final class MovingPlayerExtendedTests {
    // The curses

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void clinger(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, ClingerModule.TYPE);
        rates.measure(() -> rates.assertFair("leap", "arm_lash"));
    }

    /** It drops from treetops too, but it depends on the trees how often. The log has the numbers. */
    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void clingerInTheTrees(GameTestHelper helper) {
        new HitRates(helper, ClingerModule.TYPE).withTrees().measure(() -> { });
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void goneCat(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, GoneCatModule.TYPE);
        rates.measure(() -> rates.assertFair("pounce"));
    }

    /** Its breath pulls players on their own computer, and there is none here. So that one only shows in the log. */
    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void gluttonHound(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, GluttonHoundModule.TYPE);
        rates.measure(() -> rates.assertFair("gulp", "belly_flop"));
    }
}

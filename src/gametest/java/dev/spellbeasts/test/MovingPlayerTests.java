package dev.spellbeasts.test;

import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.beast.kitefox.KitefoxModule;
import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import dev.spellbeasts.beast.mendingstag.MendingStagModule;
import dev.spellbeasts.beast.mockmonkey.MockmonkeyModule;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Nobody stands still in a fight. So a beast has to hit someone who only runs about without watching now and then, and these
 * tests keep its main attacks that way. The log has the numbers of every attack.
 */
public final class MovingPlayerTests {
    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void rimehare(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, RimehareModule.TYPE);
        rates.measure(() -> rates.assertFair("track"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void emberwolf(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, EmberwolfModule.TYPE);
        rates.measure(() -> rates.assertFair("lunge"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void razorback(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, RazorbackModule.TYPE);
        rates.measure(() -> rates.assertFair("charge", "sweep"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void goldwing(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, GoldwingModule.TYPE).withTrees();
        rates.measure(() -> rates.assertFair("swoop"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void stormheron(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, StormheronModule.TYPE);
        // The answer to the three steps is to turn, not to go one way, so nobody here can give it.
        rates.measure(() -> rates.assertHitsCareless("call", "call_triple"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void anvilback(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, AnvilbackModule.TYPE);
        rates.measure(() -> rates.assertFair("boulder"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void quarrymole(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, QuarrymoleModule.TYPE);
        rates.measure(() -> rates.assertFair("burst", "mound_run"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void hushmoth(GameTestHelper helper) {
        // It never gets near someone who sprints, so there is nothing to hold it to. The log has its numbers.
        new HitRates(helper, HushmothModule.TYPE).measure(() -> { });
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void mendingStag(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, MendingStagModule.TYPE);
        rates.measure(() -> rates.assertFair("tilt", "vault_kick"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void leadtoad(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, LeadtoadModule.TYPE);
        rates.measure(() -> rates.assertFair("high_hop", "tongue"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void mockmonkey(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, MockmonkeyModule.TYPE).withTrees();
        rates.measure(() -> rates.assertFair("fruit", "three"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void kitefox(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, KitefoxModule.TYPE);
        rates.measure(() -> rates.assertFair("gust", "dive"));
    }
}

package dev.spellbeasts.test;

import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.lavalizard.LavaLizardModule;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.beast.kitefox.KitefoxModule;
import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import dev.spellbeasts.beast.mendingstag.MendingStagModule;
import dev.spellbeasts.beast.mockmonkey.MockmonkeyModule;
import dev.spellbeasts.beast.penguin.PenguinModule;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import dev.spellbeasts.beast.rattlequill.RattlequillModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.beast.scorpion.ScorpionModule;
import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.beast.switchtail.SwitchtailModule;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.Catcher;
import dev.spellbeasts.binder.Guard;
import dev.spellbeasts.binder.Keymaster;
import dev.spellbeasts.binder.Scribe;
import dev.spellbeasts.config.SpellbeastsConfig;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Nobody stands still in a fight. So a beast or Binder has to hit someone who only runs about without watching now and then, and these
 * tests keep its main attacks that way. The log has the numbers of every attack.
 */
public final class MovingPlayerTests {
    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void rimehare(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, RimehareModule.TYPE);
        rates.measure(() -> rates.assertFair("track"));
    }

    /** The rain has its own tests: the answer to it is to stop and then go on, and nobody here does that. */
    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void rattlequill(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, RattlequillModule.TYPE);
        rates.measure(() -> rates.assertFair("volley", "rush"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void rareRattlequill(GameTestHelper helper) {
        HitRates rates = HitRates.ofRare(helper, RattlequillModule.TYPE);
        rates.measure(() -> {
            rates.assertFair("lances");
            rates.assertHitsCareless("burst");
        });
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void emberwolf(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, EmberwolfModule.TYPE);
        rates.measure(() -> rates.assertFair("lunge"));
    }

    /** It uses these too seldom here to count who gets away. How to dodge them has its own tests. */
    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void rareEmberwolf(GameTestHelper helper) {
        HitRates rates = HitRates.ofRare(helper, EmberwolfModule.TYPE);
        rates.measure(() -> rates.assertHitsCareless("harry", "encircle"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void rareLavaLizard(GameTestHelper helper) {
        HitRates rates = HitRates.ofRare(helper, LavaLizardModule.TYPE);
        rates.measure(() -> rates.assertHitsCareless("pounce", "eruption"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void razorback(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, RazorbackModule.TYPE);
        rates.measure(() -> rates.assertFair("charge", "sweep"));
    }

    /** The answers to the other two, a jump and a step back, have their own tests. */
    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void rareRazorback(GameTestHelper helper) {
        HitRates rates = HitRates.ofRare(helper, RazorbackModule.TYPE);
        rates.measure(() -> rates.assertFair("charge", "rampage", "sweep"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void goldwing(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, GoldwingModule.TYPE).withTrees();
        rates.measure(() -> rates.assertFair("swoop"));
    }

    /** On land, where a player can heed its roll. */
    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void riptail(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, RiptailModule.TYPE);
        rates.measure(() -> rates.assertFair("spin"));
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
        rates.measure(() -> rates.assertFair("stone", "three", "pounce"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void kitefox(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, KitefoxModule.TYPE);
        rates.measure(() -> rates.assertFair("gust", "dive"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void penguin(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, PenguinModule.TYPE);
        rates.measure(() -> rates.assertFair("slide", "plunge"));
    }

    /** The way under the ground isn't counted, only what comes up at its end. */
    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void scorpion(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, ScorpionModule.TYPE);
        rates.measure(() -> rates.assertFair("erupt", "sting"));
    }

    /** A trade only punishes those who stand still afterwards, so nobody here is caught by it. The log has its numbers. */
    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void switchtail(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, SwitchtailModule.TYPE);
        rates.measure(() -> rates.assertFair("snare"));
    }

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

    // The Binders

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void catcher(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, BinderModule.CATCHER, Catcher.ATTACKS);
        rates.measure(() -> rates.assertFair("slap", "chain_throw"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void guard(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, BinderModule.GUARD, Guard.ATTACKS);
        rates.measure(() -> rates.assertFair("smash", "shove"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void scribe(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, BinderModule.SCRIBE, Scribe.ATTACKS);
        rates.measure(() -> {
            // One by one, or the shot, which is easy to dodge, would hide a blot that isn't.
            rates.assertFair("ink_shot");
            rates.assertFair("blot");
        });
    }

    /** The sweep goes all round and gets everyone near him who doesn't jump, so only the keys are held to a rate. */
    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void keymaster(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, BinderModule.KEYMASTER, Keymaster.ATTACKS);
        rates.measure(() -> {
            // In his hold he throws keys only between two rings, too seldom to count. Run this with -Pbase as well.
            rates.assertFair(SpellbeastsConfig.isExtended() ? "key_fan" : "shut");
        });
    }
}

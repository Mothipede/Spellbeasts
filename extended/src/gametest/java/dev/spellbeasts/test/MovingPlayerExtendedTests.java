package dev.spellbeasts.test;

import dev.spellbeasts.beast.bloatleech.BloatLeechModule;
import dev.spellbeasts.beast.bonevulture.BoneVulture;
import dev.spellbeasts.beast.bonevulture.BoneVultureModule;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import dev.spellbeasts.beast.graverat.GraveRatModule;
import dev.spellbeasts.beast.grudgegoat.GrudgeGoatModule;
import dev.spellbeasts.beast.hornsnail.HornSnailModule;
import dev.spellbeasts.beast.paleadder.GroundFangs;
import dev.spellbeasts.beast.paleadder.PaleAdderModule;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;

/** The curse beasts against a player who walks past. */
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

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void grudgeGoat(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, GrudgeGoatModule.TYPE);
        rates.measure(() -> rates.assertFair("ram"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void paleAdder(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, PaleAdderModule.TYPE).withRings(beast -> beast.level()
                .getEntitiesOfClass(GroundFangs.class, beast.getBoundingBox().inflate(16), fangs -> fangs.tickCount < GroundFangs.SNAPS_AT)
                .stream().map(Entity::position).toList(), 1.2);
        rates.measure(() -> rates.assertFair("strike", "spit", "fangs", "dart"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void boneVulture(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, BoneVultureModule.TYPE).withRings(beast -> ((BoneVulture) beast).bonePlaces(), 1.3);
        rates.measure(() -> rates.assertFair("swoop", "bones"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void bloatLeech(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, BloatLeechModule.TYPE);
        rates.measure(() -> rates.assertFair("latch", "burst"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void graveRat(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, GraveRatModule.TYPE);
        rates.measure(() -> rates.assertFair("gnaw"));
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void hornSnail(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, HornSnailModule.TYPE);
        rates.measure(() -> rates.assertFair("whirl", "slide"));
    }
}

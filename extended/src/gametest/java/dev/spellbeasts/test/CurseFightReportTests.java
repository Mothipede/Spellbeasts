package dev.spellbeasts.test;

import dev.spellbeasts.beast.bloatleech.BloatLeechModule;
import dev.spellbeasts.beast.bonevulture.BoneVultureModule;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import dev.spellbeasts.beast.graverat.GraveRatModule;
import dev.spellbeasts.beast.grudgegoat.GrudgeGoatModule;
import dev.spellbeasts.beast.hornsnail.HornSnailModule;
import dev.spellbeasts.beast.paleadder.PaleAdderModule;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** {@link FightReportTests} for the curse beasts, all but the Lure Angler, which only fights in the oil. */
public final class CurseFightReportTests {
    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void clinger(GameTestHelper helper) {
        FightReportTests.report(helper, ClingerModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void grudgeGoat(GameTestHelper helper) {
        FightReportTests.report(helper, GrudgeGoatModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void goneCat(GameTestHelper helper) {
        FightReportTests.report(helper, GoneCatModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void gluttonHound(GameTestHelper helper) {
        FightReportTests.report(helper, GluttonHoundModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void paleAdder(GameTestHelper helper) {
        FightReportTests.report(helper, PaleAdderModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void boneVulture(GameTestHelper helper) {
        FightReportTests.report(helper, BoneVultureModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void bloatLeech(GameTestHelper helper) {
        FightReportTests.report(helper, BloatLeechModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void graveRat(GameTestHelper helper) {
        FightReportTests.report(helper, GraveRatModule.TYPE);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = FightReportTests.AT_MOST, skyAccess = true)
    public void hornSnail(GameTestHelper helper) {
        FightReportTests.report(helper, HornSnailModule.TYPE);
    }
}

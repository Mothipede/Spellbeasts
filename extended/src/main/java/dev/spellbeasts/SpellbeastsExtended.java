package dev.spellbeasts;

import dev.spellbeasts.beast.BeastExtra;
import dev.spellbeasts.beast.CurseRemoval;
import dev.spellbeasts.beast.CursedNight;
import dev.spellbeasts.beast.CursingBlows;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.beast.Hunts;
import dev.spellbeasts.beast.LostBeasts;
import dev.spellbeasts.beast.ThrownChainedBook;
import dev.spellbeasts.beast.Tracks;
import dev.spellbeasts.beast.WildBeasts;
import dev.spellbeasts.beast.bloatleech.BloatLeechModule;
import dev.spellbeasts.beast.bonevulture.BoneVultureModule;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import dev.spellbeasts.beast.graverat.GraveRatModule;
import dev.spellbeasts.beast.grudgegoat.GrudgeGoatModule;
import dev.spellbeasts.beast.hornsnail.HornSnailModule;
import dev.spellbeasts.beast.lureangler.LureAnglerModule;
import dev.spellbeasts.beast.paleadder.PaleAdderModule;
import dev.spellbeasts.beast.spit.SpitModule;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.binder.ExtendedLoot;
import dev.spellbeasts.binder.FortressKeymaster;
import dev.spellbeasts.binder.Fortresses;
import dev.spellbeasts.binder.WildSites;
import dev.spellbeasts.binder.RobbingCatcher;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.boss.BossModule;
import dev.spellbeasts.boss.fatherfathom.FatherFathomModule;
import dev.spellbeasts.boss.grandmothershell.GrandmotherShellModule;
import dev.spellbeasts.boss.hundredhide.HundredhideModule;
import dev.spellbeasts.boss.longthunder.LongThunderModule;
import dev.spellbeasts.boss.nineswords.NineSwordsModule;
import dev.spellbeasts.boss.oldcinder.OldCinderModule;
import dev.spellbeasts.boss.quietone.TheQuietOneModule;
import dev.spellbeasts.boss.slowwinter.SlowWinterModule;
import dev.spellbeasts.colosseum.ColosseumModule;
import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.gate.GateModule;
import dev.spellbeasts.hammer.HammersModule;
import dev.spellbeasts.item.BeastBook;
import dev.spellbeasts.item.BeastTrophies;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.item.Heating;
import dev.spellbeasts.item.ModComponents;
import dev.spellbeasts.journal.JournalKeeper;
import dev.spellbeasts.power.PowerEvents;
import dev.spellbeasts.runesilver.Runesilver;
import dev.spellbeasts.shapeshifter.ShapeshifterModule;
import dev.spellbeasts.util.ExtendedSounds;
import dev.spellbeasts.util.ModStats;
import net.fabricmc.api.ModInitializer;

/**
 * Where Spellbeasts Extended starts: hunts at night, beasts that are caught in books and items, their powers, hammers, the big
 * bosses and the Bookwild. The base mod calls this at the end of its own start, and knows nothing else about it.
 */
public final class SpellbeastsExtended implements ModInitializer {
    /** Only names the mod and its settings. All its ids begin with {@code spellbeasts:}, as those of the base mod do. */
    public static final String MOD_ID = "spellbeasts_extended";

    @Override
    public void onInitialize() {
        ExtendedConfig.load();
        ModComponents.register();
        ExtendedSounds.register();
        ModStats.register();
        ExtendedItems.register();
        BeastTrophies.register();
        BeastExtra.makeWith(ExtendedBeast::new);
        BinderModule.CATCHERS.use(RobbingCatcher::new);
        BinderModule.KEYMASTERS.use(FortressKeymaster::new);
        WildBeasts.register();
        BeastBook.register();
        Heating.register();
        LostBeasts.register();
        PowerEvents.register();
        Hunts.register();
        ThrownChainedBook.register();
        Tracks.register();
        ExtendedCommand.register();
        ExtendedLoot.register();
        JournalKeeper.register();
        HammersModule.register();
        OldCinderModule.register();
        LongThunderModule.register();
        GrandmotherShellModule.register();
        TheQuietOneModule.register();
        FatherFathomModule.register();
        SlowWinterModule.register();
        NineSwordsModule.register();
        // After the four Elders whose keys wake it.
        HundredhideModule.register();
        BossModule.register();
        BookwildModule.register();
        ShapeshifterModule.register();
        Runesilver.register();
        ColosseumModule.register();
        GateModule.register();
        Fortresses.register();
        WildSites.register();
        GoneCatModule.register();
        ClingerModule.register();
        GluttonHoundModule.register();
        SpitModule.register();
        GrudgeGoatModule.register();
        PaleAdderModule.register();
        BoneVultureModule.register();
        BloatLeechModule.register();
        GraveRatModule.register();
        HornSnailModule.register();
        LureAnglerModule.register();
        CurseRemoval.register();
        CursingBlows.register();
        CursedNight.register();
    }
}

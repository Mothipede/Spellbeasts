package dev.spellbeasts;

import dev.spellbeasts.beast.Recovery;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.bat.BatModule;
import dev.spellbeasts.beast.cinder.CinderModule;
import dev.spellbeasts.beast.dartfrog.DartfrogModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.beast.icebear.IceBearModule;
import dev.spellbeasts.beast.kitefox.KitefoxModule;
import dev.spellbeasts.beast.lavalizard.LavaLizardModule;
import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import dev.spellbeasts.beast.mendingstag.MendingStagModule;
import dev.spellbeasts.beast.mockmonkey.MockmonkeyModule;
import dev.spellbeasts.beast.mothershell.MotherShellModule;
import dev.spellbeasts.beast.newt.NewtModule;
import dev.spellbeasts.beast.nineblades.NineBladesModule;
import dev.spellbeasts.beast.owl.OwlModule;
import dev.spellbeasts.beast.penguin.PenguinModule;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import dev.spellbeasts.beast.quietone.QuietOneModule;
import dev.spellbeasts.beast.rattlequill.RattlequillModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.beast.rockbeetle.RockBeetleModule;
import dev.spellbeasts.beast.scorpion.ScorpionModule;
import dev.spellbeasts.beast.squid.SquidModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.beast.switchtail.SwitchtailModule;
import dev.spellbeasts.beast.thousandshard.ThousandshardModule;
import dev.spellbeasts.beast.webspider.WebSpiderModule;
import dev.spellbeasts.bestiary.Bestiary;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.boss.FloorMarks;
import dev.spellbeasts.curse.DeathCurse;
import dev.spellbeasts.lair.Lairs;
import dev.spellbeasts.lightning.LightningModule;
import dev.spellbeasts.map.MapsModule;
import dev.spellbeasts.trophy.Trophies;
import dev.spellbeasts.vanillaboss.VanillaBossModule;

/**
 * Every feature module, in the order they register. A module is one class with a {@code register()} method; this list is
 * the only line outside its own files that it needs.
 */
final class Modules {
    private static final Runnable[] ALL = {
            LightningModule::register,
            EmberwolfModule::register,
            HushmothModule::register,
            RazorbackModule::register,
            QuarrymoleModule::register,
            StormheronModule::register,
            AnvilbackModule::register,
            MendingStagModule::register,
            GoldwingModule::register,
            RimehareModule::register,
            RiptailModule::register,
            LeadtoadModule::register,
            GravemareModule::register,
            RattlequillModule::register,
            BinderModule::register,
            MockmonkeyModule::register,
            KitefoxModule::register,
            LavaLizardModule::register,
            MapsModule::register,
            Lairs::register,
            RockBeetleModule::register,
            PenguinModule::register,
            NewtModule::register,
            DeathCurse::register,
            IceBearModule::register,
            OwlModule::register,
            BatModule::register,
            WebSpiderModule::register,
            ScorpionModule::register,
            VanillaBossModule::register,
            SwitchtailModule::register,
            DartfrogModule::register,
            SquidModule::register,
            Trophies::register,
            FloorMarks::register,
            NineBladesModule::register,
            ThousandshardModule::register,
            MotherShellModule::register,
            QuietOneModule::register,
            CinderModule::register,
            Bestiary::register,
            Recovery::register,
    };

    static void registerAll() {
        for (Runnable module : ALL) {
            module.run();
        }
    }

    private Modules() {
    }
}

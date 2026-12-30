package dev.spellbeasts.client;

import dev.spellbeasts.client.trophy.TrophyClientModule;
import dev.spellbeasts.client.beast.anvilback.AnvilbackClientModule;
import dev.spellbeasts.client.beast.clinger.ClingerClientModule;
import dev.spellbeasts.client.beast.dartfrog.DartfrogClientModule;
import dev.spellbeasts.client.beast.emberwolf.EmberwolfClientModule;
import dev.spellbeasts.client.beast.gluttonhound.GluttonHoundClientModule;
import dev.spellbeasts.client.beast.goldwing.GoldwingClientModule;
import dev.spellbeasts.client.beast.gonecat.GoneCatClientModule;
import dev.spellbeasts.client.beast.gravemare.GravemareClientModule;
import dev.spellbeasts.client.beast.hushmoth.HushmothClientModule;
import dev.spellbeasts.client.beast.icebear.IceBearClientModule;
import dev.spellbeasts.client.beast.kitefox.KitefoxClientModule;
import dev.spellbeasts.client.beast.lavalizard.LavaLizardClientModule;
import dev.spellbeasts.client.beast.leadtoad.LeadtoadClientModule;
import dev.spellbeasts.client.beast.mendingstag.MendingStagClientModule;
import dev.spellbeasts.client.beast.mockmonkey.MockmonkeyClientModule;
import dev.spellbeasts.client.beast.penguin.PenguinClientModule;
import dev.spellbeasts.client.beast.newt.NewtClientModule;
import dev.spellbeasts.client.beast.owl.OwlClientModule;
import dev.spellbeasts.client.beast.bat.BatClientModule;
import dev.spellbeasts.client.beast.quarrymole.QuarrymoleClientModule;
import dev.spellbeasts.client.beast.razorback.RazorbackClientModule;
import dev.spellbeasts.client.beast.rattlequill.RattlequillClientModule;
import dev.spellbeasts.client.beast.rimehare.RimehareClientModule;
import dev.spellbeasts.client.beast.riptail.RiptailClientModule;
import dev.spellbeasts.client.beast.rockbeetle.RockBeetleClientModule;
import dev.spellbeasts.client.beast.scorpion.ScorpionClientModule;
import dev.spellbeasts.client.beast.squid.SquidClientModule;
import dev.spellbeasts.client.beast.stormheron.StormheronClientModule;
import dev.spellbeasts.client.beast.webspider.WebSpiderClientModule;
import dev.spellbeasts.client.beast.switchtail.SwitchtailClientModule;
import dev.spellbeasts.client.binder.BinderClientModule;
import dev.spellbeasts.client.bookwild.BookwildClientModule;
import dev.spellbeasts.client.boss.fatherfathom.FatherFathomClientModule;
import dev.spellbeasts.client.boss.BossClientModule;
import dev.spellbeasts.client.boss.grandmothershell.GrandmotherShellClientModule;
import dev.spellbeasts.client.boss.hundredhide.HundredhideClientModule;
import dev.spellbeasts.client.boss.longthunder.LongThunderClientModule;
import dev.spellbeasts.client.boss.nineswords.NineSwordsClientModule;
import dev.spellbeasts.client.boss.oldcinder.OldCinderClientModule;
import dev.spellbeasts.client.boss.quietone.TheQuietOneClientModule;
import dev.spellbeasts.client.boss.slowwinter.SlowWinterClientModule;
import dev.spellbeasts.client.curse.DeathCurseClientModule;
import dev.spellbeasts.client.hammer.HammersClientModule;
import dev.spellbeasts.client.journal.JournalClientModule;
import dev.spellbeasts.client.lightning.LightningClientModule;
import dev.spellbeasts.client.map.MapsClientModule;

/** The client half of every feature module; see {@code Modules} in the common code. */
final class ClientModules {
    private static final Runnable[] ALL = {
            LightningClientModule::register,
            EmberwolfClientModule::register,
            HushmothClientModule::register,
            RazorbackClientModule::register,
            QuarrymoleClientModule::register,
            StormheronClientModule::register,
            AnvilbackClientModule::register,
            JournalClientModule::register,
            MendingStagClientModule::register,
            GoldwingClientModule::register,
            RimehareClientModule::register,
            GravemareClientModule::register,
            RattlequillClientModule::register,
            RiptailClientModule::register,
            LeadtoadClientModule::register,
            HammersClientModule::register,
            BinderClientModule::register,
            BossClientModule::register,
            OldCinderClientModule::register,
            LongThunderClientModule::register,
            GrandmotherShellClientModule::register,
            TheQuietOneClientModule::register,
            FatherFathomClientModule::register,
            SlowWinterClientModule::register,
            NineSwordsClientModule::register,
            HundredhideClientModule::register,
            GoneCatClientModule::register,
            ClingerClientModule::register,
            GluttonHoundClientModule::register,
            CursedSky::register,
            MockmonkeyClientModule::register,
            KitefoxClientModule::register,
            BookwildClientModule::register,
            LavaLizardClientModule::register,
            RockBeetleClientModule::register,
            PenguinClientModule::register,
            NewtClientModule::register,
            DeathCurseClientModule::register,
            IceBearClientModule::register,
            OwlClientModule::register,
            BatClientModule::register,
            WebSpiderClientModule::register,
            ScorpionClientModule::register,
            SwitchtailClientModule::register,
            DartfrogClientModule::register,
            MapsClientModule::register,
            SquidClientModule::register,
            TrophyClientModule::register,
    };

    static void registerAll() {
        for (Runnable module : ALL) {
            module.run();
        }
    }

    private ClientModules() {
    }
}

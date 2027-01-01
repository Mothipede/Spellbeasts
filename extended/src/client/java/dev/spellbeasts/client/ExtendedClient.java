package dev.spellbeasts.client;

import dev.spellbeasts.beast.ThrownChainedBook;
import dev.spellbeasts.client.beast.bloatleech.BloatLeechClientModule;
import dev.spellbeasts.client.beast.bonevulture.BoneVultureClientModule;
import dev.spellbeasts.client.beast.clinger.ClingerClientModule;
import dev.spellbeasts.client.beast.emberwolf.WarmAirClient;
import dev.spellbeasts.client.beast.gluttonhound.GluttonHoundClientModule;
import dev.spellbeasts.client.beast.gonecat.GoneCatClientModule;
import dev.spellbeasts.client.beast.graverat.GraveRatClientModule;
import dev.spellbeasts.client.beast.grudgegoat.GrudgeGoatClientModule;
import dev.spellbeasts.client.beast.hornsnail.HornSnailClientModule;
import dev.spellbeasts.client.beast.lureangler.LureAnglerClientModule;
import dev.spellbeasts.client.beast.mockmonkey.ThrowingClient;
import dev.spellbeasts.client.beast.paleadder.PaleAdderClientModule;
import dev.spellbeasts.client.beast.spit.SpitClientModule;
import dev.spellbeasts.client.bookwild.BookwildClientModule;
import dev.spellbeasts.client.boss.fatherfathom.FatherFathomClientModule;
import dev.spellbeasts.client.boss.grandmothershell.GrandmotherShellClientModule;
import dev.spellbeasts.client.boss.hundredhide.HundredhideClientModule;
import dev.spellbeasts.client.boss.longthunder.LongThunderClientModule;
import dev.spellbeasts.client.boss.nineswords.NineSwordsClientModule;
import dev.spellbeasts.client.boss.oldcinder.OldCinderClientModule;
import dev.spellbeasts.client.boss.quietone.TheQuietOneClientModule;
import dev.spellbeasts.client.boss.slowwinter.SlowWinterClientModule;
import dev.spellbeasts.client.colosseum.IslandEffects;
import dev.spellbeasts.client.gate.AltarRenderer;
import dev.spellbeasts.client.hammer.HammersClientModule;
import dev.spellbeasts.client.journal.JournalClientModule;
import dev.spellbeasts.client.runesilver.RaisedEdges;
import dev.spellbeasts.client.shapeshifter.ShapeshifterClientModule;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

/** Where the client half of Spellbeasts Extended starts. */
public final class ExtendedClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BeastTooltips.register();
        EnchantmentTooltips.register();
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ThrownChainedBook.TYPE, ThrownItemRenderer::new);
        WarmAirClient.register();
        ThrowingClient.register();
        JournalClientModule.register();
        HammersClientModule.register();
        OldCinderClientModule.register();
        LongThunderClientModule.register();
        GrandmotherShellClientModule.register();
        TheQuietOneClientModule.register();
        FatherFathomClientModule.register();
        SlowWinterClientModule.register();
        NineSwordsClientModule.register();
        HundredhideClientModule.register();
        GoneCatClientModule.register();
        ClingerClientModule.register();
        GluttonHoundClientModule.register();
        SpitClientModule.register();
        GrudgeGoatClientModule.register();
        PaleAdderClientModule.register();
        BoneVultureClientModule.register();
        BloatLeechClientModule.register();
        GraveRatClientModule.register();
        HornSnailClientModule.register();
        LureAnglerClientModule.register();
        BookwildClientModule.register();
        ShapeshifterClientModule.register();
        RaisedEdges.register();
        IslandEffects.register();
        AltarRenderer.register();
        CursedSky.register();
    }
}

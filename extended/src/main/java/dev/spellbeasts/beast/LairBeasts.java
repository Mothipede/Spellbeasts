package dev.spellbeasts.beast;

import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import dev.spellbeasts.beast.mendingstag.MendingStagModule;
import dev.spellbeasts.beast.newt.NewtModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;

/** The {@link BeastTraits} of the beasts in the lairs. The curse beasts have theirs in their own modules. */
public final class LairBeasts {
    public static void register() {
        BeastTraits.add(EmberwolfModule.TYPE, BeastTraits.Builder::sleepsInTheMorning);
        BeastTraits.add(RazorbackModule.TYPE, BeastTraits.Builder::sleepsInTheMorning);
        BeastTraits.add(StormheronModule.TYPE, BeastTraits.Builder::sleepsInTheMorning);
        BeastTraits.add(MendingStagModule.TYPE, BeastTraits.Builder::sleepsInTheMorning);
        BeastTraits.add(GoldwingModule.TYPE, BeastTraits.Builder::sleepsInTheMorning);
        BeastTraits.add(RimehareModule.TYPE, BeastTraits.Builder::sleepsInTheMorning);
        BeastTraits.add(AnvilbackModule.TYPE, tortoise -> tortoise.noticesWithin(5).sleepsInTheMorning());
        BeastTraits.add(LeadtoadModule.TYPE, toad -> toad.noticesWithin(10));
        BeastTraits.add(NewtModule.TYPE, newt -> newt.noticesWithin(16));
    }

    private LairBeasts() {
    }
}

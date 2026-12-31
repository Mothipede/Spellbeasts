package dev.spellbeasts.boss.nineswords;

import dev.spellbeasts.beast.FighterSounds;
import dev.spellbeasts.beast.nineblades.NineBladesModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.boss.BossType;
import dev.spellbeasts.util.ModSounds;
import java.util.List;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;

/** Nine Swords, the Elder of the Razorbacks, with its arena. Its shape, its voice and its blades are those of the one in the base mod. */
public final class NineSwordsModule {
    static final SoundEvent BLOOD_UP = ModSounds.register("power.nine_swords.blood_up");

    public static final BossType<NineSwords> TYPE = BossType.register("nine_swords", NineSwords::new, 1.8F, 1.8F, Boss.attributes(1250, 4.8),
            List.of(Boss.PHASE_CHANGE, NineSwords.HORN_LEFT, NineSwords.HORN_RIGHT, NineSwords.HORN_HIGH, NineSwords.GALLOP, NineSwords.GALLOP_BACK,
                    NineSwords.WALLOW_LEFT, NineSwords.WALLOW_RIGHT, NineSwords.CLOD_RAIN, NineSwords.OLD_IRON),
            RazorbackModule.TYPE, new NineSwordsArena(), SoundEvents.MUSIC_DISC_STAL,
            new FighterSounds(NineBladesModule.GRUNT, NineBladesModule.HURT, NineBladesModule.DEATH), BossEvent.BossBarColor.RED);

    /** Loads this class, which registers the boss. */
    public static void register() {
        BloodUp.register();
    }

    private NineSwordsModule() {
    }
}

package dev.spellbeasts.beast.clinger;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;

/** The Clinger: a curse that holds on to backs. It roams all of the Bookwild, and more of them come on a {@link dev.spellbeasts.beast.CursedNight}. */
public final class ClingerModule {
    static final SoundEvent STEP = ModSounds.register("beast.clinger.step");
    static final SoundEvent CREAK = ModSounds.register("beast.clinger.creak");
    static final SoundEvent HURT = ModSounds.register("beast.clinger.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.clinger.death");

    public static final BeastType<Clinger> TYPE = BeastType.builder("clinger", Clinger::new)
            .size(0.9F, 1.7F).health(110).speed(6)
            .sounds(null, HURT, DEATH)
            .color(0xB7A3A0)
            .attacks(Clinger.DROP, Clinger.LEAP, Clinger.ARM_LASH, Clinger.CLING)
            .register();

    public static void register() {
        BeastTraits.add(TYPE, curse -> curse.curse().inBookwildCaves().comesOften().spawns((level, pos, hunter) -> true));
    }

    private ClingerModule() {
    }
}

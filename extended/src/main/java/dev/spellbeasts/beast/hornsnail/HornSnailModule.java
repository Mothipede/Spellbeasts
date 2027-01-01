package dev.spellbeasts.beast.hornsnail;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.curse.Affliction;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;

/** The Horn Snail: a curse beast of the Bookwild's caves that makes people as slow as itself. */
public final class HornSnailModule {
    private static final int HORN = 0xB8A586;

    static final SoundEvent SLURP = ModSounds.register("beast.horn_snail.slurp");
    static final SoundEvent BITE = ModSounds.register("beast.horn_snail.bite");
    static final SoundEvent CREAK = ModSounds.register("beast.horn_snail.creak");
    static final SoundEvent GORE = ModSounds.register("beast.horn_snail.gore");
    static final SoundEvent RETREAT = ModSounds.register("beast.horn_snail.retreat");
    static final SoundEvent SPIT = ModSounds.register("beast.horn_snail.spit");
    static final SoundEvent SLIDE = ModSounds.register("beast.horn_snail.slide");
    static final SoundEvent WHIRL = ModSounds.register("beast.horn_snail.whirl");
    /** Somebody hits the shell while it is inside. */
    static final SoundEvent CLACK = ModSounds.register("beast.horn_snail.clack");
    /** It is knocked out of its shell. */
    static final SoundEvent DAZED = ModSounds.register("beast.horn_snail.dazed");
    static final SoundEvent HURT = ModSounds.register("beast.horn_snail.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.horn_snail.death");

    public static final BeastType<HornSnail> TYPE = BeastType.builder("horn_snail", HornSnail::new)
            .size(1, 1.1F).health(190).rareHealth(2.2F).strength(1.3F).speed(2)
            .sounds(SLURP, HURT, DEATH)
            .color(HORN)
            .attacks(HornSnail.BITE, HornSnail.GORE, HornSnail.WHIRL, HornSnail.SLIDE)
            .register();

    /** Loads this class, which registers the beast. */
    public static void register() {
        BeastTraits.add(TYPE, curse -> curse.curse().onlyInBookwild().inBookwildCaves().spawns((level, pos, hunter) -> true));
        // Heavy limbs, slower.
        Affliction.CLINGER.alsoLeftBy(TYPE.id());
    }

    private HornSnailModule() {
    }
}

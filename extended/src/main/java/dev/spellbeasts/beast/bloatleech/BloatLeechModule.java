package dev.spellbeasts.beast.bloatleech;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.curse.Affliction;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;

/** The Coffin Leech: a curse beast of the Bookwild's caves that leaves people with thin blood. */
public final class BloatLeechModule {
    private static final int RED = 0xB23A2E;

    static final SoundEvent SQUIRM = ModSounds.register("beast.bloat_leech.squirm");
    static final SoundEvent LEAP = ModSounds.register("beast.bloat_leech.leap");
    static final SoundEvent SLAM = ModSounds.register("beast.bloat_leech.slam");
    static final SoundEvent BURST = ModSounds.register("beast.bloat_leech.burst");
    static final SoundEvent GULP = ModSounds.register("beast.bloat_leech.gulp");
    /** It is crushed or burned off. */
    static final SoundEvent SQUASHED = ModSounds.register("beast.bloat_leech.squashed");
    static final SoundEvent HURT = ModSounds.register("beast.bloat_leech.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.bloat_leech.death");

    public static final BeastType<BloatLeech> TYPE = BeastType.builder("bloat_leech", BloatLeech::new)
            .size(0.9F, 0.6F).health(120).strength(1.1F).speed(2.8F)
            .sounds(SQUIRM, HURT, DEATH)
            .color(RED)
            .attacks(BloatLeech.LATCH, BloatLeech.SLAM, BloatLeech.DRINK, BloatLeech.BURST)
            .register();

    /** Loads this class, which registers the beast. */
    public static void register() {
        BeastTraits.add(TYPE, curse -> curse.curse().onlyInBookwild().inBookwildCaves().spawns((level, pos, hunter) -> true));
        // Thin blood, two hearts fewer.
        Affliction.GONE_CAT.alsoLeftBy(TYPE.id());
    }

    private BloatLeechModule() {
    }
}

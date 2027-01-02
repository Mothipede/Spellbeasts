package dev.spellbeasts.beast.gluttonhound;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.SpawnRule;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;

/** The Glutton Hound: a curse that is always hungry. */
public final class GluttonHoundModule {
    static final SoundEvent BELLY = ModSounds.register("beast.glutton_hound.belly");
    static final SoundEvent BITE = ModSounds.register("beast.glutton_hound.bite");
    static final SoundEvent FLOP = ModSounds.register("beast.glutton_hound.flop");
    static final SoundEvent INHALE = ModSounds.register("beast.glutton_hound.inhale");
    /** Its broken chain, dragged and then flying. */
    static final SoundEvent CHAIN = ModSounds.register("beast.glutton_hound.chain");
    static final SoundEvent HURT = ModSounds.register("beast.glutton_hound.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.glutton_hound.death");

    public static final BeastType<GluttonHound> TYPE = BeastType.builder("glutton_hound", GluttonHound::new)
            .size(1.2F, 1.2F).health(180).rareHealth(1.9F).strength(1.25F).speed(3.6F)
            .sounds(BELLY, HURT, DEATH)
            .color(0xC4574E)
            .attacks(GluttonHound.GULP, GluttonHound.BELLY_FLOP, GluttonHound.INHALE, GluttonHound.WHIRL)
            .register();

    /** Loads this class, which registers the beast. */
    public static void register() {
        BeastTraits.add(TYPE, curse -> curse.curse().spawns(SpawnRule.ANYWHERE));
    }

    private GluttonHoundModule() {
    }
}

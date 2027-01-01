package dev.spellbeasts.beast.clinger;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;

/**
 * The Clinger: a curse that crawls very fast and jumps through faces. It only comes on a
 * {@link dev.spellbeasts.beast.CursedNight}, and then everywhere in the Bookwild.
 */
public final class ClingerModule {
    static final SoundEvent STEP = ModSounds.register("beast.clinger.step");
    static final SoundEvent CREAK = ModSounds.register("beast.clinger.creak");
    static final SoundEvent RAKE = ModSounds.register("beast.clinger.rake");
    /** Its jump: it shrinks back, flies, goes through somebody, and is gone in the mist until it returns. */
    static final SoundEvent CROUCH = ModSounds.register("beast.clinger.crouch");
    static final SoundEvent JUMP = ModSounds.register("beast.clinger.jump");
    static final SoundEvent THROUGH = ModSounds.register("beast.clinger.through");
    static final SoundEvent VANISH = ModSounds.register("beast.clinger.vanish");
    static final SoundEvent RETURN = ModSounds.register("beast.clinger.return");
    /** Nobody was in its way. */
    static final SoundEvent SKID = ModSounds.register("beast.clinger.skid");
    static final SoundEvent HURT = ModSounds.register("beast.clinger.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.clinger.death");

    public static final BeastType<Clinger> TYPE = BeastType.builder("clinger", Clinger::new)
            .size(1.1F, 0.9F).health(85).speed(8.5F)
            .sounds(null, HURT, DEATH)
            .color(0xB7A3A0)
            .attacks(Clinger.CLAW, Clinger.CLAWS, Clinger.THROUGH)
            .register();

    public static void register() {
        // No rule for when it spawns, because only a cursed night brings it.
        BeastTraits.add(TYPE, curse -> curse.curse().inBookwildCaves());
    }

    private ClingerModule() {
    }
}

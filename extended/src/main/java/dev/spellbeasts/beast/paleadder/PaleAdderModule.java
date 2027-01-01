package dev.spellbeasts.beast.paleadder;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.curse.Affliction;
import dev.spellbeasts.util.ModEntities;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/** The Pale Adder: a curse beast of the Bookwild whose bite doesn't close. */
public final class PaleAdderModule {
    static final int RED = 0xA3222B;

    static final SoundEvent HISS = ModSounds.register("beast.pale_adder.hiss");
    static final SoundEvent STRIKE = ModSounds.register("beast.pale_adder.strike");
    static final SoundEvent BITE = ModSounds.register("beast.pale_adder.bite");
    static final SoundEvent SPIT = ModSounds.register("beast.pale_adder.spit");
    static final SoundEvent TEETH_IN = ModSounds.register("beast.pale_adder.teeth_in");
    /** What came out of the ground stabs. */
    static final SoundEvent FANGS = ModSounds.register("beast.pale_adder.fangs");
    static final SoundEvent SLITHER = ModSounds.register("beast.pale_adder.slither");
    /** Somebody has landed on its head. */
    static final SoundEvent PINNED = ModSounds.register("beast.pale_adder.pinned");
    static final SoundEvent HURT = ModSounds.register("beast.pale_adder.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.pale_adder.death");

    public static final EntityType<GroundFangs> GROUND_FANGS = ModEntities.fleeting("ground_fangs", GroundFangs::new, 1, 1.9F, 4, 20);

    public static final BeastType<PaleAdder> TYPE = BeastType.builder("pale_adder", PaleAdder::new)
            .size(1.2F, 0.8F).health(130).rareHealth(1.9F).strength(1.2F).speed(3.3F)
            .sounds(HISS, HURT, DEATH)
            .color(RED)
            .attacks(PaleAdder.STRIKE, PaleAdder.SPIT, PaleAdder.FANGS, PaleAdder.DART)
            .register();

    /** Open wounds: see {@link #healing}. */
    public static final Affliction CURSE = Affliction.leftOnlyBy(TYPE.id(), RED, (effect, id) -> { });

    private static final float HEALS = 0.5F;

    /** How much of this healing gets through to somebody. */
    public static float healing(LivingEntity creature, float amount) {
        return creature.hasEffect(CURSE.effect()) ? amount * HEALS : amount;
    }

    /** Loads this class, which registers the beast. */
    public static void register() {
        BeastTraits.add(TYPE, curse -> curse.curse().onlyInBookwild().spawns((level, pos, hunter) -> true));
    }

    private PaleAdderModule() {
    }
}

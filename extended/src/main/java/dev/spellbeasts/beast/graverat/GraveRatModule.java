package dev.spellbeasts.beast.graverat;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.SpawnRule;
import dev.spellbeasts.curse.Affliction;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;

/** The Grave Rat: a curse beast of the Bookwild's caves whose stink sticks to people. */
public final class GraveRatModule {
    private static final int BROWN = 0x8A6A4A;

    static final SoundEvent SQUEAL = ModSounds.register("beast.grave_rat.squeal");
    static final SoundEvent BITE = ModSounds.register("beast.grave_rat.bite");
    static final SoundEvent SCURRY = ModSounds.register("beast.grave_rat.scurry");
    static final SoundEvent WHIP = ModSounds.register("beast.grave_rat.whip");
    /** Its teeth are in a wall. */
    static final SoundEvent STUCK = ModSounds.register("beast.grave_rat.stuck");
    static final SoundEvent HURT = ModSounds.register("beast.grave_rat.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.grave_rat.death");

    public static final BeastType<GraveRat> TYPE = BeastType.builder("grave_rat", GraveRat::new)
            .size(0.8F, 0.8F).health(110).rareHealth(1.7F).strength(1.5F).speed(4.2F)
            .sounds(SQUEAL, HURT, DEATH)
            .color(BROWN)
            .attacks(GraveRat.GNAW, GraveRat.NIP, GraveRat.KNOT)
            .register();

    /** Rat stink: see {@link #noticed}. */
    public static final Affliction CURSE = Affliction.leftOnlyBy(TYPE.id(), BROWN, (effect, id) -> { });

    private static final double STINKS = 2;

    /** From how far away somebody is noticed, if it would be this far without the stink. */
    public static double noticed(LivingEntity creature, double distance) {
        return creature.hasEffect(CURSE.effect()) ? distance * STINKS : distance;
    }

    /** Loads this class, which registers the beast. */
    public static void register() {
        BeastTraits.add(TYPE, curse -> curse.curse().inBookwildCaves().spawns(SpawnRule.ANYWHERE));
    }

    private GraveRatModule() {
    }
}

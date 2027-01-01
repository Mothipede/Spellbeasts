package dev.spellbeasts.beast.lureangler;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.curse.Affliction;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;

/** The Lure Angler: a curse beast of the black lakes in the Bookwild that takes people's breath. */
public final class LureAnglerModule {
    private static final int ORANGE = 0xFF7A2A;

    static final SoundEvent GURGLE = ModSounds.register("beast.lure_angler.gurgle");
    static final SoundEvent BITE = ModSounds.register("beast.lure_angler.bite");
    static final SoundEvent RUSH = ModSounds.register("beast.lure_angler.rush");
    static final SoundEvent STARE = ModSounds.register("beast.lure_angler.stare");
    /** Its eye is put out. */
    static final SoundEvent BLINDED = ModSounds.register("beast.lure_angler.blinded");
    static final SoundEvent FLOP = ModSounds.register("beast.lure_angler.flop");
    static final SoundEvent HURT = ModSounds.register("beast.lure_angler.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.lure_angler.death");

    public static final BeastType<LureAngler> TYPE = BeastType.builder("lure_angler", LureAngler::new)
            .size(0.9F, 1).health(38).speed(3)
            .sounds(GURGLE, HURT, DEATH)
            .color(ORANGE)
            .attacks(LureAngler.BITE, LureAngler.RUSH, LureAngler.STARE)
            .register();

    /** Short breath: see {@link #airLost}. */
    public static final Affliction CURSE = Affliction.leftOnlyBy(TYPE.id(), ORANGE, (effect, id) -> { });

    private static final int LOSES = 2;

    /** How much air somebody loses who would lose this much without the curse. */
    public static int airLost(LivingEntity creature, int air) {
        return air > 0 && creature.hasEffect(CURSE.effect()) ? air * LOSES : air;
    }

    /** Loads this class, which registers the beast. */
    public static void register() {
        BeastTraits.add(TYPE, curse -> curse.curse().onlyInBookwild().swims().spawns((level, pos, hunter) -> AnglerLake.isDeepEnough(level, pos)));
    }

    private LureAnglerModule() {
    }
}

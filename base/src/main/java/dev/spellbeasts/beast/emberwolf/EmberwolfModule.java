package dev.spellbeasts.beast.emberwolf;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.SpawnRule;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Emberwolf: a pack of burning wolves that circle and take turns to lunge. */
public final class EmberwolfModule {
    static final SoundEvent AMBIENT_SOUND = ModSounds.register("beast.emberwolf.ambient");
    static final SoundEvent HURT_SOUND = ModSounds.register("beast.emberwolf.hurt");
    static final SoundEvent DEATH_SOUND = ModSounds.register("beast.emberwolf.death");
    /** The warning before a lunge, and higher and quieter before a snap. */
    static final SoundEvent GROWL_SOUND = ModSounds.register("beast.emberwolf.growl");
    static final SoundEvent SNAP_SOUND = ModSounds.register("beast.emberwolf.snap");
    static final SoundEvent HOWL_SOUND = ModSounds.register("beast.emberwolf.howl");
    /** A howl breaks off, or the pack runs. */
    static final SoundEvent YELP_SOUND = ModSounds.register("beast.emberwolf.yelp");
    /** Its fire leaps up: at a lunge, when it has dried, and when it becomes the leader. */
    static final SoundEvent FLARE_SOUND = ModSounds.register("beast.emberwolf.flare");
    static final SoundEvent BURN_SOUND = ModSounds.register("power.emberwolf.burn");
    static final SoundEvent THUNDERHEAD_SOUND = ModSounds.register("power.thunderhead");
    /** Warm air lifts an elytra. */
    public static final SoundEvent LIFT_SOUND = ModSounds.register("power.emberwolf.lift");

    public static final BeastType<Emberwolf> TYPE = BeastType.builder("emberwolf", Emberwolf::new)
            .size(0.9F, 1.1F).health(70).speed(5).fireImmune()
            .sounds(AMBIENT_SOUND, HURT_SOUND, DEATH_SOUND)
            .color(0xFF7A1F)
            .gives(BeastGroup.NETHER, Enchantments.FIRE_ASPECT, Enchantments.FLAME)
            .power(new EmberwolfPower())
            .attacks(Emberwolf.LUNGE, Emberwolf.SNAP, Emberwolf.HOWL, Emberwolf.ENCIRCLE, Emberwolf.HARRY)
            .rareAttacks(Emberwolf.ENCIRCLE, Emberwolf.HARRY).rareScale(1.2F)
            .spawns((level, pos, hunter) -> SpawnRule.isNight(level) && !level.isRaining())
            .bait(Items.MUTTON).sleepsAtSunrise()
            .register();

    public static void register() {
        EmberwolfPower.register();
    }

    private EmberwolfModule() {
    }
}

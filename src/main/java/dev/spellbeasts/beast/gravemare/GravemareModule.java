package dev.spellbeasts.beast.gravemare;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.SpawnRule;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Gravemare: a dead horse that rides you down. Get on its back while it rests, stay there, and it kneels. */
public final class GravemareModule {
    static final SoundEvent AMBIENT = sound("ambient");
    static final SoundEvent HURT = sound("hurt");
    static final SoundEvent DEATH = sound("death");
    /** Its hoof tears at the ground before a pass. */
    static final SoundEvent PAW = sound("paw");
    static final SoundEvent GALLOP = sound("gallop");
    /** It goes up on its hind legs. */
    static final SoundEvent NEIGH = sound("neigh");
    static final SoundEvent STAMP = sound("stamp");
    static final SoundEvent KICK = sound("kick");
    /** Its head goes to one side: it is about to throw its rider off. */
    static final SoundEvent SNORT = sound("snort");
    /** The rider is still there. */
    static final SoundEvent HELD = sound("held");
    /** A rare one: soul fire breaks out of the ground. */
    static final SoundEvent GRAVE_FIRE = sound("grave_fire");
    /** The power at work. */
    static final SoundEvent POWER = ModSounds.register("power.gravemare");

    public static final BeastType<Gravemare> TYPE = BeastType.builder("gravemare", Gravemare::new)
            .size(1.3F, 1.7F).health(170).speed(7)
            .sounds(AMBIENT, HURT, DEATH)
            .color(0x52D6D0)
            .attacks(Gravemare.PASS, Gravemare.REAR, Gravemare.KICK, Gravemare.BUCK_LEFT, Gravemare.BUCK_RIGHT,
                    Gravemare.TRIPLE, Gravemare.GRAVE_FIRE)
            .rareAttacks(Gravemare.TRIPLE, Gravemare.GRAVE_FIRE).rareScale(1.1F)
            .spawns((level, pos, hunter) -> SpawnRule.isNight(level))
            .bait(Items.WHEAT)
            .gives(BeastGroup.SWAMP, Enchantments.SMITE).givesInNether(Enchantments.SOUL_SPEED)
            .power(new GravemarePower())
            .register();

    private static SoundEvent sound(String name) {
        return ModSounds.register("beast.gravemare." + name);
    }

    /** Loads this class, which registers all of this. */
    public static void register() {
    }

    private GravemareModule() {
    }
}

package dev.spellbeasts.beast.mendingstag;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Bramblehorn, whose id is still the one of the Mending Stag it was. */
public final class MendingStagModule {
    /** Its colour in text. */
    public static final int GREEN = 0x6FCB6A;
    /** Blocks a second. */
    static final float SPEED = 6;
    private static final float WIDTH = 1.2F;
    private static final float HEIGHT = 2;

    static final SoundEvent BREATHE = ModSounds.register("beast.mending_stag.breathe");
    static final SoundEvent GRAZE = ModSounds.register("beast.mending_stag.graze");
    static final SoundEvent HURT = ModSounds.register("beast.mending_stag.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.mending_stag.death");
    /** A duel begins. */
    static final SoundEvent BELLOW = ModSounds.register("beast.mending_stag.bellow");
    /** It lowers its antlers: a toss or a tilt is coming. */
    static final SoundEvent LOWER = ModSounds.register("beast.mending_stag.lower");
    /** The roar of a rare one. */
    static final SoundEvent ROAR = ModSounds.register("beast.mending_stag.roar");
    static final SoundEvent LEAP = ModSounds.register("beast.mending_stag.leap");
    static final SoundEvent STRIKE = ModSounds.register("beast.mending_stag.strike");

    public static final BeastType<MendingStag> TYPE = BeastType.builder("mending_stag", MendingStag::new)
            .size(WIDTH, HEIGHT).health(140).speed(SPEED)
            .sounds(BREATHE, HURT, DEATH)
            .color(GREEN)
            .attacks(MendingStag.TOSS, MendingStag.VAULT, MendingStag.TILT, MendingStag.ROAR, MendingStag.WHIRL,
                    MendingStag.STAMP, MendingStag.BRIARS)
            .rareAttacks(MendingStag.ROAR, MendingStag.BRIARS).rareScale(1.3F)
            .gives(BeastGroup.FOREST, Enchantments.POWER, Enchantments.PUNCH, Enchantments.INFINITY)
            .register();

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private MendingStagModule() {
    }
}

package dev.spellbeasts.beast.scorpion;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Sandsting: a scorpion as big as a horse that hunts under the sand. It lives only in lairs, so nothing here spawns it. */
public final class ScorpionModule {
    static final SoundEvent AMBIENT = sound("ambient");
    static final SoundEvent STEP = sound("step");
    static final SoundEvent HURT = sound("hurt");
    static final SoundEvent DEATH = sound("death");
    static final SoundEvent SNIP = sound("snip");
    /** The tail shakes before a stab. */
    static final SoundEvent RATTLE = sound("rattle");
    static final SoundEvent STING = sound("sting");
    static final SoundEvent DIG = sound("dig");
    static final SoundEvent ERUPT = sound("erupt");
    static final SoundEvent FLOODED = sound("flooded");
    static final SoundEvent VENOM = sound("venom");
    /** The three stings of a rare one hit somebody. */
    static final SoundEvent STINGS = sound("stings");

    public static final BeastType<Scorpion> TYPE = BeastType.builder("scorpion", Scorpion::new)
            .size(1.5F, 1.2F).health(100).speed(4)
            .sounds(AMBIENT, HURT, DEATH)
            .attributes(more -> more.add(Attributes.KNOCKBACK_RESISTANCE, 0.7).add(Attributes.ARMOR, 6))
            .color(0xC98A3C)
            .attacks(Scorpion.SNIP, Scorpion.STING, Scorpion.BURROW, Scorpion.ERUPT, Scorpion.TWIN_STING, Scorpion.VENOM, Scorpion.WHIRL,
                    Scorpion.TRAIL)
            .rareAttacks(Scorpion.TWIN_STING, Scorpion.TRAIL).rareScale(1.25F)
            .gives(BeastGroup.DESERT, Enchantments.BREACH)
            .register();

    private static SoundEvent sound(String name) {
        return ModSounds.register("beast.scorpion." + name);
    }

    /** Loads this class, which registers all of this. */
    public static void register() {
    }

    private ScorpionModule() {
    }
}

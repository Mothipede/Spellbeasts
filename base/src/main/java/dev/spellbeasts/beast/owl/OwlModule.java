package dev.spellbeasts.beast.owl;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Hooktalon: a silent hunter that comes for your head. */
public final class OwlModule {
    static final SoundEvent HOOT = ModSounds.register("beast.owl.hoot");
    static final SoundEvent CALL = ModSounds.register("beast.owl.call");
    static final SoundEvent SCREECH = ModSounds.register("beast.owl.screech");
    static final SoundEvent HISS = ModSounds.register("beast.owl.hiss");
    static final SoundEvent TALONS = ModSounds.register("beast.owl.talons");
    static final SoundEvent GUST = ModSounds.register("beast.owl.gust");
    static final SoundEvent STARE = ModSounds.register("beast.owl.stare");
    static final SoundEvent HURT = ModSounds.register("beast.owl.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.owl.death");

    public static final BeastType<Owl> TYPE = BeastType.builder("owl", Owl::new)
            .size(0.95F, 1.75F).health(125).speed(4.2F)
            .sounds(HOOT, HURT, DEATH)
            .gives(BeastGroup.FOREST, Enchantments.PROTECTION)
            .color(0xC98A3C)
            .attacks(Owl.SWOOP, Owl.TALONS, Owl.SHOUT, Owl.SNATCH, Owl.STARE, Owl.CARRY, Owl.PASSES, Owl.MANTLE)
            .rareAttacks(Owl.SNATCH, Owl.STARE, Owl.CARRY).rareScale(1.35F)
            .register();

    /** Loads this class, and with it registers everything above. */
    public static void register() {
    }

    private OwlModule() {
    }
}

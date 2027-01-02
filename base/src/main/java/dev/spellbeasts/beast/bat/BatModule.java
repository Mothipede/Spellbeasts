package dev.spellbeasts.beast.bat;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Shriekwing: a cave bat that hunts with its voice, and can be beaten with it. */
public final class BatModule {
    static final SoundEvent CHATTER = ModSounds.register("beast.bat.ambient");
    static final SoundEvent BREATH = ModSounds.register("beast.bat.breath");
    static final SoundEvent SHRIEK = ModSounds.register("beast.bat.shriek");
    static final SoundEvent BOUNCE = ModSounds.register("beast.bat.bounce");
    static final SoundEvent WINGS = ModSounds.register("beast.bat.wings");
    static final SoundEvent CLAP = ModSounds.register("beast.bat.clap");
    static final SoundEvent THUD = ModSounds.register("beast.bat.thud");
    static final SoundEvent HURT = ModSounds.register("beast.bat.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.bat.death");

    public static final BeastType<Bat> TYPE = BeastType.builder("bat", Bat::new)
            .size(1.15F, 1.4F).health(120).rareHealth(2).speed(4.2F)
            .sounds(CHATTER, HURT, DEATH)
            .gives(BeastGroup.DEEP_CAVES, Enchantments.SWEEPING_EDGE)
            .color(0x946245)
            .attacks(Bat.SHRIEK, Bat.SWOOP, Bat.CLAP, Bat.ECHO, Bat.DROP, Bat.WAIL)
            .rareAttacks(Bat.DROP).scale(1.35F).rareScale(1.3F)
            .register();

    /** Loads this class, and with it registers everything above. */
    public static void register() {
    }

    private BatModule() {
    }
}

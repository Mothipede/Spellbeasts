package dev.spellbeasts.beast.penguin;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Spearbill, a penguin as tall as a man. Strike its flank while it slides past, and it spins off and lies on its back. */
public final class PenguinModule {
    static final SoundEvent AMBIENT = sound("ambient");
    static final SoundEvent HURT = sound("hurt");
    static final SoundEvent DEATH = sound("death");
    /** Before every slide. */
    static final SoundEvent WARN = sound("warn");
    static final SoundEvent SLIDE = sound("slide");
    static final SoundEvent JAB = sound("jab");
    static final SoundEvent SLAP = sound("slap");
    static final SoundEvent LEAP = sound("leap");
    static final SoundEvent LAND = sound("land");
    static final SoundEvent RIFT = sound("rift");
    static final SoundEvent BRAY = sound("bray");

    public static final BeastType<Penguin> TYPE = BeastType.builder("penguin", Penguin::new)
            .size(0.95F, 1.8F).health(115).speed(3.2F)
            .sounds(AMBIENT, HURT, DEATH)
            // In the water it is as fast as on land, and its leaps don't hurt it.
            .attributes(more -> more.add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1).add(Attributes.SAFE_FALL_DISTANCE, 10)
                    .add(Attributes.KNOCKBACK_RESISTANCE, 0.4))
            .color(0xF6B73C)
            .attacks(Penguin.SLIDE, Penguin.PLUNGE, Penguin.JABS, Penguin.SLAP, Penguin.REBOUND, Penguin.RIFT, Penguin.BRAY,
                    Penguin.TWIRL, Penguin.HUNT)
            .rareAttacks(Penguin.REBOUND, Penguin.BRAY, Penguin.HUNT).rareScale(1.2F)
            .gives(BeastGroup.SNOW, Enchantments.FROST_WALKER, Enchantments.KNOCKBACK, Enchantments.LURE).alsoIn(BeastGroup.WATER)
            .register();

    private static SoundEvent sound(String name) {
        return ModSounds.register("beast.penguin." + name);
    }

    /** Loads this class, which registers all of this. */
    public static void register() {
    }

    private PenguinModule() {
    }
}

package dev.spellbeasts.beast.kitefox;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.SpawnRule;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Kitefox: a gliding fennec of windy heights. Let its own gust carry you above it and strike down. */
public final class KitefoxModule {
    static final SoundEvent AMBIENT = sound("ambient");
    static final SoundEvent HURT = sound("hurt");
    static final SoundEvent DEATH = sound("death");
    /** The breath it takes before a gust. */
    static final SoundEvent INHALE = sound("inhale");
    static final SoundEvent GUST = sound("gust");
    /** The whistle before a dive. */
    static final SoundEvent FOLD = sound("fold");
    static final SoundEvent LAND = sound("land");
    static final SoundEvent WHIRL = sound("whirl");
    /** The power at work, and the gust when it takes somebody along: a short burst of wind. */
    static final SoundEvent POWER = ModSounds.register("power.kitefox");

    public static final BeastType<Kitefox> TYPE = BeastType.builder("kitefox", Kitefox::new)
            .size(0.8F, 0.8F).health(44).speed(4.2F)
            .color(0xB4E07A)
            .attacks(Kitefox.GUST, Kitefox.DIVE, Kitefox.WHIRL)
            .spawns((level, pos, hunter) -> SpawnRule.isNight(level))
            .bait(Items.RABBIT)
            .gives(BeastGroup.MOUNTAIN, Enchantments.FEATHER_FALLING, Enchantments.WIND_BURST)
            .power(new KitefoxPower())
            .register();

    private static SoundEvent sound(String name) {
        return ModSounds.register("beast.kitefox." + name);
    }

    /** Loads this class, which registers all of this. */
    public static void register() {
    }

    private KitefoxModule() {
    }
}

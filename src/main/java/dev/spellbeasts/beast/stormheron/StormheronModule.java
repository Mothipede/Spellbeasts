package dev.spellbeasts.beast.stormheron;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.SpawnRule;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Stormheron: a grey heron that calls lightning from a distance. */
public final class StormheronModule {
    static final SoundEvent AMBIENT_SOUND = ModSounds.register("beast.stormheron.ambient");
    static final SoundEvent HURT_SOUND = ModSounds.register("beast.stormheron.hurt");
    static final SoundEvent DEATH_SOUND = ModSounds.register("beast.stormheron.death");
    /** Two sounds at once: a bright call over a far rumble. */
    static final SoundEvent CALL_SOUND = ModSounds.register("beast.stormheron.call");
    static final SoundEvent RUMBLE_SOUND = ModSounds.register("beast.stormheron.rumble");
    static final SoundEvent SPEAR_SOUND = ModSounds.register("beast.stormheron.spear");
    static final SoundEvent SHOCK_SOUND = ModSounds.register("power.stormheron.shock");
    static final SoundEvent WING_BEAT_SOUND = ModSounds.register("power.stormheron.wing_beat");

    public static final BeastType<Stormheron> TYPE = BeastType.builder("stormheron", Stormheron::new)
            .size(0.9F, 2.4F).health(115).speed(3.4F)
            .sounds(AMBIENT_SOUND, HURT_SOUND, DEATH_SOUND)
            // Wading doesn't slow it down.
            .attributes(attributes -> attributes.add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1))
            .color(0x6FC7F2)
            .gives(BeastGroup.WATER, Enchantments.CHANNELING, Enchantments.LURE, Enchantments.LUCK_OF_THE_SEA)
            .power(new StormheronPower())
            .attacks(Stormheron.CALL, Stormheron.THREE_STEPS, Stormheron.SPEAR, Stormheron.CAGE, Stormheron.MARCH, Stormheron.DIVE)
            .rareAttacks(Stormheron.CAGE, Stormheron.MARCH, Stormheron.DIVE).rareScale(1.35F)
            .spawns((level, pos, hunter) -> SpawnRule.isNight(level) || level.isRaining())
            .bait(Items.COD).sleepsAtSunrise()
            .register();

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private StormheronModule() {
    }
}

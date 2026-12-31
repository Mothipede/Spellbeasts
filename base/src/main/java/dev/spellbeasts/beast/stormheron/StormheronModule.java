package dev.spellbeasts.beast.stormheron;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import java.util.List;
import java.util.Set;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Stormheron: a spell boss, a stooped and ragged heron that calls lightning. */
public final class StormheronModule {
    static final SoundEvent AMBIENT_SOUND = ModSounds.register("beast.stormheron.ambient");
    static final SoundEvent HURT_SOUND = ModSounds.register("beast.stormheron.hurt");
    static final SoundEvent DEATH_SOUND = ModSounds.register("beast.stormheron.death");
    /** Two sounds at once: a bright call over a far rumble. */
    static final SoundEvent CALL_SOUND = ModSounds.register("beast.stormheron.call");
    static final SoundEvent RUMBLE_SOUND = ModSounds.register("beast.stormheron.rumble");
    static final SoundEvent SPEAR_SOUND = ModSounds.register("beast.stormheron.spear");
    static final SoundEvent WING_BEAT_SOUND = ModSounds.register("power.stormheron.wing_beat");

    public static final BeastType<Stormheron> TYPE = BeastType.builder("stormheron", Stormheron::new)
            .size(1.2F, 3.2F).health(250).strength(1.15F).speed(3.4F)
            .sounds(AMBIENT_SOUND, HURT_SOUND, DEATH_SOUND)
            // Wading doesn't slow it down.
            .attributes(attributes -> attributes.add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1).add(Attributes.KNOCKBACK_RESISTANCE, 0.7))
            .color(0x6FC7F2)
            .bossOf(Set.of(BeastGroup.WATER, BeastGroup.SWAMP, BeastGroup.MOUNTAIN),
                    List.of(Enchantments.FORTUNE, Enchantments.LOOTING, Enchantments.FEATHER_FALLING))
            .attacks(Stormheron.CALL, Stormheron.THREE_STEPS, Stormheron.SPEAR, Stormheron.CAGE, Stormheron.MARCH, Stormheron.DIVE)
            .rareScale(1.15F)
            .register();

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private StormheronModule() {
    }
}

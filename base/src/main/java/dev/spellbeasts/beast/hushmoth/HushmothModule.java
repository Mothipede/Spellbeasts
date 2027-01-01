package dev.spellbeasts.beast.hushmoth;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Hushmoth: a silent moth that is always behind you. */
public final class HushmothModule {
    /** Twice before the kiss. The only warning besides the silence. */
    static final SoundEvent HEARTBEAT = ModSounds.register("beast.hushmoth.heartbeat");
    /** It falls to dust. */
    static final SoundEvent BURST = ModSounds.register("beast.hushmoth.burst");
    /** It shoots forward behind its needle. */
    static final SoundEvent NEEDLE = ModSounds.register("beast.hushmoth.needle");
    /** One beat of the wings of a rare one. */
    static final SoundEvent GALE = ModSounds.register("beast.hushmoth.gale");
    static final SoundEvent HURT = ModSounds.register("beast.hushmoth.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.hushmoth.death");
    /** Can't be heard. The client plays it for its subtitle, "Silence". */
    public static final SoundEvent SILENCE = ModSounds.register("beast.hushmoth.silence");

    /** In the air speed grows with the square of the attribute: thrust is its square, and drag takes 9 % of the speed a tick. */
    private static final double SPEED = Math.sqrt(Hushmoth.SPEED * 0.09);

    public static final BeastType<Hushmoth> TYPE = BeastType.builder("hushmoth", Hushmoth::new)
            .size(0.8F, 1).health(100).rareHealth(1.9F)
            // It has no voice, only what a soft body makes when it is hit.
            .sounds(null, HURT, DEATH)
            // It also flies when it touches the ground, so both speeds are the same.
            .attributes(attributes -> attributes.add(Attributes.FLYING_SPEED, SPEED).add(Attributes.MOVEMENT_SPEED, SPEED))
            .color(0xA79BC9)
            .gives(BeastGroup.CAVES, Enchantments.SILK_TOUCH)
            .attacks(Hushmoth.DUST_KISS, Hushmoth.SCALE_CLOUD, Hushmoth.NEEDLE, Hushmoth.GALE, Hushmoth.BROOD,
                    Hushmoth.MIRAGE, Hushmoth.CIRCLE, Hushmoth.SCALE_RAIN)
            .rareAttacks(Hushmoth.BROOD).rareScale(1.35F)
            .register();

    /** Loading this class has already registered everything. */
    public static void register() {
    }

    private HushmothModule() {
    }
}

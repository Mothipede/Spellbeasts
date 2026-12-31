package dev.spellbeasts.beast.quietone;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import java.util.List;
import java.util.Set;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Quiet One: a spell boss, a moth with scythes and with eyes on its wings. */
public final class QuietOneModule {
    public static final SoundEvent AMBIENT = ModSounds.register("beast.quiet_one.ambient");
    public static final SoundEvent HURT = ModSounds.register("beast.quiet_one.hurt");
    public static final SoundEvent DEATH = ModSounds.register("beast.quiet_one.death");
    public static final SoundEvent FLAP = ModSounds.register("beast.quiet_one.flap");
    public static final SoundEvent UNFOLD = ModSounds.register("beast.quiet_one.unfold");
    public static final SoundEvent SWOOP_SOUND = ModSounds.register("beast.quiet_one.swoop_sound");
    public static final SoundEvent SLAM = ModSounds.register("beast.quiet_one.slam");
    public static final SoundEvent BEAM = ModSounds.register("beast.quiet_one.beam");
    public static final SoundEvent GALE_SOUND = ModSounds.register("beast.quiet_one.gale_sound");
    public static final SoundEvent RISE = ModSounds.register("beast.quiet_one.rise");
    public static final SoundEvent EYES = ModSounds.register("beast.quiet_one.eyes");
    public static final SoundEvent HEARTBEAT = ModSounds.register("beast.quiet_one.heartbeat");
    public static final SoundEvent KISS_SOUND = ModSounds.register("beast.quiet_one.kiss_sound");
    public static final SoundEvent FALL = ModSounds.register("beast.quiet_one.fall");
    public static final SoundEvent FLUTTER = ModSounds.register("beast.quiet_one.flutter");
    public static final SoundEvent BURST = ModSounds.register("beast.quiet_one.burst");

    public static final BeastType<QuietOne> TYPE = BeastType.builder("quiet_one", QuietOne::new)
            .size(1.8F, 2.6F).health(380).strength(1.7F).speed(5)
            .sounds(AMBIENT, HURT, DEATH)
            .attributes(attributes -> attributes.add(Attributes.KNOCKBACK_RESISTANCE, 1))
            .color(0x75688E)
            .bossOf(Set.of(BeastGroup.CAVES), List.of(Enchantments.EFFICIENCY, Enchantments.SWIFT_SNEAK, Enchantments.SILK_TOUCH))
            .attacks(QuietOne.SWOOP, QuietOne.BEAT, QuietOne.GALE, QuietOne.STARE, QuietOne.KISS, QuietOne.SCATTER, QuietOne.MEND)
            .rareScale(1.15F)
            .register();

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private QuietOneModule() {
    }
}

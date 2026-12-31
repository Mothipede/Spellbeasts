package dev.spellbeasts.beast.cinder;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import java.util.List;
import java.util.Set;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;

/** Old Cinder: a spell boss, a burnt-out wolf on a chain. */
public final class CinderModule {
    public static final SoundEvent AMBIENT = ModSounds.register("beast.cinder.ambient");
    public static final SoundEvent HURT = ModSounds.register("beast.cinder.hurt");
    public static final SoundEvent DEATH = ModSounds.register("beast.cinder.death");
    public static final SoundEvent GROWL = ModSounds.register("beast.cinder.growl");
    public static final SoundEvent ROAR = ModSounds.register("beast.cinder.roar");
    public static final SoundEvent SWING = ModSounds.register("beast.cinder.swing");
    public static final SoundEvent LEAP = ModSounds.register("beast.cinder.leap");
    public static final SoundEvent LAND = ModSounds.register("beast.cinder.land");
    public static final SoundEvent RATTLE = ModSounds.register("beast.cinder.rattle");
    public static final SoundEvent LASH = ModSounds.register("beast.cinder.lash");
    public static final SoundEvent PULL = ModSounds.register("beast.cinder.pull");
    public static final SoundEvent INHALE = ModSounds.register("beast.cinder.inhale");
    public static final SoundEvent BREATH_SOUND = ModSounds.register("beast.cinder.breath");
    public static final SoundEvent CLAWS = ModSounds.register("beast.cinder.claws");
    public static final SoundEvent HOWL_SOUND = ModSounds.register("beast.cinder.howl");
    public static final SoundEvent CRASH = ModSounds.register("beast.cinder.crash");

    public static final BeastType<Cinder> TYPE = BeastType.builder("cinder", Cinder::new)
            .size(2, 2.2F).health(240).speed(5).fireImmune()
            .sounds(AMBIENT, HURT, DEATH)
            .attributes(attributes -> attributes.add(Attributes.KNOCKBACK_RESISTANCE, 1))
            .color(0xE05A1C)
            .bossOf(Set.of(BeastGroup.NETHER), List.of(Enchantments.FIRE_PROTECTION, Enchantments.FIRE_ASPECT, Enchantments.SOUL_SPEED))
            .attacks(Cinder.LUNGE, Cinder.SWIPE, Cinder.TAIL, Cinder.CHAIN, Cinder.BREATH, Cinder.WILDFIRE, Cinder.HOWL)
            .rareScale(1.15F)
            .register();

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private CinderModule() {
    }
}

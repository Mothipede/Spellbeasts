package dev.spellbeasts.beast.gonecat;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** The Gone Cat: a curse that can't be seen, only tracked. */
public final class GoneCatModule {
    static final SoundEvent HISS = ModSounds.register("beast.gone_cat.hiss");
    static final SoundEvent HURT = ModSounds.register("beast.gone_cat.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.gone_cat.death");
    /** A player with its power goes into hiding. */
    static final SoundEvent HIDE = ModSounds.register("power.gone_cat.hide");

    /**
     * One paw on the ground. Its speed is not a speed: x is the direction in radians, y is 0 for a dark print and 1 for a
     * pale one.
     */
    public static final SimpleParticleType PRINT = Registry.register(BuiltInRegistries.PARTICLE_TYPE,
            Spellbeasts.id("gone_cat_print"), FabricParticleTypes.simple(true));

    public static final BeastType<GoneCat> TYPE = BeastType.builder("gone_cat", GoneCat::new)
            .size(0.7F, 0.9F).health(75).speed(3.2F)
            .sounds(null, HURT, DEATH)
            .color(0x5F6B7A)
            .attacks(GoneCat.POUNCE, GoneCat.RAKE)
            .register();

    public static void register() {
        BeastTraits.add(TYPE, curse -> curse.curse().inBookwildCaves().spawns((level, pos, hunter) -> true).power(new GoneCatPower()));
        Hiding.register();
    }

    private GoneCatModule() {
    }
}

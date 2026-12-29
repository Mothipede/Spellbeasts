package dev.spellbeasts.boss.slowwinter;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.boss.BossType;
import dev.spellbeasts.util.ModSounds;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Slow Winter, the Elder of the ice, with its arena. */
public final class SlowWinterModule {
    static final SoundEvent VOICE = ModSounds.register("boss.slow_winter.voice");
    static final SoundEvent HURT = ModSounds.register("boss.slow_winter.hurt");
    static final SoundEvent DEATH = ModSounds.register("boss.slow_winter.death");
    static final SoundEvent ROAR = ModSounds.register("boss.slow_winter.roar");
    static final SoundEvent SWING = ModSounds.register("boss.slow_winter.swing");
    static final SoundEvent SLIDE = ModSounds.register("boss.slow_winter.slide");
    static final SoundEvent CRASH = ModSounds.register("boss.slow_winter.crash");
    static final SoundEvent INHALE = ModSounds.register("boss.slow_winter.inhale");
    static final SoundEvent BREATH = ModSounds.register("boss.slow_winter.breath");
    static final SoundEvent SHARDS = ModSounds.register("boss.slow_winter.shards");
    static final SoundEvent COAT_GROWS = ModSounds.register("boss.slow_winter.coat_grows");
    static final SoundEvent ICE_BREAKS = ModSounds.register("boss.slow_winter.ice_breaks");
    static final SoundEvent FIRE_OUT = ModSounds.register("boss.slow_winter.fire_out");
    static final SoundEvent FIRE_LIT = ModSounds.register("boss.slow_winter.fire_lit");

    public static final BossType<SlowWinter> TYPE = BossType.register("slow_winter", SlowWinter::new, 1.8F, 1.8F, Boss.attributes(1350, 4.4),
            List.of(Boss.PHASE_CHANGE, SlowWinter.PAW, SlowWinter.OTHER_PAW, SlowWinter.SLIDE, SlowWinter.REBOUND, SlowWinter.BREATH,
                    SlowWinter.KERB, SlowWinter.SHAKE),
            RimehareModule.TYPE, new SlowWinterArena(), SoundEvents.MUSIC_DISC_FLURRY, BossEvent.BossBarColor.WHITE);

    /** One piece of the wall it raises. It melts after a few seconds, so it is never saved. */
    public static final EntityType<IceKerb> KERB = kerb();

    private static EntityType<IceKerb> kerb() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("ice_kerb"));
        // It never moves, so clients need no updates of its place.
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<IceKerb>of(IceKerb::new, MobCategory.MISC)
                .sized(1, 1).clientTrackingRange(4).updateInterval(Integer.MAX_VALUE).noSave().noSummon().noLootTable().build(key));
    }

    /** Loading this class has already registered the boss. */
    public static void register() {
    }

    private SlowWinterModule() {
    }
}

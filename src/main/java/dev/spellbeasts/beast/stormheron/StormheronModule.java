package dev.spellbeasts.beast.stormheron;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.SpawnRule;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** The Stormheron: a grey heron that calls lightning from a distance. */
public final class StormheronModule {
    static final SoundEvent AMBIENT_SOUND = ModSounds.register("beast.stormheron.ambient");
    static final SoundEvent HURT_SOUND = ModSounds.register("beast.stormheron.hurt");
    static final SoundEvent DEATH_SOUND = ModSounds.register("beast.stormheron.death");
    /** Two sounds at once: a bright call over a far rumble. */
    static final SoundEvent CALL_SOUND = ModSounds.register("beast.stormheron.call");
    static final SoundEvent RUMBLE_SOUND = ModSounds.register("beast.stormheron.rumble");
    /** A ring stands still from now on. */
    static final SoundEvent RING_SOUND = ModSounds.register("beast.stormheron.ring");
    static final SoundEvent BOLT_SOUND = ModSounds.register("beast.stormheron.bolt");
    static final SoundEvent SPEAR_SOUND = ModSounds.register("beast.stormheron.spear");
    static final SoundEvent SHOCK_SOUND = ModSounds.register("power.stormheron.shock");
    static final SoundEvent WING_BEAT_SOUND = ModSounds.register("power.stormheron.wing_beat");

    public static final EntityType<BoltRing> RING = registerRing();

    public static final BeastType<Stormheron> TYPE = BeastType.builder("stormheron", Stormheron::new)
            .size(0.9F, 2.4F).health(50).speed(3.4F)
            // Wading doesn't slow it down.
            .attributes(attributes -> attributes.add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1))
            .color(0x6FC7F2)
            .power(new StormheronPower())
            .attacks(Stormheron.CALL, Stormheron.THREE_STEPS, Stormheron.SPEAR)
            .spawns((level, pos, hunter) -> SpawnRule.isNight(level) || level.isRaining())
            .register();

    private static EntityType<BoltRing> registerRing() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("bolt_ring"));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.of(BoltRing::new, MobCategory.MISC)
                .sized(0.1F, 0.1F).noSave().noSummon().noLootTable().fireImmune()
                // Every tick, so that it follows without jerks.
                .clientTrackingRange(4).updateInterval(1).build(key));
    }

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private StormheronModule() {
    }
}
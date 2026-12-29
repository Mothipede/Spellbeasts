package dev.spellbeasts.lightning;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Bolts that only look like lightning, and the ring on the ground that warns of one. For everyone who calls lightning. */
public final class LightningModule {
    /** For when a ring stands still. */
    public static final SoundEvent RING_SOUND = ModSounds.register("lightning.ring");
    static final SoundEvent BOLT_SOUND = ModSounds.register("lightning.bolt");

    /** See {@link Lightning#damage}. In the tag for damage that shields don't stop, because it comes from above. */
    static final ResourceKey<DamageType> BOLT_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Spellbeasts.id("bolt"));

    // Sent every tick, so that a ring that follows someone moves without jerks.
    public static final EntityType<BoltRing> RING = register("bolt_ring",
            EntityType.Builder.<BoltRing>of(BoltRing::new, MobCategory.MISC).sized(0.1F, 0.1F).clientTrackingRange(4).updateInterval(1));
    // As far to see as the vanilla one.
    public static final EntityType<Lightning.Bolt> BOLT = register("bolt",
            EntityType.Builder.<Lightning.Bolt>of(Lightning.Bolt::new, MobCategory.MISC).sized(0, 0).clientTrackingRange(16).noUpdateInterval());

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.noSave().noSummon().noLootTable().fireImmune().build(key));
    }

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private LightningModule() {
    }
}
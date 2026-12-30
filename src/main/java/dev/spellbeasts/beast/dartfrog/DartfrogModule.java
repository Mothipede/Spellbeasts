package dev.spellbeasts.beast.dartfrog;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Dartfrog: hauls you in with its tongue and kicks you away, and spits darts that go through shields. Burst its throat while it is swollen. */
public final class DartfrogModule {
    /** The colour of its poison. */
    static final int VENOM = 0xC6F03C;

    static final SoundEvent AMBIENT = sound("ambient");
    static final SoundEvent HURT = sound("hurt");
    static final SoundEvent DEATH = sound("death");
    /** Before it spits. */
    static final SoundEvent GULP = sound("gulp");
    static final SoundEvent SPIT = sound("spit");
    /** A dart hits a block. */
    static final SoundEvent STICK = sound("stick");
    static final SoundEvent LEAP = sound("leap");
    static final SoundEvent LAND = sound("land");
    static final SoundEvent LASH = sound("lash");
    /** Both hind legs. */
    static final SoundEvent KICK = sound("kick");
    /** Its throat fills up, for as long as the wind-up of the great spray. */
    static final SoundEvent SWELL = sound("swell");
    static final SoundEvent BURST = sound("burst");
    /** The bones of a rare one. */
    static final SoundEvent BONES = sound("bones");

    /** In the tag for damage that shields don't stop. */
    static final ResourceKey<DamageType> DART_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Spellbeasts.id("poison_dart"));

    public static final BeastType<Dartfrog> TYPE = BeastType.builder("dart_frog", Dartfrog::new)
            .size(1.2F, 1.1F).health(120).speed(4)
            .color(0xE2592A)
            .gives(BeastGroup.JUNGLE, Enchantments.PIERCING)
            .attacks(Dartfrog.DARTS, Dartfrog.LEAP, Dartfrog.LASH, Dartfrog.BARRAGE, Dartfrog.CLAWS, Dartfrog.SPINES,
                    Dartfrog.TONGUE, Dartfrog.KICK)
            .rareAttacks(Dartfrog.CLAWS, Dartfrog.SPINES).rareScale(1.4F)
            .register();

    /** One of its darts. It is gone in a second, so it is never saved. */
    public static final EntityType<Dart> DART = dart();

    private static SoundEvent sound(String name) {
        return ModSounds.register("beast.dart_frog." + name);
    }

    private static EntityType<Dart> dart() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("dart_frog_dart"));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<Dart>of(Dart::new, MobCategory.MISC)
                .sized(Dart.SIZE, Dart.SIZE).clientTrackingRange(4).updateInterval(10).noSave().noSummon().noLootTable().build(key));
    }

    /** Loads this class, which registers all of this. */
    public static void register() {
    }

    private DartfrogModule() {
    }
}

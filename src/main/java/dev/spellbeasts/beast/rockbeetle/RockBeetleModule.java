package dev.spellbeasts.beast.rockbeetle;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Gritbeetle: eats rock, and chokes on it if somebody hits it in the face while its mouth is full. */
public final class RockBeetleModule {
    static final SoundEvent AMBIENT = sound("ambient");
    static final SoundEvent HURT = sound("hurt");
    static final SoundEvent DEATH = sound("death");
    static final SoundEvent STEP = sound("step");
    /** The jaws shut. */
    static final SoundEvent SNAP = sound("snap");
    /** It tears a mouthful out of the floor. */
    static final SoundEvent TEAR = sound("tear");
    /** Stone between its teeth: the time to hit it. */
    static final SoundEvent CHEW = sound("chew");
    static final SoundEvent SPEW = sound("spew");
    static final SoundEvent CHOKE = sound("choke");
    static final SoundEvent WINGS = sound("wings");
    /** A stone hits something. */
    static final SoundEvent CRACK = sound("crack");
    /** The rare one beats the ground. */
    static final SoundEvent POUND = sound("pound");
    /** The rare one's shell creaks before the crystals fly. */
    static final SoundEvent STRAIN = sound("strain");
    static final SoundEvent SHATTER = sound("shatter");

    public static final BeastType<RockBeetle> TYPE = BeastType.builder("rock_beetle", RockBeetle::new)
            .size(1.6F, 1.2F).health(110).speed(2.8F)
            .attributes(more -> more.add(Attributes.KNOCKBACK_RESISTANCE, 0.8))
            .color(0xE0523A)
            .gives(BeastGroup.DEEP_CAVES, Enchantments.EFFICIENCY)
            .attacks(RockBeetle.BITE, RockBeetle.SPEW, RockBeetle.RUSH, RockBeetle.ROCKFALL, RockBeetle.RAMPAGE, RockBeetle.SHATTER)
            .rareAttacks(RockBeetle.ROCKFALL, RockBeetle.RAMPAGE, RockBeetle.SHATTER).rareScale(1.3F)
            .register();

    private static final ResourceKey<EntityType<?>> STONE_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("rock_beetle_stone"));
    /** What it spits, shakes loose and bursts into. It moves by itself on the client, so it needs few updates. */
    public static final EntityType<BeetleStone> STONE = Registry.register(BuiltInRegistries.ENTITY_TYPE, STONE_KEY,
            EntityType.Builder.<BeetleStone>of(BeetleStone::new, MobCategory.MISC).sized(BeetleStone.SMALL, BeetleStone.SMALL)
                    .clientTrackingRange(8).updateInterval(20).noSave().noSummon().noLootTable().build(STONE_KEY));

    private static SoundEvent sound(String name) {
        return ModSounds.register("beast.rock_beetle." + name);
    }

    /** Loads this class, which registers all of this. */
    public static void register() {
    }

    private RockBeetleModule() {
    }
}

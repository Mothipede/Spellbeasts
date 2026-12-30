package dev.spellbeasts.beast.riptail;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Riptail: a river wolf with a tail like a saw. It is at home in the water, and stranded when its roll ends on dry land. */
public final class RiptailModule {
    static final SoundEvent AMBIENT = sound("ambient");
    static final SoundEvent HURT = sound("hurt");
    static final SoundEvent DEATH = sound("death");
    /** The three taps before it throws the stone. */
    static final SoundEvent TAP = sound("tap");
    /** The stone on water or ground. */
    static final SoundEvent SKIP = sound("skip");
    static final SoundEvent SPIN = sound("spin");
    static final SoundEvent SLAP = sound("slap");
    static final SoundEvent BITE = sound("bite");
    /** Someone else has its stone, or a rare one is about to lose its temper. */
    static final SoundEvent SNARL = sound("snarl");
    /** The power at work: a wave. */
    static final SoundEvent POWER = ModSounds.register("power.riptail");

    public static final BeastType<Riptail> TYPE = BeastType.builder("riptail", Riptail::new)
            .size(1.1F, 1).health(110).speed(4.2F)
            .color(0x2F9E9A)
            .attacks(Riptail.SKIP, Riptail.SPIN, Riptail.SLAP, Riptail.BITE, Riptail.FRENZY, Riptail.MAELSTROM)
            .rareAttacks(Riptail.FRENZY, Riptail.MAELSTROM).rareScale(1.4F)
            .swims()
            .spawns((level, pos, hunter) -> SpawnRule.isBetween(level, 12000, 6000))
            .bait(Items.SALMON)
            .gives(BeastGroup.WATER, Enchantments.IMPALING, Enchantments.AQUA_AFFINITY, Enchantments.DEPTH_STRIDER)
            .power(new RiptailPower())
            .register();

    /** Its stone. Part of the otter and no item, so it is never saved. */
    public static final EntityType<RiptailStone> STONE = stone();

    private static SoundEvent sound(String name) {
        return ModSounds.register("beast.riptail." + name);
    }

    private static EntityType<RiptailStone> stone() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("riptail_stone"));
        // Only the server knows its way, so clients hear of every step.
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<RiptailStone>of(RiptailStone::new, MobCategory.MISC)
                .sized(RiptailStone.SIZE, RiptailStone.SIZE).clientTrackingRange(8).updateInterval(1)
                .noSave().noSummon().noLootTable().build(key));
    }

    /** Loads this class, which registers all of this. */
    public static void register() {
    }

    private RiptailModule() {
    }
}

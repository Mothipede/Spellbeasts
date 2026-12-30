package dev.spellbeasts.beast.anvilback;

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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Anvilback: an iron-shelled tortoise that can only be hurt from the front, best when it rears up. */
public final class AnvilbackModule {
    static final SoundEvent AMBIENT = sound("ambient");
    static final SoundEvent STEP = sound("step");
    static final SoundEvent HURT = sound("hurt");
    static final SoundEvent DEATH = sound("death");
    /** A hit on the shell, which does almost nothing. */
    static final SoundEvent CLANG = sound("clang");
    static final SoundEvent REAR = sound("rear");
    static final SoundEvent SLAM = sound("slam");
    static final SoundEvent BUTT = sound("butt");
    static final SoundEvent RAKE = sound("rake");
    /** A rare one, when its shell rushes over the ground. */
    static final SoundEvent SPIN = sound("spin");
    /** A rare one, when a stamp drives the hammer deeper into its crown. */
    static final SoundEvent HAMMER = sound("hammer");
    /** The power at work. */
    static final SoundEvent POWER = ModSounds.register("power.anvilback");

    public static final BeastType<Anvilback> TYPE = BeastType.builder("anvilback", Anvilback::new)
            .size(1.6F, 1.4F).health(200).speed(2.2F)
            .attributes(more -> more.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1))
            .color(0x8E9A78)
            .attacks(Anvilback.STAMP, Anvilback.BUTT, Anvilback.BOULDER, Anvilback.SPIN, Anvilback.QUAKE, Anvilback.ROCKSLIDE)
            .rareAttacks(Anvilback.SPIN, Anvilback.QUAKE, Anvilback.ROCKSLIDE).rareScale(1.15F)
            .noticesWithin(5)
            .spawns((level, pos, hunter) -> SpawnRule.isNight(level))
            .bait(Items.CACTUS).sleepsAtSunrise()
            .gives(BeastGroup.DESERT, Enchantments.UNBREAKING, Enchantments.BLAST_PROTECTION)
            .power(new AnvilbackPower())
            .register();

    /** The stone it rolls. It only lives for two seconds, so it is never saved. */
    public static final EntityType<Boulder> BOULDER = boulder();

    private static SoundEvent sound(String name) {
        return ModSounds.register("beast.anvilback." + name);
    }

    private static EntityType<Boulder> boulder() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("anvilback_boulder"));
        // Rolls on by itself on the client, like a falling block, so it needs few updates.
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<Boulder>of(Boulder::new, MobCategory.MISC)
                .sized(Boulder.SIZE, Boulder.SIZE).clientTrackingRange(8).updateInterval(20).noSave().noSummon().noLootTable().build(key));
    }

    /** Loads this class, which registers all of this. */
    public static void register() {
    }

    private AnvilbackModule() {
    }
}

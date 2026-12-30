package dev.spellbeasts.beast.squid;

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

/** The Inkhook: a squid whose tentacle gets stuck in the floor. Strike it there. */
public final class SquidModule {
    static final SoundEvent AMBIENT = sound("ambient");
    static final SoundEvent HURT = sound("hurt");
    static final SoundEvent DEATH = sound("death");
    /** Before the attacks with its arms. */
    static final SoundEvent WARN = sound("warn");
    /** It fills itself, before it lets out ink. */
    static final SoundEvent SWELL = sound("swell");
    static final SoundEvent JET = sound("jet");
    /** The end of its tentacle has been struck. */
    static final SoundEvent SHRIEK = sound("shriek");
    static final SoundEvent SLAM = sound("slam");
    static final SoundEvent SWING = sound("swing");
    static final SoundEvent SPLAT = sound("splat");
    static final SoundEvent BITE = sound("bite");
    /** The anchor of a rare one comes down. */
    static final SoundEvent ANCHOR = sound("anchor");

    public static final BeastType<Squid> TYPE = BeastType.builder("squid", Squid::new)
            .size(1.3F, 1.5F).health(110).speed(4.4F)
            // Water up to its knees doesn't slow it down.
            .attributes(more -> more.add(Attributes.KNOCKBACK_RESISTANCE, 0.6).add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1))
            .color(0x48617B)
            .attacks(Squid.LASH, Squid.JET, Squid.DART, Squid.WHIRL, Squid.INK_RAIN, Squid.GRASP, Squid.CRUSH, Squid.BITE)
            .rareAttacks(Squid.INK_RAIN, Squid.GRASP, Squid.CRUSH).rareScale(1.3F)
            .gives(BeastGroup.WATER, Enchantments.RIPTIDE, Enchantments.LOYALTY, Enchantments.RESPIRATION)
            .register();

    /** The end of its tentacle. Part of the squid, so it is never saved. */
    public static final EntityType<SquidClub> CLUB = club();

    private static SoundEvent sound(String name) {
        return ModSounds.register("beast.squid." + name);
    }

    private static EntityType<SquidClub> club() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("squid_club"));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<SquidClub>of(SquidClub::new, MobCategory.MISC)
                .sized(SquidClub.WIDTH, SquidClub.HEIGHT).clientTrackingRange(8).noSave().noSummon().noLootTable().build(key));
    }

    /** Loads this class, which registers all of this. */
    public static void register() {
    }

    private SquidModule() {
    }
}

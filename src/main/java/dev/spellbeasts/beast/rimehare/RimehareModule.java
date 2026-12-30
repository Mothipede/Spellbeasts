package dev.spellbeasts.beast.rimehare;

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
import net.minecraft.world.level.biome.Biomes;

/** The Rimehare, a killer hare: lays a track of ice past you and races back along it. Break the ice and it falls. */
public final class RimehareModule {
    static final SoundEvent AMBIENT = sound("ambient");
    static final SoundEvent HURT = sound("hurt");
    static final SoundEvent DEATH = sound("death");
    /** The three thumps before it races. */
    static final SoundEvent THUMP = sound("thump");
    static final SoundEvent RUN = sound("run");
    static final SoundEvent KICK = sound("kick");
    static final SoundEvent BOX = sound("box");
    /** Before each leap of a rare one. */
    static final SoundEvent SNARL = sound("snarl");
    /** The plates before the frost bloom. */
    static final SoundEvent HUM = sound("hum");
    static final SoundEvent BLOOM = sound("bloom");
    static final SoundEvent LAY_PLATE = sound("lay_plate");
    static final SoundEvent BREAK_PLATE = sound("break_plate");
    /** The power at work: something freezes, or its ice shatters. */
    static final SoundEvent POWER = ModSounds.register("power.rimehare");

    public static final BeastType<Rimehare> TYPE = BeastType.builder("rimehare", Rimehare::new)
            .size(1, 1.3F).health(120).speed(4)
            .color(0xA9DDF0)
            .attacks(Rimehare.TRACK, Rimehare.KICK, Rimehare.BLOOM, Rimehare.LEAP, Rimehare.BOX,
                    Rimehare.FRENZY, Rimehare.THORNS)
            .rareAttacks(Rimehare.FRENZY, Rimehare.THORNS).rareScale(1.45F)
            // In a cave of ice it makes no difference what time it is.
            .spawns((level, pos, hunter) -> SpawnRule.isNight(level) || level.getBiome(pos).is(Biomes.ICE_CAVES))
            .bait(Items.CARROT).sleepsAtSunrise()
            .gives(BeastGroup.SNOW, Enchantments.FROST_WALKER)
            .power(new RimeharePower())
            .register();

    /** One piece of its track. It is gone after 10 seconds, so it is never saved. */
    public static final EntityType<RimePlate> PLATE = plate();

    private static SoundEvent sound(String name) {
        return ModSounds.register("beast.rimehare." + name);
    }

    private static EntityType<RimePlate> plate() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("rime_plate"));
        // It never moves, so clients need no updates of its place.
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<RimePlate>of(RimePlate::new, MobCategory.MISC)
                .sized(RimePlate.WIDTH, RimePlate.HEIGHT).clientTrackingRange(8).updateInterval(Integer.MAX_VALUE)
                .noSave().noSummon().noLootTable().build(key));
    }

    /** Loads this class, which registers all of this. */
    public static void register() {
        RimeharePower.registerEvents();
    }

    private RimehareModule() {
    }
}

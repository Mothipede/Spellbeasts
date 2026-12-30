package dev.spellbeasts.beast.newt;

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

/** The Stitchnewt: a crested newt that knits its wounds together as long as it has its tail, and grows the tail back too. */
public final class NewtModule {
    static final SoundEvent AMBIENT = sound("ambient");
    static final SoundEvent HURT = sound("hurt");
    static final SoundEvent DEATH = sound("death");
    /** Its mouth is open and will shut on somebody. */
    static final SoundEvent GAPE = sound("gape");
    static final SoundEvent BITE = sound("bite");
    /** Its tail through the air. */
    static final SoundEvent LASH = sound("lash");
    static final SoundEvent SLIDE = sound("slide");
    /** It bends up and rattles, before its skin bursts. */
    static final SoundEvent ARCH = sound("arch");
    /** Poison, out of its skin or a thrown tail. */
    static final SoundEvent BURST = sound("burst");
    static final SoundEvent TAIL_OFF = sound("tail_off");
    static final SoundEvent REGROW = sound("regrow");

    public static final BeastType<Newt> TYPE = BeastType.builder("newt", Newt::new)
            .size(1.4F, 1.1F).health(110).speed(3.6F)
            // At home in the water: it swims as fast as it walks.
            .attributes(attributes -> attributes.add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1).add(Attributes.KNOCKBACK_RESISTANCE, 0.5))
            .color(0x9BE04A)
            .gives(BeastGroup.SWAMP, Enchantments.MENDING)
            .attacks(Newt.SNAP, Newt.SWEEP, Newt.SLIDE, Newt.ARCH, Newt.FLAIL, Newt.CAST)
            .rareAttacks(Newt.FLAIL, Newt.CAST).rareScale(1.25F)
            .noticesWithin(16)
            .register();

    /** What it loses or throws. Gone after a few seconds, so it is never saved. */
    public static final EntityType<NewtTail> TAIL = tail();

    private static SoundEvent sound(String name) {
        return ModSounds.register("beast.newt." + name);
    }

    private static EntityType<NewtTail> tail() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("newt_tail"));
        // Only the server knows its way, so clients hear of every step.
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<NewtTail>of(NewtTail::new, MobCategory.MISC)
                .sized(0.8F, 0.6F).clientTrackingRange(8).updateInterval(1)
                .noSave().noSummon().noLootTable().build(key));
    }

    /** Loads this class, which registers all of this. */
    public static void register() {
    }

    private NewtModule() {
    }
}

package dev.spellbeasts.beast.mendingstag;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.SpawnRule;
import dev.spellbeasts.util.ModSounds;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Stag, whose id is still the one of the Mending Stag it was, and the hinds that went with it. */
public final class MendingStagModule {
    /** Its colour in text, and that of everything that heals. */
    public static final int GREEN = 0x6FCB6A;
    /** Blocks a second, for the stag and its hinds alike. */
    static final float SPEED = 6;
    /**
     * How many hinds come with a stag. They heal it, and a horn scatters them. In the base mod it is a loner and has none;
     * everything about the herd is kept for the add-on, where this was 3.
     */
    static final int HINDS = 0;
    private static final float WIDTH = 1.2F;
    private static final float HEIGHT = 2;

    static final SoundEvent BREATHE = ModSounds.register("beast.mending_stag.breathe");
    static final SoundEvent GRAZE = ModSounds.register("beast.mending_stag.graze");
    static final SoundEvent HURT = ModSounds.register("beast.mending_stag.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.mending_stag.death");
    /** Its hinds have been scattered, or a duel begins. */
    static final SoundEvent BELLOW = ModSounds.register("beast.mending_stag.bellow");
    /** It lowers its antlers: a toss or a tilt is coming. */
    static final SoundEvent LOWER = ModSounds.register("beast.mending_stag.lower");
    /** The roar of a rare one. */
    static final SoundEvent ROAR = ModSounds.register("beast.mending_stag.roar");
    static final SoundEvent LEAP = ModSounds.register("beast.mending_stag.leap");
    static final SoundEvent STRIKE = ModSounds.register("beast.mending_stag.strike");
    static final SoundEvent KNEEL = ModSounds.register("beast.mending_hind.kneel");
    /** The beast heals someone, in the wild or from an item. */
    static final SoundEvent HEAL = ModSounds.register("beast.mending_stag.heal");

    public static final BeastType<MendingStag> TYPE = BeastType.builder("mending_stag", MendingStag::new)
            .size(WIDTH, HEIGHT).health(170).speed(SPEED)
            .color(GREEN)
            .attacks(MendingStag.TOSS, MendingStag.VAULT, MendingStag.TILT, MendingStag.ROAR, MendingStag.WHIRL)
            .rareAttacks(MendingStag.ROAR, MendingStag.WHIRL).rareScale(1.3F)
            .gives(BeastGroup.FOREST, Enchantments.POWER, Enchantments.PUNCH, Enchantments.INFINITY)
            .power(new MendingStagPower())
            // Dusk to noon.
            .spawns((level, pos, hunter) -> SpawnRule.isBetween(level, 12000, 6000))
            .bait(Items.SWEET_BERRIES).sleepsAtSunrise()
            .register();

    public static final EntityType<MendingHind> HIND = registerHind();

    private static EntityType<MendingHind> registerHind() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("mending_hind"));
        // The hitbox of the stag, because she is a smaller stag; the scale attribute does the rest. In category MISC she
        // takes no place in the mob limits.
        EntityType<MendingHind> hind = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                EntityType.Builder.of(MendingHind::new, MobCategory.MISC).sized(WIDTH, HEIGHT).eyeHeight(HEIGHT * 0.85F)
                        .clientTrackingRange(8).noLootTable().build(key));
        FabricDefaultAttributeRegistry.register(hind, MendingHind.createAttributes());
        return hind;
    }

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private MendingStagModule() {
    }
}
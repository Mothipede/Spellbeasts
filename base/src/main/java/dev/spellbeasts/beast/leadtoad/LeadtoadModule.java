package dev.spellbeasts.beast.leadtoad;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Leadtoad: a tiny toad as heavy as an anvil, except in the air. */
public final class LeadtoadModule {
    static final SoundEvent AMBIENT = ModSounds.register("beast.leadtoad.ambient");
    static final SoundEvent HURT = ModSounds.register("beast.leadtoad.hurt");
    static final SoundEvent CLANG = ModSounds.register("beast.leadtoad.clang");
    static final SoundEvent DEATH = ModSounds.register("beast.leadtoad.death");
    static final SoundEvent SQUAT = ModSounds.register("beast.leadtoad.squat");
    static final SoundEvent LEAP = ModSounds.register("beast.leadtoad.leap");
    static final SoundEvent FALL = ModSounds.register("beast.leadtoad.fall");
    static final SoundEvent LAND = ModSounds.register("beast.leadtoad.land");
    static final SoundEvent SWELL = ModSounds.register("beast.leadtoad.swell");
    static final SoundEvent TONGUE = ModSounds.register("beast.leadtoad.tongue");
    static final SoundEvent HEAVY = ModSounds.register("beast.leadtoad.heavy");
    static final SoundEvent BATTED = ModSounds.register("beast.leadtoad.batted");
    static final SoundEvent POWER = ModSounds.register("power.leadtoad");

    public static final BeastType<Leadtoad> TYPE = BeastType.builder("leadtoad", Leadtoad::new)
            .size(1.05F, 0.75F).health(120).speed(2.5F).fireImmune()
            .sounds(AMBIENT, HURT, DEATH)
            // Nothing pushes it. What bats it away in the air sets its speed directly.
            .attributes(attributes -> attributes.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1))
            .color(0x7C7F92)
            .gives(BeastGroup.DEEP_CAVES, Enchantments.DENSITY)
            .power(new LeadtoadPower())
            .attacks(Leadtoad.HOP, Leadtoad.HIGH_HOP, Leadtoad.TONGUE, Leadtoad.HEAVY, Leadtoad.QUAKE, Leadtoad.LASH)
            .rareAttacks(Leadtoad.QUAKE, Leadtoad.LASH).rareScale(1.25F)
            .noticesWithin(10)
            // The Nether has neither night nor weather, so the biome is all that counts.
            .spawns((level, pos, hunter) -> true)
            .bait(Items.MAGMA_CREAM)
            .register();

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private LeadtoadModule() {
    }
}

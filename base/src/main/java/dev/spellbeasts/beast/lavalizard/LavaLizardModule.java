package dev.spellbeasts.beast.lavalizard;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModEntities;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;

/** The lava lizard, which players know as the Slagmaw: a furnace on four legs that spits molten rock. */
public final class LavaLizardModule {
    static final SoundEvent AMBIENT = beastSound("ambient");
    static final SoundEvent HURT = beastSound("hurt");
    static final SoundEvent DEATH = beastSound("death");
    /** The warning before a bite, a blow with the tail and a leap. */
    static final SoundEvent CHARGE = beastSound("charge");
    static final SoundEvent SNAP = beastSound("snap");
    static final SoundEvent LASH = beastSound("lash");
    /** Molten rock comes up its throat. */
    static final SoundEvent GARGLE = beastSound("gargle");
    static final SoundEvent SPIT = beastSound("spit");
    static final SoundEvent SPLAT = beastSound("splat");
    /** The long breath before the fire. This is when its throat can be hit. */
    static final SoundEvent INHALE = beastSound("inhale");
    static final SoundEvent ROAR = beastSound("roar");
    /** It has been hit in the throat and swallows its own fire. */
    static final SoundEvent CHOKE = beastSound("choke");
    static final SoundEvent SLAM = beastSound("slam");
    static final SoundEvent ERUPT = beastSound("erupt");

    /** Never saved: it flies for a second or two. */
    public static final EntityType<MoltenGlob> GLOB = ModEntities.register(Spellbeasts.id("lava_lizard_glob"),
            ModEntities.<MoltenGlob>fleeting(MoltenGlob::new, 0.5F, 0.5F, 6, 20).fireImmune());

    public static final BeastType<LavaLizard> TYPE = BeastType.builder("lava_lizard", LavaLizard::new)
            .size(1.5F, 0.95F).health(90).speed(5.5F).fireImmune()
            .sounds(AMBIENT, HURT, DEATH)
            // As heavy as it looks: blows hardly move it.
            .attributes(attributes -> attributes.add(Attributes.KNOCKBACK_RESISTANCE, 0.7))
            .color(0xE8531F)
            .gives(BeastGroup.NETHER, Enchantments.FIRE_PROTECTION)
            .attacks(LavaLizard.BITE, LavaLizard.TAIL, LavaLizard.SPIT, LavaLizard.FURNACE, LavaLizard.POUNCE, LavaLizard.ERUPTION, LavaLizard.CRUST)
            .rareAttacks(LavaLizard.POUNCE, LavaLizard.ERUPTION).rareScale(1.35F)
            .register();

    private static SoundEvent beastSound(String name) {
        return ModSounds.register("beast.lava_lizard." + name);
    }

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private LavaLizardModule() {
    }
}

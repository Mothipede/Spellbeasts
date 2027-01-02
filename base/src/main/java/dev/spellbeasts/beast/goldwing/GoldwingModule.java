package dev.spellbeasts.beast.goldwing;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModEntities;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Goldwing: a magpie that steals, and its feathers. */
public final class GoldwingModule {
    static final int GOLD = 0xF5C63C;

    static final SoundEvent RATTLE = ModSounds.register("beast.goldwing.rattle");
    static final SoundEvent WINGS = ModSounds.register("beast.goldwing.wings");
    static final SoundEvent GLINT = ModSounds.register("beast.goldwing.glint");
    static final SoundEvent STEAL = ModSounds.register("beast.goldwing.steal");
    /** Its beak slips off a totem. */
    static final SoundEvent DENIED = ModSounds.register("beast.goldwing.denied");
    static final SoundEvent FEATHERS = ModSounds.register("beast.goldwing.feathers");
    /** Of a rare one, when it spins. */
    static final SoundEvent BLADES = ModSounds.register("beast.goldwing.blades");
    static final SoundEvent HURT = ModSounds.register("beast.goldwing.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.goldwing.death");

    public static final BeastType<Goldwing> TYPE = BeastType.builder("goldwing", Goldwing::new)
            .size(1.1F, 1.5F).health(145).speed(3)
            .sounds(RATTLE, HURT, DEATH)
            .gives(BeastGroup.MOUNTAIN, Enchantments.FORTUNE, Enchantments.LOOTING)
            .color(GOLD)
            .attacks(Goldwing.SWOOP, Goldwing.FEATHERS, Goldwing.PECK, Goldwing.REAP, Goldwing.STORM, Goldwing.WHIRL,
                    Goldwing.BOMBS)
            .rareAttacks(Goldwing.WHIRL, Goldwing.BOMBS).rareScale(1.5F)
            .register();

    public static final EntityType<GoldFeather> FEATHER = ModEntities.fleeting("gold_feather", GoldFeather::new, 0.3F, 0.3F, 4, 10);

    private GoldwingModule() {
    }

    /** Loading this class has already registered everything. */
    public static void register() {
    }
}

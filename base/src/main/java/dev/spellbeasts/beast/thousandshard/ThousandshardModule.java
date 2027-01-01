package dev.spellbeasts.beast.thousandshard;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModEntities;
import dev.spellbeasts.util.ModSounds;
import java.util.List;
import java.util.Set;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;

/** Thousandshard: a spell boss, a centipede with crystals on its back. */
public final class ThousandshardModule {
    public static final SoundEvent HISS = ModSounds.register("beast.thousandshard.hiss");
    public static final SoundEvent HURT = ModSounds.register("beast.thousandshard.hurt");
    public static final SoundEvent DEATH = ModSounds.register("beast.thousandshard.death");
    public static final SoundEvent RATTLE = ModSounds.register("beast.thousandshard.rattle");
    public static final SoundEvent SNAP = ModSounds.register("beast.thousandshard.snap");
    public static final SoundEvent SLAM_SOUND = ModSounds.register("beast.thousandshard.slam");
    public static final SoundEvent WHIP = ModSounds.register("beast.thousandshard.whip");
    public static final SoundEvent DIG = ModSounds.register("beast.thousandshard.dig");
    public static final SoundEvent ERUPT = ModSounds.register("beast.thousandshard.erupt");
    public static final SoundEvent GRIND = ModSounds.register("beast.thousandshard.grind");
    public static final SoundEvent SHOOT = ModSounds.register("beast.thousandshard.shoot");
    public static final SoundEvent LAND = ModSounds.register("beast.thousandshard.land");
    public static final SoundEvent SING_SOUND = ModSounds.register("beast.thousandshard.sing");
    public static final SoundEvent SHATTER = ModSounds.register("beast.thousandshard.shatter");

    public static final EntityType<StandingShard> SHARD = ModEntities.register(Spellbeasts.id("standing_shard"),
            ModEntities.<StandingShard>fleeting(StandingShard::new, 0.9F, 1.6F, 8, 20).fireImmune());
    public static final EntityType<TailPiece> TAIL = ModEntities.register(Spellbeasts.id("thousandshard_tail"),
            ModEntities.<TailPiece>fleeting(TailPiece::new, 1.1F, 1, 8, 1).fireImmune());

    public static final BeastType<Thousandshard> TYPE = BeastType.builder("thousandshard", Thousandshard::new)
            .size(1.7F, 2.4F).health(360).strength(1.5F).speed(5)
            .sounds(RATTLE, HURT, DEATH)
            .attributes(attributes -> attributes.add(Attributes.KNOCKBACK_RESISTANCE, 1))
            .color(0x7A4FE0)
            .bossOf(Set.of(BeastGroup.DEEP_CAVES), List.of(Enchantments.EFFICIENCY, Enchantments.DENSITY, Enchantments.BANE_OF_ARTHROPODS))
            .attacks(Thousandshard.BITE, Thousandshard.SLAM, Thousandshard.COIL, Thousandshard.BURROW, Thousandshard.VOLLEY, Thousandshard.SING)
            .rareScale(1.15F)
            .register();

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private ThousandshardModule() {
    }
}

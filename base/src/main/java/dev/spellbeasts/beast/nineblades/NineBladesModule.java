package dev.spellbeasts.beast.nineblades;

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

/** Nine Swords: a spell boss, an aurochs with nine blades in its hide. */
public final class NineBladesModule {
    public static final SoundEvent GRUNT = ModSounds.register("boss.nine_swords.grunt");
    public static final SoundEvent HURT = ModSounds.register("boss.nine_swords.hurt");
    public static final SoundEvent DEATH = ModSounds.register("boss.nine_swords.death");
    public static final SoundEvent BELLOW = ModSounds.register("boss.nine_swords.bellow");
    /** The voice of its trophy, which looks for it under the name of the beast. */
    static final SoundEvent TROPHY = ModSounds.register("beast.nine_blades.bellow");
    /** The third hook with the horns is still to come. */
    public static final SoundEvent SNORT = ModSounds.register("boss.nine_swords.snort");
    public static final SoundEvent ROAR = ModSounds.register("boss.nine_swords.roar");
    public static final SoundEvent SWING = ModSounds.register("boss.nine_swords.swing");
    public static final SoundEvent SCRAPE = ModSounds.register("boss.nine_swords.scrape");
    public static final SoundEvent HOOVES = ModSounds.register("boss.nine_swords.hooves");
    public static final SoundEvent BRAKE = ModSounds.register("boss.nine_swords.brake");
    public static final SoundEvent THUD = ModSounds.register("boss.nine_swords.thud");
    public static final SoundEvent DIG = ModSounds.register("boss.nine_swords.dig");
    /** One ring of clods comes down. */
    public static final SoundEvent RAIN = ModSounds.register("boss.nine_swords.rain");
    /** A blade in its hide is loose. */
    public static final SoundEvent CLINK = ModSounds.register("boss.nine_swords.clink");
    public static final SoundEvent PULL = ModSounds.register("boss.nine_swords.pull");
    /** A blade lands in the ground. */
    public static final SoundEvent STUCK = ModSounds.register("boss.nine_swords.stuck");
    public static final SoundEvent BLADES_FLY = ModSounds.register("boss.nine_swords.blades_fly");
    public static final SoundEvent CLANG = ModSounds.register("boss.nine_swords.clang");

    public static final EntityType<OldBlade> BLADE = ModEntities.register(Spellbeasts.id("old_blade"),
            ModEntities.<OldBlade>fleeting(OldBlade::new, 0.4F, 1.2F, 8, 1).fireImmune());

    public static final BeastType<NineBlades> TYPE = BeastType.builder("nine_blades", NineBlades::new)
            .size(1.8F, 1.8F).health(290).strength(1.1F).speed(4.8F)
            .sounds(GRUNT, HURT, DEATH)
            .attributes(attributes -> attributes.add(Attributes.KNOCKBACK_RESISTANCE, 1))
            .color(0xB8693A)
            .bossOf(Set.of(BeastGroup.PLAINS, BeastGroup.SNOW),
                    List.of(Enchantments.SHARPNESS, Enchantments.SWEEPING_EDGE, Enchantments.THORNS))
            .attacks(NineBlades.HORN_LEFT, NineBlades.HORN_RIGHT, NineBlades.HORN_HIGH, NineBlades.GALLOP, NineBlades.GALLOP_BACK,
                    NineBlades.WALLOW_LEFT, NineBlades.WALLOW_RIGHT, NineBlades.CLOD_RAIN, NineBlades.OLD_IRON)
            .rareScale(1.15F)
            .register();

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private NineBladesModule() {
    }
}

package dev.spellbeasts.beast.icebear;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Icemaul: a polar bear in a coat of ice that throws you about. Fire melts the coat. It only lives in lairs and cages. */
public final class IceBearModule {
    public static final BeastType<IceBear> TYPE = BeastType.builder("ice_bear", IceBear::new)
            .size(1.8F, 1.8F).health(110).speed(4.4F)
            .sounds(IceBear.AMBIENT, IceBear.HURT, IceBear.DEATH)
            .attributes(attributes -> attributes.add(Attributes.KNOCKBACK_RESISTANCE, 0.8))
            .color(0x8FE3FF)
            .gives(BeastGroup.SNOW, Enchantments.KNOCKBACK)
            .attacks(IceBear.PAW, IceBear.OTHER_PAW, IceBear.SLIDE, IceBear.BREATH, IceBear.SLAM, IceBear.WALL, IceBear.REBOUND, IceBear.BREACH)
            .rareAttacks(IceBear.REBOUND, IceBear.BREACH).rareScale(1.3F)
            .register();

    /** Loads this class, which registers the beast. */
    public static void register() {
    }

    private IceBearModule() {
    }
}

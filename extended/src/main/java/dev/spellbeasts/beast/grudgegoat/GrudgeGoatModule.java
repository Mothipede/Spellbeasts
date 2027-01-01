package dev.spellbeasts.beast.grudgegoat;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.curse.Affliction;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** The Grudge Goat: a curse beast of the Bookwild that leaves people with numb hands. */
public final class GrudgeGoatModule {
    static final int GOLD = 0xE8A62C;

    static final SoundEvent BLEAT = ModSounds.register("beast.grudge_goat.bleat");
    /** Before it runs. */
    static final SoundEvent HUFF = ModSounds.register("beast.grudge_goat.huff");
    static final SoundEvent PAW = ModSounds.register("beast.grudge_goat.paw");
    static final SoundEvent IMPACT = ModSounds.register("beast.grudge_goat.impact");
    static final SoundEvent SLAM = ModSounds.register("beast.grudge_goat.slam");
    static final SoundEvent KICK = ModSounds.register("beast.grudge_goat.kick");
    static final SoundEvent FAINT = ModSounds.register("beast.grudge_goat.faint");
    static final SoundEvent HURT = ModSounds.register("beast.grudge_goat.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.grudge_goat.death");

    public static final BeastType<GrudgeGoat> TYPE = BeastType.builder("grudge_goat", GrudgeGoat::new)
            .size(1.1F, 1.7F).health(150).rareHealth(1.8F).strength(1.15F).speed(3.5F)
            .sounds(BLEAT, HURT, DEATH)
            .color(GOLD)
            .attacks(GrudgeGoat.RAM, GrudgeGoat.REAR, GrudgeGoat.JUGGLE, GrudgeGoat.KICK)
            .register();

    /** Numb hands: slower to hit and to mine. */
    public static final Affliction CURSE = Affliction.leftOnlyBy(TYPE.id(), GOLD, (effect, id) -> {
        effect.addAttributeModifier(Attributes.ATTACK_SPEED, id, -0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        effect.addAttributeModifier(Attributes.BLOCK_BREAK_SPEED, id, -0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    });

    /** Loads this class, which registers the beast. */
    public static void register() {
        BeastTraits.add(TYPE, curse -> curse.curse().onlyInBookwild().spawns((level, pos, hunter) -> true));
    }

    private GrudgeGoatModule() {
    }
}

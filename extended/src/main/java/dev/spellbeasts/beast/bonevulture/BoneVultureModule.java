package dev.spellbeasts.beast.bonevulture;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.curse.Affliction;
import dev.spellbeasts.util.ModEntities;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** The Bone Vulture: a curse beast of the Bookwild that makes bones brittle, with the bone it lets fall. */
public final class BoneVultureModule {
    static final int RUST = 0xB4472A;

    static final SoundEvent CRY = ModSounds.register("beast.bone_vulture.cry");
    static final SoundEvent WINGS = ModSounds.register("beast.bone_vulture.wings");
    static final SoundEvent SWOOP = ModSounds.register("beast.bone_vulture.swoop");
    static final SoundEvent PECK = ModSounds.register("beast.bone_vulture.peck");
    static final SoundEvent LETS_GO = ModSounds.register("beast.bone_vulture.lets_go");
    static final SoundEvent BONE_LANDS = ModSounds.register("beast.bone_vulture.bone_lands");
    static final SoundEvent BONE_TAKEN = ModSounds.register("beast.bone_vulture.bone_taken");
    static final SoundEvent HURT = ModSounds.register("beast.bone_vulture.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.bone_vulture.death");

    public static final BeastType<BoneVulture> TYPE = BeastType.builder("bone_vulture", BoneVulture::new)
            .size(1.2F, 1.4F).health(150).rareHealth(1.8F).strength(1.5F).speed(3)
            .sounds(CRY, HURT, DEATH)
            .color(RUST)
            .attacks(BoneVulture.SWOOP, BoneVulture.DROP, BoneVulture.BONES, BoneVulture.PECK)
            .register();

    public static final EntityType<GreatBone> BONE = ModEntities.fleeting("great_bone", GreatBone::new, 0.9F, 0.4F, 5, 1);

    /** Brittle bones: every fall hurts twice as much. */
    public static final Affliction CURSE = Affliction.leftOnlyBy(TYPE.id(), RUST, (effect, id) ->
            effect.addAttributeModifier(Attributes.FALL_DAMAGE_MULTIPLIER, id, 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /** Loads this class, which registers the beast. */
    public static void register() {
        BeastTraits.add(TYPE, curse -> curse.curse().onlyInBookwild().spawns((level, pos, hunter) -> true));
    }

    private BoneVultureModule() {
    }
}

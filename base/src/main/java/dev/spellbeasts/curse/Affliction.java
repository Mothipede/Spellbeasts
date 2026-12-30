package dev.spellbeasts.curse;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * What a cursed player suffers from until the curse is lifted, each after one of the night hunters. They are effects of the
 * game, so a player sees them in the inventory like any other.
 */
public enum Affliction implements StringRepresentable {
    /** Something hangs on to them: slower. */
    CLINGER(0xB7A3A0) {
        @Override
        void addTo(MobEffect effect, Identifier id) {
            effect.addAttributeModifier(Attributes.MOVEMENT_SPEED, id, -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }
    },
    /** A cat has nine lives, and this one took some of theirs: two hearts fewer. */
    GONE_CAT(0x5F6B7A) {
        @Override
        void addTo(MobEffect effect, Identifier id) {
            effect.addAttributeModifier(Attributes.MAX_HEALTH, id, -4, AttributeModifier.Operation.ADD_VALUE);
        }
    },
    /** Something eats with them: hungry twice as fast, see {@link DeathCurse#exhaustion}. */
    GLUTTON_HOUND(0xC4574E) {
        @Override
        void addTo(MobEffect effect, Identifier id) {
        }
    };

    static final Codec<Affliction> CODEC = StringRepresentable.fromEnum(Affliction::values);

    private final Holder<MobEffect> effect;

    Affliction(int color) {
        Identifier id = Spellbeasts.id("curse_of_the_" + getSerializedName());
        MobEffect made = new CurseEffect(color);
        addTo(made, id);
        effect = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, id, made);
    }

    /** Gives the effect what it changes about whoever has it. */
    abstract void addTo(MobEffect effect, Identifier id);

    public Holder<MobEffect> effect() {
        return effect;
    }

    /** The same word as the id of the night hunter. */
    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Only because the game lets nobody else make one. */
    private static final class CurseEffect extends MobEffect {
        private CurseEffect(int color) {
            super(MobEffectCategory.HARMFUL, color);
        }
    }
}

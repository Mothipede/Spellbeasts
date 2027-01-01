package dev.spellbeasts.beast;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

/**
 * A beast that has killed a player, as it will be when it comes back. The kind is kept as a plain id, so that one from a
 * missing add-on stays on the list until its kind is there again.
 */
public record Foe(Identifier type, int level, String name) {
    static final Codec<Foe> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("type").forGetter(Foe::type),
            Codec.INT.optionalFieldOf("level", 1).forGetter(Foe::level),
            Codec.STRING.fieldOf("name").forGetter(Foe::name)
    ).apply(instance, Foe::new));

    /** For example "Emberwolf IV, <i>Old Ashjaw</i>", in the beast's colour. */
    Component displayName() {
        BeastType<?> known = BeastTypes.get(type);
        Component kind = known == null ? Component.literal(type.toString()) : known.displayName();
        MutableComponent withLevel = Component.translatable("spellbeasts.beast_with_level", kind, Component.translatable("enchantment.level." + level));
        return Component.translatable("spellbeasts.beast_with_name", withLevel, Component.literal(name).withStyle(ChatFormatting.ITALIC))
                .withColor(known == null ? 0xAAAAAA : known.color());
    }
}

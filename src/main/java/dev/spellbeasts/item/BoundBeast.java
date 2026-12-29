package dev.spellbeasts.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * One beast held by an item. The type is kept as a plain id, so a beast from a missing add-on or a newer version
 * stays on the item untouched and comes back when its type does.
 *
 * @param name what it is called, if it once killed a player
 */
public record BoundBeast(Identifier type, int level, boolean elder, Optional<String> name) {
    public static final int MIN_LEVEL = 1;
    /** Highest level that joining two equal beasts can reach. */
    public static final int MAX_MERGED_LEVEL = 5;
    public static final int MAX_LEVEL = 7;

    public static final Codec<BoundBeast> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("type").forGetter(BoundBeast::type),
            Codec.INT.optionalFieldOf("level", MIN_LEVEL).forGetter(BoundBeast::level),
            Codec.BOOL.optionalFieldOf("elder", false).forGetter(BoundBeast::elder),
            Codec.STRING.optionalFieldOf("name").forGetter(BoundBeast::name)
    ).apply(instance, BoundBeast::new));

    public static final StreamCodec<ByteBuf, BoundBeast> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, BoundBeast::type,
            ByteBufCodecs.VAR_INT, BoundBeast::level,
            ByteBufCodecs.BOOL, BoundBeast::elder,
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), BoundBeast::name,
            BoundBeast::new);

    public BoundBeast {
        level = Math.clamp(level, MIN_LEVEL, MAX_LEVEL);
    }

    public BoundBeast(Identifier type, int level, boolean elder) {
        this(type, level, elder, Optional.empty());
    }

    public BoundBeast(BeastType<?> type, int level) {
        this(type.id(), level, false);
    }

    /** The same beast after it has grown. */
    public BoundBeast oneHigher() {
        return new BoundBeast(type, level + 1, elder, name);
    }

    /** The registered type, or null if nothing by this id is installed. */
    @Nullable
    public BeastType<?> resolve() {
        return BeastTypes.get(type);
    }

    /** For example "Emberwolf III" or "Emberwolf IV, <i>Old Ashjaw</i>", in the beast's colour. An unknown beast shows its id. */
    public Component displayName() {
        BeastType<?> known = resolve();
        Component kind = known == null ? Component.literal(type.toString()) : known.displayName();
        MutableComponent withLevel = Component.translatable("spellbeasts.beast_with_level", kind, Component.translatable("enchantment.level." + level));
        return name.map(called -> Component.translatable("spellbeasts.beast_with_name", withLevel,
                        Component.literal(called).withStyle(ChatFormatting.ITALIC)))
                .orElse(withLevel)
                .withColor(known == null ? 0xAAAAAA : known.color());
    }

    /** Whether this beast is stronger than the other: elders first, then by level. */
    public boolean isStrongerThan(BoundBeast other) {
        return elder != other.elder ? elder : level > other.level;
    }
}

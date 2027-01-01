package dev.spellbeasts.trophy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import org.jspecify.annotations.Nullable;

/** Which beast stands on a trophy. That of a super rare spell boss also says who won it and when. */
public record Trophy(Identifier beast, boolean isRare, Optional<Win> win) {
    /** @param day the day of the world, as the debug screen counts it */
    public record Win(String player, int day) {
        static final Codec<Win> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("player").forGetter(Win::player),
                Codec.INT.fieldOf("day").forGetter(Win::day)
        ).apply(instance, Win::new));
        static final StreamCodec<ByteBuf, Win> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Win::player, ByteBufCodecs.VAR_INT, Win::day, Win::new);
    }

    /** The first of these that it has. Some are silent until they fight. */
    private static final List<String> VOICES = List.of("ambient", "hoot", "bellow", "rattle", "heartbeat", "sniff", "hurt");

    static final Codec<Trophy> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("beast").forGetter(Trophy::beast),
            Codec.BOOL.optionalFieldOf("rare", false).forGetter(Trophy::isRare),
            Win.CODEC.optionalFieldOf("win").forGetter(Trophy::win)
    ).apply(instance, Trophy::new));
    static final StreamCodec<ByteBuf, Trophy> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, Trophy::beast, ByteBufCodecs.BOOL, Trophy::isRare,
            ByteBufCodecs.optional(Win.STREAM_CODEC), Trophy::win, Trophy::new);

    /** One that nobody has won. */
    public Trophy(Identifier beast, boolean isRare) {
        this(beast, isRare, Optional.empty());
    }

    /** Whether it is one of the great ones, with a super rare spell boss. */
    public boolean isGreat() {
        return isRare && type() != null && type().isBoss();
    }

    /** Null if the beast isn't in the game any more. */
    public @Nullable BeastType<?> type() {
        return BeastTypes.get(beast);
    }

    /** What it says when it is touched. */
    public Optional<SoundEvent> voice() {
        return VOICES.stream().flatMap(name -> BuiltInRegistries.SOUND_EVENT.getOptional(beast.withPath(id -> "beast." + id + "." + name)).stream()).findFirst();
    }

    Component name() {
        BeastType<?> type = type();
        return type == null ? Component.translatable("block.spellbeasts.boss_trophy")
                : Component.translatable(isGreat() ? "spellbeasts.trophy.great" : isRare ? "spellbeasts.trophy.rare" : "spellbeasts.trophy.of", type.entity().getDescription());
    }
}

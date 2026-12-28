package dev.spellbeasts.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;

/**
 * Component {@code spellbeasts:heat}. Read and change it only through {@link BeastItems}.
 *
 * @param coolsAt world time at which the item is cold again
 * @param mark    random number that tells this stack apart from others. A projectile carries a copy of the weapon that
 *                fired it; the mark is how the real weapon is found again.
 */
public record Heat(long coolsAt, long mark) {
    public static final Codec<Heat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("cools_at").forGetter(Heat::coolsAt),
            Codec.LONG.fieldOf("mark").forGetter(Heat::mark)
    ).apply(instance, Heat::new));

    public static final StreamCodec<ByteBuf, Heat> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, Heat::coolsAt,
            ByteBufCodecs.LONG, Heat::mark,
            Heat::new);
}

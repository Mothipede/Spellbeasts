package dev.spellbeasts.beast.mockmonkey;

import dev.spellbeasts.Spellbeasts;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Tells the server that a sneaking player has swung a weapon with a Mockmonkey at nothing. The server checks the rest. */
public record ThrowPayload() implements CustomPacketPayload {
    public static final Type<ThrowPayload> TYPE = new Type<>(Spellbeasts.id("throw_weapon"));
    static final StreamCodec<ByteBuf, ThrowPayload> CODEC = StreamCodec.unit(new ThrowPayload());

    @Override
    public Type<ThrowPayload> type() {
        return TYPE;
    }
}

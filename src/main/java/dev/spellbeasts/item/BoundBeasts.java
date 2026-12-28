package dev.spellbeasts.item;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Component {@code spellbeasts:beasts}. Immutable. Read and change it only through {@link BeastItems}. */
public record BoundBeasts(List<BoundBeast> beasts) {
    public static final BoundBeasts EMPTY = new BoundBeasts(List.of());
    public static final Codec<BoundBeasts> CODEC = BoundBeast.CODEC.listOf().xmap(BoundBeasts::new, BoundBeasts::beasts);
    public static final StreamCodec<ByteBuf, BoundBeasts> STREAM_CODEC =
            BoundBeast.STREAM_CODEC.apply(ByteBufCodecs.list()).map(BoundBeasts::new, BoundBeasts::beasts);

    public BoundBeasts {
        beasts = List.copyOf(beasts);
    }

    @Nullable
    public BoundBeast get(Identifier type) {
        for (BoundBeast beast : beasts) {
            if (beast.type().equals(type)) {
                return beast;
            }
        }
        return null;
    }

    /** Adds the beast, or replaces the one of the same type in its place. */
    public BoundBeasts with(BoundBeast beast) {
        List<BoundBeast> list = new ArrayList<>(beasts);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).type().equals(beast.type())) {
                list.set(i, beast);
                return new BoundBeasts(list);
            }
        }
        list.add(beast);
        return new BoundBeasts(list);
    }

    public BoundBeasts without(Identifier type) {
        return new BoundBeasts(beasts.stream().filter(beast -> !beast.type().equals(type)).toList());
    }
}

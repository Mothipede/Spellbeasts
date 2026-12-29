package dev.spellbeasts.item;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;

/** The components themselves. Everything outside this package goes through {@link BeastItems}. */
public final class ModComponents {
    static final DataComponentType<BoundBeasts> BEASTS = register("beasts", DataComponentType.<BoundBeasts>builder()
            .persistent(BoundBeasts.CODEC).networkSynchronized(BoundBeasts.STREAM_CODEC).cacheEncoding().build());
    static final DataComponentType<Heat> HEAT = register("heat", DataComponentType.<Heat>builder()
            .persistent(Heat.CODEC).networkSynchronized(Heat.STREAM_CODEC).build());
    /** Tells an item from all others while the Keymaster has a beast out of it. */
    static final DataComponentType<Long> MARK = register("mark", DataComponentType.<Long>builder()
            .persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());
    /** Which beast an essence comes from. */
    static final DataComponentType<Identifier> ESSENCE_OF = register("essence_of", DataComponentType.<Identifier>builder()
            .persistent(Identifier.CODEC).networkSynchronized(Identifier.STREAM_CODEC).build());

    /** On the weapon that killed Hundredhide: it can hold one of every beast. */
    static final DataComponentType<Unit> EVERY_HIDE = register("every_hide", DataComponentType.<Unit>builder()
            .persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC).build());

    private static <T> DataComponentType<T> register(String path, DataComponentType<T> type) {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Spellbeasts.id(path), type);
    }

    /** Loads this class, which registers the components. */
    public static void register() {
    }

    private ModComponents() {
    }
}

package dev.spellbeasts.curse;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.Spellbeasts;
import java.util.UUID;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * On a piece of armour that got its Curse of Binding from a beast, so that this one, and none that was there before, goes
 * away when the curse is lifted.
 *
 * @param owner the player who was killed
 * @param curse the id of the {@link DeathCurse.Curse}
 * @param beast the kind of beast that did it
 */
public record CurseMark(UUID owner, UUID curse, Identifier beast) {
    private static final Codec<CurseMark> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            UUIDUtil.CODEC.fieldOf("owner").forGetter(CurseMark::owner),
            UUIDUtil.CODEC.fieldOf("curse").forGetter(CurseMark::curse),
            Identifier.CODEC.fieldOf("beast").forGetter(CurseMark::beast)).apply(fields, CurseMark::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, CurseMark> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, CurseMark::owner, UUIDUtil.STREAM_CODEC, CurseMark::curse,
            Identifier.STREAM_CODEC, CurseMark::beast, CurseMark::new);

    public static final DataComponentType<CurseMark> COMPONENT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
            Spellbeasts.id("curse_mark"), DataComponentType.<CurseMark>builder().persistent(CODEC).networkSynchronized(STREAM_CODEC).build());

    /** Loads this class, which registers the component. */
    static void register() {
    }
}

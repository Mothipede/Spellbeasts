package dev.spellbeasts.hammer;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** The four kinds of block that hammers improve. What each tier does is told by its text in {@code hammers.json}. */
public enum TieredBlock implements StringRepresentable {
    ANVIL,
    SMITHING_TABLE,
    ENCHANTING_TABLE,
    GRINDSTONE;

    public static final int MAX_TIER = 2;
    static final Codec<TieredBlock> CODEC = StringRepresentable.fromEnum(TieredBlock::values);
    static final StreamCodec<ByteBuf, TieredBlock> STREAM_CODEC = ByteBufCodecs.enumCodec(TieredBlock.class, Enum::ordinal);

    /** The kind this block belongs to, or null. Worn anvils are anvils too. */
    @Nullable
    static TieredBlock of(BlockState state) {
        if (state.is(BlockTags.ANVIL)) return ANVIL;
        if (state.is(Blocks.SMITHING_TABLE)) return SMITHING_TABLE;
        if (state.is(Blocks.ENCHANTING_TABLE)) return ENCHANTING_TABLE;
        if (state.is(Blocks.GRINDSTONE)) return GRINDSTONE;
        return null;
    }

    /** The tier that every block of this kind has now. */
    public int tier() {
        return BlockTiers.of(this);
    }

    /** For example "Anvils". */
    Component label() {
        return Component.translatable("spellbeasts.tier." + getSerializedName());
    }

    /** For example "Anvils: tier 1 of 2". */
    public Component title(int tier) {
        return Component.translatable("spellbeasts.tier.title", label(), tier, MAX_TIER);
    }

    /** What this tier does and how to use it, with its numbers. */
    public Component effect(int tier) {
        return Component.translatable("spellbeasts.tier." + getSerializedName() + "." + tier);
    }

    /** The same in a few words, because the tooltip of a hammer lists all four kinds. */
    Component shortEffect(int tier) {
        return Component.translatable("spellbeasts.tier." + getSerializedName() + "." + tier + ".short");
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}

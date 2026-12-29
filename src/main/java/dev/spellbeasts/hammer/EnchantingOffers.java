package dev.spellbeasts.hammer;

import dev.spellbeasts.Spellbeasts;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;

/** Everything the three offers of an open enchanting table contain. Sent to its player on tier 2; vanilla only sends one hint each. */
public record EnchantingOffers(int containerId, List<List<EnchantmentInstance>> offers) implements CustomPacketPayload {
    public static final Type<EnchantingOffers> TYPE = new Type<>(Spellbeasts.id("enchanting_offers"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EnchantingOffers> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EnchantingOffers::containerId,
            StreamCodec.composite(Enchantment.STREAM_CODEC, EnchantmentInstance::enchantment,
                    ByteBufCodecs.VAR_INT, EnchantmentInstance::level, EnchantmentInstance::new)
                    .apply(ByteBufCodecs.list()).apply(ByteBufCodecs.list()), EnchantingOffers::offers,
            EnchantingOffers::new);
    /** The highest level that tables offer until a hammer improves them. */
    private static final int WEAK_LEVEL = 2;

    /** What a table of the current tier really gives. Weak tables keep the enchantment and lower its level. */
    public static List<EnchantmentInstance> limit(List<EnchantmentInstance> offer) {
        if (TieredBlock.ENCHANTING_TABLE.tier() >= 1) {
            return offer;
        }
        return offer.stream().map(one -> new EnchantmentInstance(one.enchantment(), Math.min(one.level(), WEAK_LEVEL))).toList();
    }

    @Override
    public Type<EnchantingOffers> type() {
        return TYPE;
    }
}

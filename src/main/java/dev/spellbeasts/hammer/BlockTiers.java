package dev.spellbeasts.hammer;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.config.SpellbeastsConfig;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * How far each kind of block has been improved: one number for the whole world, saved with it and sent to every player.
 *
 * <p>The tiers of the running world are kept in a static field, because items and block states are asked about them
 * without knowing their world. That is safe: a game runs one server at a time, and a client is in one world at a time.
 */
public final class BlockTiers extends SavedData {
    private static final Codec<BlockTiers> CODEC = Codec.unboundedMap(TieredBlock.CODEC, Codec.intRange(0, TieredBlock.MAX_TIER))
            .xmap(BlockTiers::new, tiers -> tiers.struck);
    // The game insists on a fixer for old data. Nothing in this one applies to ours.
    static final SavedDataType<BlockTiers> TYPE = new SavedDataType<>(Spellbeasts.id("block_tiers"),
            () -> new BlockTiers(Map.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private static volatile Map<TieredBlock, Integer> current = Map.of();

    /** The tiers that hammers have given. Kinds that no hammer has touched are missing. */
    private final Map<TieredBlock, Integer> struck;

    private BlockTiers(Map<TieredBlock, Integer> struck) {
        this.struck = new EnumMap<>(TieredBlock.class);
        this.struck.putAll(struck);
    }

    static void register() {
        PayloadTypeRegistry.clientboundPlay().register(Sync.TYPE, Sync.STREAM_CODEC);
        ServerLifecycleEvents.SERVER_STARTED.register(server -> current = server.getDataStorage().computeIfAbsent(TYPE).effective());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> forget());
        ServerPlayerEvents.JOIN.register(player -> ServerPlayNetworking.send(player, new Sync(current)));
    }

    static int of(TieredBlock kind) {
        return current.getOrDefault(kind, 0);
    }

    /** Whether this game is in a world with this mod. A client can also be on a server that doesn't have it. */
    public static boolean isKnown() {
        return !current.isEmpty();
    }

    /** When the game leaves a world, so that the next one doesn't get its tiers. */
    public static void forget() {
        current = Map.of();
    }

    /** Sets the tier of every block of this kind, for everyone and for good. */
    public static void set(MinecraftServer server, TieredBlock kind, int tier) {
        BlockTiers tiers = server.getDataStorage().computeIfAbsent(TYPE);
        tiers.struck.put(kind, tier);
        tiers.setDirty();
        current = tiers.effective();
        PlayerLookup.all(server).forEach(player -> ServerPlayNetworking.send(player, new Sync(current)));
    }

    /**
     * The tiers as they work, of all four kinds. Where the config leaves enchanting tables alone they already do what their
     * first tier gives, so they count as having it and no hammer is wasted on nothing.
     */
    private Map<TieredBlock, Integer> effective() {
        Map<TieredBlock, Integer> tiers = new EnumMap<>(TieredBlock.class);
        for (TieredBlock kind : TieredBlock.values()) {
            tiers.put(kind, struck.getOrDefault(kind, 0));
        }
        if (!SpellbeastsConfig.get().weakEnchantingTables || !SpellbeastsConfig.isExtended()) {
            tiers.merge(TieredBlock.ENCHANTING_TABLE, 1, Math::max);
        }
        return tiers;
    }

    /** Tells a client the tiers: when it joins, and whenever one changes. */
    public record Sync(Map<TieredBlock, Integer> tiers) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(Spellbeasts.id("block_tiers"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> STREAM_CODEC = ByteBufCodecs
                .<RegistryFriendlyByteBuf, TieredBlock, Integer, Map<TieredBlock, Integer>>map(
                        size -> new EnumMap<>(TieredBlock.class), TieredBlock.STREAM_CODEC, ByteBufCodecs.VAR_INT)
                .map(Sync::new, Sync::tiers);

        /** On a client whose server is another game. A server in the same game has already set them, maybe to newer ones. */
        public void receive() {
            current = tiers;
        }

        @Override
        public Type<Sync> type() {
            return TYPE;
        }
    }
}

package dev.spellbeasts.beast;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.BeastBook;
import dev.spellbeasts.item.BoundBeast;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Gives beasts back that something took out of a player's gear and then lost. They come as beast books: at once, or if the
 * player is dead or away, after the respawn or the next login. Saved with the world, so none is ever lost.
 */
public final class LostBeasts extends SavedData {
    private static final Codec<LostBeasts> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, BoundBeast.CODEC.listOf())
            .xmap(LostBeasts::new, lost -> lost.waiting);
    // The game insists on a fixer for old data. Nothing in this one applies to ours.
    private static final SavedDataType<LostBeasts> TYPE = new SavedDataType<>(Spellbeasts.id("lost_beasts"),
            () -> new LostBeasts(Map.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final Map<UUID, List<BoundBeast>> waiting;

    private LostBeasts(Map<UUID, List<BoundBeast>> waiting) {
        this.waiting = new HashMap<>(waiting);
    }

    public static void register() {
        ServerPlayerEvents.JOIN.register(player -> deliver(player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> deliver(newPlayer));
    }

    /** Gives this beast to the player as soon as possible. Call it exactly once for each beast that was taken. */
    public static void giveBack(MinecraftServer server, UUID player, BoundBeast beast) {
        LostBeasts lost = server.getDataStorage().computeIfAbsent(TYPE);
        List<BoundBeast> beasts = new ArrayList<>(lost.waiting.getOrDefault(player, List.of()));
        beasts.add(beast);
        lost.waiting.put(player, beasts);
        lost.setDirty();
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        if (online != null && online.isAlive()) {
            deliver(online);
        }
    }

    private static void deliver(ServerPlayer player) {
        LostBeasts lost = player.level().getServer().getDataStorage().computeIfAbsent(TYPE);
        // A dead player who logs in sees the death screen first; the books wait for the respawn.
        List<BoundBeast> beasts = player.isAlive() ? lost.waiting.remove(player.getUUID()) : null;
        if (beasts == null) {
            return;
        }
        lost.setDirty();
        for (BoundBeast beast : beasts) {
            ItemStack book = BeastBook.of(beast);
            player.sendSystemMessage(Component.translatable("spellbeasts.lost.returned", beast.displayName()));
            // Drops it at the player's feet if there is no room.
            player.getInventory().placeItemBackInInventory(book, Prediction.SERVER_ONLY);
        }
    }
}

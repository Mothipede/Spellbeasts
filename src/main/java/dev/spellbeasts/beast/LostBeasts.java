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
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Gives beasts back that something took out of a player's gear and then lost. They come as beast books: at once, or if the
 * player is dead or away, after the respawn or the next login. In a full inventory there is no place for a book, and on the
 * ground it could burn, so it waits until there is one. Saved with the world, so none is ever lost.
 *
 * <p>A beast that is out of its item only for a while is lent: it is noted here from the start, so that it comes back even
 * if the server stops or crashes in the middle. A beast that broke out and runs free is not in here, but saved with the
 * land it is on. That happens at other times, so a crash can still lose or double one of those.
 */
public final class LostBeasts extends SavedData {
    static final Codec<LostBeasts> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, BoundBeast.CODEC.listOf())
            .xmap(LostBeasts::new, LostBeasts::owed);
    // The game insists on a fixer for old data. Nothing in this one applies to ours.
    static final SavedDataType<LostBeasts> TYPE = new SavedDataType<>(Spellbeasts.id("lost_beasts"),
            () -> new LostBeasts(Map.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final Map<UUID, List<BoundBeast>> waiting;

    /** Out of their items right now. After a restart they are simply waiting, because whoever had them has them no more. */
    private final Map<UUID, List<BoundBeast>> lent = new HashMap<>();

    private LostBeasts(Map<UUID, List<BoundBeast>> waiting) {
        this.waiting = new HashMap<>(waiting);
    }

    public static void register() {
        ServerPlayerEvents.JOIN.register(LostBeasts::arrive);
        // The game writes down at once what a leaving player carries, but this only every few minutes. After a crash in
        // between, a beast would be in both or in neither. This holds the beasts of all players, so they are all written.
        ServerPlayerEvents.LEAVE.register(player -> {
            MinecraftServer server = player.level().getServer();
            // A server that stops has written them all just before it sends the first one away.
            if (!server.isStopped()) {
                server.getPlayerList().saveAll();
            }
            server.getDataStorage().scheduleSave();
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> arrive(newPlayer));
        // For those who had no room.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 == 0) {
                server.getPlayerList().getPlayers().forEach(LostBeasts::deliver);
            }
        });
    }

    /** Gives this beast to the player as soon as possible. Call it exactly once for each beast that was taken. */
    public static void giveBack(MinecraftServer server, UUID player, BoundBeast beast) {
        LostBeasts lost = server.getDataStorage().computeIfAbsent(TYPE);
        add(lost.waiting, player, beast);
        lost.setDirty();
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        if (online != null) {
            arrive(online);
        }
    }

    /** Notes a beast that has just been taken out of its item. Follow it with {@link #repay} or {@link #giveBackLent}. */
    public static void lend(MinecraftServer server, UUID player, BoundBeast beast) {
        LostBeasts lost = server.getDataStorage().computeIfAbsent(TYPE);
        add(lost.lent, player, beast);
        lost.setDirty();
    }

    /** A lent beast is back in its item. */
    public static void repay(MinecraftServer server, UUID player, BoundBeast beast) {
        LostBeasts lost = server.getDataStorage().computeIfAbsent(TYPE);
        lost.lent.computeIfPresent(player, (id, beasts) -> {
            beasts.remove(beast);
            return beasts.isEmpty() ? null : beasts;
        });
        lost.setDirty();
    }

    /** A lent beast can't go back into its item, so it comes as a book. */
    public static void giveBackLent(MinecraftServer server, UUID player, BoundBeast beast) {
        repay(server, player, beast);
        giveBack(server, player, beast);
    }

    private static void add(Map<UUID, List<BoundBeast>> to, UUID player, BoundBeast beast) {
        // A list that was loaded can't be changed.
        List<BoundBeast> beasts = new ArrayList<>(to.getOrDefault(player, List.of()));
        beasts.add(beast);
        to.put(player, beasts);
    }

    /** Everything players would have to get back if the server stopped now. */
    Map<UUID, List<BoundBeast>> owed() {
        Map<UUID, List<BoundBeast>> owed = new HashMap<>(waiting);
        lent.forEach((player, beasts) -> beasts.forEach(beast -> add(owed, player, beast)));
        return owed;
    }

    /** Gives the player what there is room for, and tells them if something has to wait. */
    private static void arrive(ServerPlayer player) {
        // A dead player who logs in sees the death screen first; the books wait for the respawn.
        if (player.isAlive() && !deliver(player)) {
            player.sendSystemMessage(Component.translatable("spellbeasts.lost.no_room"));
        }
    }

    /** Hands over as many books as the player has room for. @return whether that was all of them */
    private static boolean deliver(ServerPlayer player) {
        LostBeasts lost = player.level().getServer().getDataStorage().computeIfAbsent(TYPE);
        if (!player.isAlive() || !lost.waiting.containsKey(player.getUUID())) {
            return true;
        }
        // A list that was loaded can't be changed.
        List<BoundBeast> beasts = new ArrayList<>(lost.waiting.get(player.getUUID()));
        while (!beasts.isEmpty() && player.getInventory().getFreeSlot() != -1) {
            BoundBeast beast = beasts.removeFirst();
            player.sendSystemMessage(Component.translatable("spellbeasts.lost.returned", beast.displayName()));
            player.getInventory().placeItemBackInInventory(BeastBook.of(beast), Prediction.SERVER_ONLY);
            lost.setDirty();
        }
        if (beasts.isEmpty()) {
            lost.waiting.remove(player.getUUID());
        } else {
            lost.waiting.put(player.getUUID(), beasts);
        }
        return beasts.isEmpty();
    }
}

package dev.spellbeasts.gate;

import dev.spellbeasts.Spellbeasts;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/** Has land made in the background before somebody arrives there. Only for the server's own thread. */
final class Arrivals {
    private static final int KEEP_LOADED = 30 * 20;
    /** Asked for again well before the last one runs out. */
    private static final int ASK_AGAIN = 20 * 20;
    /** In chunks. Covers all places where the other end of a portal may stand. */
    private static final int RADIUS = 3;
    private static final TicketType TICKET = new TicketType(KEEP_LOADED, TicketType.FLAG_LOADING);

    private record Land(CompletableFuture<?> made, int askedAt) {
    }

    private static final Map<GlobalPos, Land> LANDS = new HashMap<>();

    static void register() {
        Registry.register(BuiltInRegistries.TICKET_TYPE, Spellbeasts.id("portal_arrival"), TICKET);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LANDS.clear());
    }

    /** Whether the land around this place is there. If not, the first call has it made. */
    static boolean isReady(ServerLevel level, BlockPos place) {
        return make(level, place).isDone();
    }

    /** Has the land around this place made, if nobody did yet. */
    static CompletableFuture<?> make(ServerLevel level, BlockPos place) {
        int now = level.getServer().getTickCount();
        LANDS.values().removeIf(land -> now - land.askedAt > ASK_AGAIN && land.made.isDone());
        GlobalPos key = GlobalPos.of(level.dimension(), new BlockPos(place.getX() >> 4, 0, place.getZ() >> 4));
        return LANDS.computeIfAbsent(key, chunk ->
            new Land(level.getChunkSource().addTicketAndLoadWithRadius(TICKET, ChunkPos.containing(place), RADIUS), now)).made;
    }

    private Arrivals() {
    }
}

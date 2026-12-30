package dev.spellbeasts.map;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.jspecify.annotations.Nullable;

/**
 * Looks for the closest lair, a little every tick. The game's own search, the one of {@code /locate}, does all of it at once: the
 * server would stand still for seconds. It also can't leave out lairs that are beaten already.
 *
 * <p>It goes outwards in square rings. Every step of a ring is one square of the structure set, in which there is one lair at most.
 */
final class LairSearch {
    /** How far away a lair may be at most, in blocks. */
    static final int FARTHEST = 10000;

    /** Where in a chunk the biome is asked for, and how far above or below the sea. */
    private static final int[][] SPOTS = {{8, 8}, {0, 0}, {15, 0}, {0, 15}, {15, 15}};
    private static final int[] HEIGHTS = {0, 80, -50, -100};

    /** Keeps the chunk that is being looked at until its lairs are worked out. */
    static final TicketType TICKET = new TicketType(30 * 20, TicketType.FLAG_LOADING);

    private final ServerLevel level;
    private final BlockPos from;
    private final int range;
    /** The biomes that land will have, whether it is there already or not. */
    private final NoiseBiomeResolver biomes;
    private final Predicate<StructureStart> wanted;
    /** The structure sets still to look through. The first is being looked through. */
    private final List<Map.Entry<RandomSpreadStructurePlacement, List<Holder<Structure>>>> sets;
    private int ring;
    /** The next square of the ring. */
    private int square;
    /** The chunk of this square, whose lairs are worked out in the background. Null until it is asked for. */
    private @Nullable CompletableFuture<ChunkResult<ChunkAccess>> chunk;
    private @Nullable StructureStart nearest;
    private double nearestDistance = Double.MAX_VALUE;

    /** Only knows lairs that are spread at random, as nearly everything in the game is. Strongholds aren't. */
    LairSearch(ServerLevel level, BlockPos from, int range, HolderSet<Structure> lairs, Predicate<StructureStart> wanted) {
        this.level = level;
        this.from = from;
        this.range = range;
        biomes = level.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(level.getChunkSource().randomState());
        this.wanted = wanted;
        Map<RandomSpreadStructurePlacement, List<Holder<Structure>>> found = new LinkedHashMap<>();
        for (Holder<Structure> lair : lairs) {
            for (StructurePlacement placement : level.getChunkSource().getGeneratorState().getPlacementsForStructure(lair)) {
                if (placement instanceof RandomSpreadStructurePlacement spread) {
                    found.computeIfAbsent(spread, key -> new ArrayList<>()).add(lair);
                }
            }
        }
        sets = new ArrayList<>(found.entrySet());
    }

    /** Whether there is nothing left to look at. At the very start this means that this dimension has no such lairs at all. */
    boolean isDone() {
        return sets.isEmpty();
    }

    /** The closest lair, once the search {@link #isDone}. Null if there is none. */
    @Nullable StructureStart nearest() {
        return nearest;
    }

    /** Whether it is worth looking again from here, after nothing was found. */
    boolean isFarFrom(BlockPos pos) {
        return Math.hypot(pos.getX() - from.getX(), pos.getZ() - from.getZ()) > range / 4.0;
    }

    /** Goes on for about so long. Always looks at one square at least, or a slow server would never find anything. Stops at one whose land isn't made yet. */
    void step(long nanos) {
        long end = System.nanoTime() + nanos;
        do {
            if (isDone()) {
                return;
            }
            RandomSpreadStructurePlacement spread = sets.getFirst().getKey();
            // A lair lies anywhere in its square, so one of the next ring can still be closer than one of this ring.
            double closestPossible = (ring - 1) * spread.spacing() * 16.0;
            if (closestPossible > Math.min(nearestDistance, range)) {
                sets.removeFirst();
                ring = 0;
                square = 0;
                continue;
            }
            if (!look(spread, sets.getFirst().getValue())) {
                return;
            }
            chunk = null;
            square++;
            if (square >= Math.max(1, 8 * ring)) {
                ring++;
                square = 0;
            }
        } while (System.nanoTime() < end);
    }

    /** Looks at the current square. @return false if it has to be looked at again in a later tick */
    private boolean look(RandomSpreadStructurePlacement spread, List<Holder<Structure>> lairs) {
        int x = 0;
        int z = 0;
        if (ring > 0) {
            // Once round the ring: along each of its four sides from one corner to just before the next.
            int along = square % (2 * ring) - ring;
            switch (square / (2 * ring)) {
                case 0 -> { x = along; z = -ring; }
                case 1 -> { x = ring; z = along; }
                case 2 -> { x = -along; z = ring; }
                default -> { x = -ring; z = -along; }
            }
        }
        ChunkPos pos = spread.getPotentialStructureChunk(level.getChunkSource().getGeneratorState().getLevelSeed(),
                (from.getX() >> 4) + x * spread.spacing(), (from.getZ() >> 4) + z * spread.spacing());
        double distance = Math.hypot(pos.getMiddleBlockX() - from.getX(), pos.getMiddleBlockZ() - from.getZ());
        // The biome rules out most squares. Only the others have to measure their land, which takes hundreds of times as long.
        if (distance >= Math.min(nearestDistance, range) || lairs.stream().noneMatch(lair -> hasBiomeFor(lair.value(), pos))) {
            return true;
        }
        if (chunk == null) {
            chunk = load(pos);
        }
        if (!chunk.isDone()) {
            return false;
        }
        ChunkAccess made = chunk.join().orElse(null);
        for (Holder<Structure> lair : lairs) {
            StructureStart start = made == null ? null : made.getStartForStructure(lair.value());
            if (start != null && wanted.test(start)) {
                nearest = start;
                nearestDistance = distance;
                break;
            }
        }
        return true;
    }

    /** Works out which structures begin in this chunk, and nothing more of it. */
    private CompletableFuture<ChunkResult<ChunkAccess>> load(ChunkPos pos) {
        ServerChunkCache chunks = level.getChunkSource();
        chunks.addTicket(new Ticket(TICKET, ChunkLevel.byStatus(ChunkStatus.STRUCTURE_STARTS)), pos);
        // Asked from another thread, because on its own the server waits for the answer.
        return CompletableFuture.supplyAsync(() -> chunks.getChunkFuture(pos.x(), pos.z(), ChunkStatus.STRUCTURE_STARTS, true), Util.backgroundExecutor())
                .thenCompose(Function.identity());
    }

    /** Whether the chunk has a biome for this lair at its corners or in its middle, at the surface or in the caves below. */
    private boolean hasBiomeFor(Structure lair, ChunkPos chunk) {
        for (int offset : HEIGHTS) {
            int y = QuartPos.fromBlock(Math.clamp(level.getSeaLevel() + offset, level.getMinY(), level.getMaxY()));
            for (int[] spot : SPOTS) {
                if (lair.biomes().contains(biomes.getNoiseBiome(QuartPos.fromBlock(chunk.getMinBlockX() + spot[0]), y,
                        QuartPos.fromBlock(chunk.getMinBlockZ() + spot[1])))) {
                    return true;
                }
            }
        }
        return false;
    }
}

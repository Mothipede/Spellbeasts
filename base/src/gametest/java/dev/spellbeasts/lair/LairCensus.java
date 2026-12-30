package dev.spellbeasts.lair;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.test.Gallery;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * Whether one can find the entrances of the lairs underground: makes some of them in a normal world and looks how far one gets from
 * the door through open caves. Also logs how often there is a lair, and how long the search takes: {@code -Pbeast=lair_census:caves}.
 */
public final class LairCensus implements FabricClientGameTest {
    /** Squares of the structure set to each side. */
    private static final int SQUARES = 9;
    /** So many are really made. */
    private static final int MADE = 16;
    /** Blocks around the door that are looked at. */
    private static final int AROUND = 64;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Gallery.isAskedFor("lair_census")) {
            return;
        }
        String asked = System.getProperty("spellbeasts.beast", "").replaceFirst("^lair_census:?", "");
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed("lairs")).create()) {
            for (BeastGroup group : BeastGroup.values()) {
                if (asked.isEmpty() || asked.equals(group.getSerializedName())) {
                    world.getServer().runOnServer(server -> count(server, group));
                }
            }
        }
    }

    private static void count(MinecraftServer server, BeastGroup group) {
        ServerLevel level = server.getLevel(group == BeastGroup.NETHER ? Level.NETHER : Level.OVERWORLD);
        Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Spellbeasts.id("lair_" + group.getSerializedName()));
        var spread = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).stream()
                .filter(set -> set.structures().stream().anyMatch(entry -> entry.structure().value() == structure))
                .map(set -> (RandomSpreadStructurePlacement) set.placement()).findFirst().orElseThrow();
        int asked = 0;
        int found = 0;
        int made = 0;
        long time = 0;
        Map<String, Integer> kinds = new TreeMap<>();
        var source = level.getChunkSource();
        for (int i = 0; i < 4 * SQUARES * SQUARES; i++) {
            ChunkPos chunk = spread.getPotentialStructureChunk(source.getGeneratorState().getLevelSeed(), (i % (2 * SQUARES) - SQUARES) * spread.spacing(),
                    (i / (2 * SQUARES) - SQUARES) * spread.spacing());
            long before = System.nanoTime();
            boolean isPlace = structure.findValidGenerationPoint(new Structure.GenerationContext(level.registryAccess(), source.getGenerator(), source.getGenerator().getBiomeSource(),
                    source.randomState().createClimateSampler(net.minecraft.world.level.levelgen.densityfunction.SamplerContext.builder().build()), source.randomState(),
                    level.getStructureTemplateManager(), level.getSeed(), chunk, level, structure.biomes()::contains)).isPresent();
            time += System.nanoTime() - before;
            asked++;
            if (!isPlace) {
                continue;
            }
            found++;
            StructureStart start = level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure);
            if (start == null || start.getPieces().isEmpty()) {
                continue;
            }
            LairPiece piece = (LairPiece) start.getPieces().getFirst();
            String kind = Lairs.designOf(group, piece).id();
            kinds.merge(kind, 1, Integer::sum);
            if (made < MADE && (group == BeastGroup.CAVES || group == BeastGroup.DEEP_CAVES || group == BeastGroup.NETHER)) {
                made++;
                walk(level, kind, piece);
            }
        }
        Spellbeasts.LOGGER.info("CENSUS {}: {} of {} squares have one {}, {} ms each", group.getSerializedName(), found, asked, kinds, time / 1_000_000 / asked);
    }

    /** From the door through the air, but not through the lair. */
    private static void walk(ServerLevel level, String kind, LairPiece piece) {
        BlockPos door = piece.inWorld(piece.entrance());
        BoundingBox own = piece.getBoundingBox();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        open.add(door);
        seen.add(door);
        int farthest = 0;
        boolean isSky = false;
        while (!open.isEmpty() && seen.size() < 150_000) {
            BlockPos at = open.poll();
            if (!own.isInside(at)) {
                farthest = Math.max(farthest, (int) Math.sqrt(at.distSqr(door)));
                isSky |= level.dimension() == Level.OVERWORLD && at.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
            }
            for (Direction side : Direction.values()) {
                BlockPos next = at.relative(side);
                BlockState state = Math.abs(next.getX() - door.getX()) > AROUND || Math.abs(next.getZ() - door.getZ()) > AROUND ? null : level.getBlockState(next);
                if (state != null && state.getFluidState().isEmpty() && state.getCollisionShape(level, next).isEmpty() && seen.add(next)) {
                    open.add(next);
                }
            }
        }
        long outside = seen.stream().filter(pos -> !own.isInside(pos)).count();
        Spellbeasts.LOGGER.info("CENSUS {} at {}: one gets {} blocks away, {} open blocks outside, sky {}", kind, door.toShortString(), farthest, outside, isSky);
    }
}

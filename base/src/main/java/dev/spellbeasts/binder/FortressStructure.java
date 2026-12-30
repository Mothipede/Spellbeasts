package dev.spellbeasts.binder;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.boss.Arena;
import dev.spellbeasts.boss.BossType;
import dev.spellbeasts.config.SpellbeastsConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import org.jspecify.annotations.Nullable;

/**
 * Lays out a fortress: a hut on the ground, stairs down, four or five rooms, the Key Hall and the arena. All but the hut lies
 * underground, so it fits into any land. Its data puts it in the last step of generation, so that it also clears away the trees
 * and piles of books that would block its door.
 *
 * <p>The way through leads ahead or to one side, which is the same for the whole fortress, and never back. All rooms are the
 * same size, so nothing can run into an earlier part, and even the longest stays within the 8 chunks that the game allows.
 */
public final class FortressStructure extends Structure {
    static final MapCodec<FortressStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            Codec.STRING.xmap(Fortress::byId, Fortress::id).fieldOf("elder").forGetter(structure -> structure.fortress)
    ).apply(instance, FortressStructure::new));

    /** Places in one chunk that are tried for the hut. */
    private static final int TRIES = 12;
    /** How much the ground may rise or fall in front of the door, so that one can simply walk in. */
    private static final int MAX_STEP = 1;
    /** The hut may stand this much higher than the land around it. So it is never on top of a bookcase. */
    private static final int MAX_CLIMB = 4;
    private static final int LAND_AROUND = 20;
    /** Blocks of ground left above the highest ceiling. */
    private static final int COVER = 3;
    /** Between the places where the height of the land is asked for. It has no narrow holes. */
    private static final int GRID = 8;
    /** Nothing is built closer to the bottom of the world, where the bedrock is. */
    private static final int BEDROCK = 6;

    private final Fortress fortress;

    private FortressStructure(StructureSettings settings, Fortress fortress) {
        super(settings);
        this.fortress = fortress;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BossType<?> boss = Fortresses.boss(fortress);
        if (boss == null || !SpellbeastsConfig.isExtended()) {
            return Optional.empty();
        }
        RandomSource random = context.random();
        for (int i = 0; i < TRIES; i++) {
            Direction ahead = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            BlockPos door = findDoor(context, context.chunkPos().getBlockAt(random.nextInt(16), 0, random.nextInt(16)), ahead);
            if (door != null) {
                List<StructurePiece> pieces = layOut(context, boss, door, ahead);
                return pieces.isEmpty() ? Optional.empty()
                        : Optional.of(new GenerationStub(door, builder -> pieces.forEach(builder::addPiece)));
            }
        }
        return Optional.empty();
    }

    /** This place at the right height for the door of the hut, or null if it can't stand here. */
    private static @Nullable BlockPos findDoor(GenerationContext context, BlockPos at, Direction ahead) {
        BlockPos front = at.relative(ahead, -GatePiece.YARD - 1);
        int height = height(context, front, Heightmap.Types.WORLD_SURFACE_WG);
        if (height <= context.chunkGenerator().getSeaLevel() + 1) {
            return null;
        }
        // Enough free ground in front of it, and none that would bury it.
        for (int away = 4; away <= 8; away += 4) {
            if (Math.abs(height(context, front.relative(ahead, -away), Heightmap.Types.WORLD_SURFACE_WG) - height) > MAX_STEP * away / 4) {
                return null;
            }
        }
        for (int side = -4; side <= 4; side += 4) {
            for (int in = 0; in <= GatePiece.LAST; in += 4) {
                BlockPos ground = at.relative(ahead, in).relative(ahead.getClockWise(), side);
                if (height(context, ground, Heightmap.Types.WORLD_SURFACE_WG) > height + 2) {
                    return null;
                }
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (height(context, at.relative(side, LAND_AROUND), Heightmap.Types.WORLD_SURFACE_WG) < height - MAX_CLIMB) {
                return null;
            }
        }
        return at.atY(height);
    }

    /** All pieces, or none if the ground here isn't deep enough. */
    private List<StructurePiece> layOut(GenerationContext context, BossType<?> boss, BlockPos door, Direction ahead) {
        RandomSource random = context.random();
        Direction aside = random.nextBoolean() ? ahead.getClockWise() : ahead.getCounterClockWise();
        List<RoomPiece.Kind> kinds = Util.shuffledCopy(RoomPiece.Kind.values(), random).subList(0, 4 + random.nextInt(2));
        // One turn is certain, so that it is never a single long corridor.
        int turn = random.nextInt(kinds.size());

        // First as if everything lay at the height of the door.
        List<StructurePiece> below = new ArrayList<>();
        Direction heading = ahead;
        BlockPos way = GatePiece.wayOut(door, ahead, 0).relative(ahead);
        for (int i = 0; i < kinds.size(); i++) {
            boolean turns = i == turn || random.nextBoolean();
            Direction exit = !turns ? heading : heading == ahead ? aside : ahead;
            below.add(new RoomPiece(fortress, kinds.get(i), way, heading, exit));
            way = RoomPiece.wayOut(way, heading, exit).relative(exit);
            heading = exit;
        }
        below.add(new KeyHallPiece(fortress, way, heading));
        below.add(new ArenaPiece(fortress, Arena.behind(boss, KeyHallPiece.wayOut(way, heading), heading)));

        // Then down, until the lowest ground above it covers the highest ceiling.
        BoundingBox all = StructurePiece.createBoundingBox(below.stream());
        int lowest = below.stream().mapToInt(piece -> lowestGround(context, piece.getBoundingBox())).min().orElseThrow();
        int flights = GatePiece.flights(all.maxY() + COVER + 1 - lowest);
        int down = flights * GatePiece.FLIGHT;
        if (all.minY() - down < context.heightAccessor().getMinY() + BEDROCK) {
            return List.of();
        }
        below.forEach(piece -> piece.move(0, -down, 0));
        below.addFirst(new GatePiece(fortress, door, ahead, flights));
        return below;
    }

    /** The lowest ground above this box, below any ink. */
    private static int lowestGround(GenerationContext context, BoundingBox box) {
        int lowest = Integer.MAX_VALUE;
        for (int x = box.minX(); x < box.maxX() + GRID; x += GRID) {
            for (int z = box.minZ(); z < box.maxZ() + GRID; z += GRID) {
                BlockPos pos = new BlockPos(Math.min(x, box.maxX()), 0, Math.min(z, box.maxZ()));
                lowest = Math.min(lowest, height(context, pos, Heightmap.Types.OCEAN_FLOOR_WG));
            }
        }
        return lowest;
    }

    /** The lowest free block here. */
    private static int height(GenerationContext context, BlockPos pos, Heightmap.Types type) {
        return context.chunkGenerator().getFirstFreeHeight(pos.getX(), pos.getZ(), type, context.heightAccessor(), context.randomState());
    }

    @Override
    public StructureType<?> type() {
        return Fortresses.FORTRESS;
    }
}

package dev.spellbeasts.places;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.binder.CampPiece;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Finds the spot for a {@link PlacePiece}. Which one, in which biomes and how often is plain data, in
 * {@code worldgen/structure} and {@code worldgen/structure_set}. As part of the terrain they only ever appear in chunks nobody
 * has seen yet.
 */
public final class PlaceStructure extends Structure {
    static final MapCodec<PlaceStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            StringRepresentable.fromEnum(Kind::values).fieldOf("place").forGetter(structure -> structure.kind),
            Codec.intRange(1, 4096).fieldOf("cell").forGetter(structure -> structure.cell)
    ).apply(instance, PlaceStructure::new));
    /** How much higher one side may be than the other. The terrain is smoothed around the place for the rest. */
    private static final int MAX_SLOPE = 4;

    private final Kind kind;
    /** The {@code spacing} of its structure set: in every square of so many chunks there is one place at most. */
    private final int cell;

    private PlaceStructure(StructureSettings settings, Kind kind, int cell) {
        super(settings);
        this.kind = kind;
        this.cell = cell;
    }

    int cell() {
        return cell;
    }

    /** Squares that touch, even at a corner, never have the same number. */
    static int look(ChunkPos chunk, int cell) {
        return Math.floorMod(Math.floorDiv(chunk.x(), cell) + 2 * Math.floorDiv(chunk.z(), cell), PlacePiece.LOOKS);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        // Anywhere in the chunk where all of it fits in.
        ChunkPos chunk = context.chunkPos();
        int west = chunk.getMinBlockX() + context.random().nextInt(17 - PlacePiece.SIZE);
        int north = chunk.getMinBlockZ() + context.random().nextInt(17 - PlacePiece.SIZE);
        int[] surface = heights(context, west, north, Heightmap.Types.WORLD_SURFACE_WG);
        int sea = context.chunkGenerator().getSeaLevel();
        int floor;
        if (kind == Kind.DROWNED_READING_ROOM) {
            floor = sea - ReadingRoomPiece.DEPTH;
            int[] bed = heights(context, west, north, Heightmap.Types.OCEAN_FLOOR_WG);
            // The whole room stands in the lake, but not in a hole that would need endless pillars.
            if (surface[4] > sea || bed[4] > sea - ReadingRoomPiece.LEAST_DEPTH || bed[0] < floor - ReadingRoomPiece.PILLARS) {
                return Optional.empty();
            }
        } else {
            floor = surface[2];
            if (surface[0] <= sea || surface[4] - surface[0] > MAX_SLOPE) {
                return Optional.empty();
            }
        }
        Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());
        BlockPos corner = new BlockPos(west, floor, north);
        int half = PlacePiece.SIZE / 2;
        return Optional.of(new GenerationStub(corner.offset(half, 0, half),
                pieces -> pieces.addPiece(kind.maker.make(corner, facing, look(chunk, cell)))));
    }

    /** The lowest free blocks above the ground, or with the other map above the water, at the corners and in the middle. Sorted. */
    private static int[] heights(GenerationContext context, int west, int north, Heightmap.Types type) {
        int last = PlacePiece.SIZE - 1;
        int[][] spots = {{0, 0}, {last, 0}, {0, last}, {last, last}, {last / 2, last / 2}};
        return Arrays.stream(spots).flatMapToInt(spot -> IntStream.of(context.chunkGenerator().getFirstFreeHeight(west + spot[0], north + spot[1],
                type, context.heightAccessor(), context.randomState()))).sorted().toArray();
    }

    @Override
    public StructureType<?> type() {
        return Places.PLACE;
    }

    /** What to build. The names are used in {@code worldgen/structure}. */
    enum Kind implements StringRepresentable {
        BINDER_CAMP("binder_camp", CampPiece::new),
        HUNTERS_HIDE("hunters_hide", HidePiece::new),
        BEAST_DEN("beast_den", DenPiece::new),
        BROKEN_WAGON("broken_wagon", WagonPiece::new),
        DROWNED_READING_ROOM("drowned_reading_room", ReadingRoomPiece::new);

        private final String name;
        final Maker maker;

        Kind(String name, Maker maker) {
            this.name = name;
            this.maker = maker;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /** Makes the piece with this corner, the one with the lowest coordinates. */
    interface Maker {
        PlacePiece make(BlockPos corner, Direction facing, int look);
    }
}
package dev.spellbeasts.places;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.lair.LairStructure;
import java.util.Arrays;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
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
    /** At least as high as every place. */
    private static final int HEIGHT = 20;
    /** Blocks between a place and a lair. */
    private static final int MARGIN = 8;
    /** Spots in one chunk that are looked at. Few, because a map in a barrel asks for many chunks at once. */
    private static final int TRIES = 2;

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
        if (!kind.isInPlay()) {
            // The game then takes another place of the same set for this spot.
            return Optional.empty();
        }
        for (int i = 0; i < TRIES; i++) {
            // Anywhere in the chunk where all of it fits in.
            BlockPos corner = context.chunkPos().getBlockAt(context.random().nextInt(17 - PlacePiece.SIZE), 0, context.random().nextInt(17 - PlacePiece.SIZE));
            OptionalInt floor = kind.isInLake() ? floorInLake(context, corner) : floorOnLand(context, corner);
            if (floor.isPresent() && !LairStructure.isAnyAt(context, around(corner.atY(floor.getAsInt())))) {
                Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());
                BlockPos at = corner.atY(floor.getAsInt());
                int half = PlacePiece.SIZE / 2;
                return Optional.of(new GenerationStub(at.offset(half, 0, half),
                        pieces -> pieces.addPiece(kind.maker.make(at, facing, look(context.chunkPos(), cell)))));
            }
        }
        return Optional.empty();
    }

    /** What the place and the land that is smoothed around it take up. */
    private static BoundingBox around(BlockPos corner) {
        return new BoundingBox(corner).encapsulate(corner.offset(PlacePiece.SIZE - 1, HEIGHT, PlacePiece.SIZE - 1)).inflatedBy(MARGIN);
    }

    /** Dry and nearly level ground. */
    private static OptionalInt floorOnLand(GenerationContext context, BlockPos corner) {
        int[] surface = heights(context, corner, Heightmap.Types.WORLD_SURFACE_WG);
        return surface[0] <= context.chunkGenerator().getSeaLevel() || surface[4] - surface[0] > MAX_SLOPE ? OptionalInt.empty() : OptionalInt.of(surface[2]);
    }

    /** The whole room stands in the lake, but not in a hole that would need endless pillars. */
    private static OptionalInt floorInLake(GenerationContext context, BlockPos corner) {
        int sea = context.chunkGenerator().getSeaLevel();
        int floor = sea - ReadingRoomPiece.DEPTH;
        int[] bed = heights(context, corner, Heightmap.Types.OCEAN_FLOOR_WG);
        return heights(context, corner, Heightmap.Types.WORLD_SURFACE_WG)[4] > sea || bed[4] > sea - ReadingRoomPiece.LEAST_DEPTH
                || bed[0] < floor - ReadingRoomPiece.PILLARS ? OptionalInt.empty() : OptionalInt.of(floor);
    }

    /** The lowest free blocks above the ground, or with the other map above the water, at the corners and in the middle. Sorted. */
    private static int[] heights(GenerationContext context, BlockPos corner, Heightmap.Types type) {
        int last = PlacePiece.SIZE - 1;
        int[][] spots = {{0, 0}, {last, 0}, {0, last}, {last, last}, {last / 2, last / 2}};
        return Arrays.stream(spots).flatMapToInt(spot -> IntStream.of(context.chunkGenerator().getFirstFreeHeight(corner.getX() + spot[0],
                corner.getZ() + spot[1], type, context.heightAccessor(), context.randomState()))).sorted().toArray();
    }

    @Override
    public StructureType<?> type() {
        return Places.PLACE;
    }

    /** What to build. The names are used in {@code worldgen/structure}. */
    enum Kind implements StringRepresentable {
        HUNTERS_HIDE("hunters_hide", HidePiece::new),
        BEAST_DEN("beast_den", DenPiece::new),
        BROKEN_WAGON("broken_wagon", WagonPiece::new),
        DROWNED_READING_ROOM("drowned_reading_room", ReadingRoomPiece::inInk),
        SUNKEN_READING_ROOM("sunken_reading_room", ReadingRoomPiece::inWater);

        private final String name;
        final Maker maker;

        Kind(String name, Maker maker) {
            this.name = name;
            this.maker = maker;
        }

        /** In the base mod beasts live only in lairs and cages, so the dens wait for the add-on. */
        boolean isInPlay() {
            return this != BEAST_DEN || SpellbeastsConfig.isExtended();
        }

        boolean isInLake() {
            return this == DROWNED_READING_ROOM || this == SUNKEN_READING_ROOM;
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

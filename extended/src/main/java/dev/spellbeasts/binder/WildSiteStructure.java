package dev.spellbeasts.binder;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.CaveFeature;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** Finds room for a big place in the Bookwild: dry and nearly level ground, a lake for the altar, or a hall of the caves. Where and how often is plain data, as for every structure. */
public final class WildSiteStructure extends Structure {
    static final MapCodec<WildSiteStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            StringRepresentable.fromEnum(Kind::values).fieldOf("site").forGetter(structure -> structure.kind)
    ).apply(instance, WildSiteStructure::new));
    /** How much higher one side may be than the other. The piece evens it out. */
    private static final int MAX_SLOPE = 7;
    /** The same among the spires, which have hardly any level ground. There the place is cut into the rock. */
    private static final int MAX_SLOPE_IN_SPIRES = 18;
    /** Between the places where the height of the land is asked for. */
    private static final int GRID = 10;
    /** The same for the altar's lake, and how many of the 25 places may be dry land. */
    private static final int LAKE_GRID = 7, MAX_DRY = 5;
    /** So many steps of this many blocks around the chunk it looks for a place. Together with half the size it has to stay below 8 chunks. */
    private static final int SEARCH = 3;
    private static final int STEP = 20;
    /** So much rock is left between an arena in the caves and the land above it. */
    private static final int ROCK_OVER_CAVE = 5;
    private static final int NOT_LEVEL = Integer.MIN_VALUE;

    private final Kind kind;

    private WildSiteStructure(StructureSettings settings, Kind kind) {
        super(settings);
        this.kind = kind;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int half = kind.size / 2;
        if (kind == Kind.ALTAR) {
            return onLake(context);
        }
        if (kind == Kind.CAVE_ARENA) {
            return inCaves(context);
        }
        // The nearest good place, because among the spires and lakes hardly any chunk would do.
        for (int slope : new int[] {MAX_SLOPE, MAX_SLOPE_IN_SPIRES}) {
            Optional<GenerationStub> place = findPlace(context, half, slope);
            if (place.isPresent()) {
                return place;
            }
        }
        return Optional.empty();
    }

    private Optional<GenerationStub> findPlace(GenerationContext context, int half, int slope) {
        for (BlockPos step : BlockPos.spiralAround(BlockPos.ZERO, SEARCH, Direction.EAST, Direction.SOUTH)) {
            BlockPos corner = context.chunkPos().getBlockAt(8 - half, 0, 8 - half).offset(step.getX() * STEP, 0, step.getZ() * STEP);
            int height = level(context, corner, slope);
            BlockPos at = corner.atY(height);
            GenerationStub place = new GenerationStub(at.offset(half, 0, half),
                    pieces -> pieces.addPiece(kind.make(at, Direction.Plane.HORIZONTAL.getRandomDirection(context.random()), context.random())));
            if (height != NOT_LEVEL && context.isValidBiome(place) && (slope <= MAX_SLOPE || isAmongSpires(context, at.offset(half, 0, half)))) {
                return Optional.of(place);
            }
        }
        return Optional.empty();
    }

    private static boolean isAmongSpires(GenerationContext context, BlockPos pos) {
        return context.noiseBiomeResolver().getNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getY()), QuartPos.fromBlock(pos.getZ()))
                .is(BookwildModule.BLACK_SPIRES);
    }

    /** The height of the land in this square, or {@link #NOT_LEVEL} if it is wet or too steep. */
    private int level(GenerationContext context, BlockPos corner, int slope) {
        int last = (kind.size - 1) / GRID;
        int[] heights = new int[(last + 1) * (last + 1)];
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int i = 0; i < heights.length; i++) {
            // Not in rows, so that a bad place shows after a few of them.
            int at = i * 31 % heights.length;
            int height = context.chunkGenerator().getFirstFreeHeight(corner.getX() + at / (last + 1) * GRID, corner.getZ() + at % (last + 1) * GRID,
                    Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
            heights[i] = height;
            lowest = Math.min(lowest, height);
            highest = Math.max(highest, height);
            // The surface counts the ink of the lakes, so a lake is as high as its shore.
            if (height <= context.chunkGenerator().getSeaLevel() || highest - lowest > slope) {
                return NOT_LEVEL;
            }
        }
        Arrays.sort(heights);
        return heights[heights.length / 2];
    }

    /** Only where nearly all of the island is in the ink. The lakes are ragged, so asking for all of it leaves hardly any altars. */
    private Optional<GenerationStub> onLake(GenerationContext context) {
        BlockPos middle = context.chunkPos().getBlockAt(8, context.chunkGenerator().getSeaLevel(), 8);
        int dry = 0;
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
                int bed = context.chunkGenerator().getFirstFreeHeight(middle.getX() + i * LAKE_GRID, middle.getZ() + j * LAKE_GRID,
                        Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
                if (bed >= middle.getY() && ++dry > MAX_DRY) {
                    return Optional.empty();
                }
            }
        }
        Direction ahead = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());
        int half = kind.size / 2;
        return Optional.of(new GenerationStub(middle, pieces -> pieces.addPiece(kind.make(middle.offset(-half, 0, -half), ahead, context.random()))));
    }

    /** In the nearest hall of the caves, if there is enough rock over it. */
    private Optional<GenerationStub> inCaves(GenerationContext context) {
        BlockPos middle = CaveFeature.middleOfHall(context.seed(), context.chunkPos().getMiddleBlockX(), context.chunkPos().getMiddleBlockZ());
        middle = middle.atY(Math.max(middle.getY(), CaveArenaPiece.LOWEST));
        int half = kind.size / 2;
        for (int x = -half; x <= half; x += half / 3) {
            for (int z = -half; z <= half; z += half / 3) {
                int land = context.chunkGenerator().getFirstFreeHeight(middle.getX() + x, middle.getZ() + z, Heightmap.Types.OCEAN_FLOOR_WG,
                        context.heightAccessor(), context.randomState());
                if (land < middle.getY() + CaveArenaPiece.roof(Math.hypot(x, z)) + ROCK_OVER_CAVE) {
                    return Optional.empty();
                }
            }
        }
        BlockPos corner = middle.offset(-half, 0, -half);
        Direction ahead = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());
        return Optional.of(new GenerationStub(middle, pieces -> pieces.addPiece(kind.make(corner, ahead, context.random()))));
    }

    @Override
    public StructureType<?> type() {
        return WildSites.SITE;
    }

    /** What to build. The names are used in {@code worldgen/structure}. */
    enum Kind implements StringRepresentable {
        RUIN("ruin", ArchivistRuin.SIZE),
        ARENA("arena", WildArenaPiece.SIZE),
        CAVE_ARENA("cave_arena", CaveArenaPiece.SIZE),
        ALTAR("altar", AltarPiece.SIZE);

        private final String name;
        private final int size;

        Kind(String name, int size) {
            this.name = name;
            this.size = size;
        }

        private StructurePiece make(BlockPos corner, Direction ahead, RandomSource random) {
            return switch (this) {
                case RUIN -> ArchivistRuin.any(corner, ahead, random);
                case ARENA -> new WildArenaPiece(corner, ahead);
                case CAVE_ARENA -> new CaveArenaPiece(corner, ahead);
                case ALTAR -> new AltarPiece(corner, ahead);
            };
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}

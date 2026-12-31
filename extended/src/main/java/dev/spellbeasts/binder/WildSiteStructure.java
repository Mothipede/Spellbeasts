package dev.spellbeasts.binder;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** Finds room for a big place in the Bookwild: dry and nearly level ground, or a lake for the altar. Where and how often is plain data, as for every structure. */
public final class WildSiteStructure extends Structure {
    static final MapCodec<WildSiteStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            StringRepresentable.fromEnum(Kind::values).fieldOf("site").forGetter(structure -> structure.kind)
    ).apply(instance, WildSiteStructure::new));
    /** How much higher one side may be than the other. The piece evens it out. */
    private static final int MAX_SLOPE = 7;
    /** Between the places where the height of the land is asked for. */
    private static final int GRID = 10;
    /** The same for the altar's lake, and how many of the 25 places may be dry land. */
    private static final int LAKE_GRID = 7, MAX_DRY = 5;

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
        BlockPos corner = context.chunkPos().getBlockAt(8 - half, 0, 8 - half);
        int[] heights = IntStream.rangeClosed(0, (kind.size - 1) / GRID).flatMap(i -> IntStream.rangeClosed(0, (kind.size - 1) / GRID)
                .map(j -> context.chunkGenerator().getFirstFreeHeight(corner.getX() + i * GRID, corner.getZ() + j * GRID,
                        Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState()))).sorted().toArray();
        // The surface counts the ink of the lakes, so a lake is as high as its shore.
        boolean isWet = Arrays.stream(heights).anyMatch(height -> height <= context.chunkGenerator().getSeaLevel());
        if (isWet || heights[heights.length - 1] - heights[0] > MAX_SLOPE) {
            return Optional.empty();
        }
        BlockPos at = corner.atY(heights[heights.length / 2]);
        Direction ahead = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());
        return Optional.of(new GenerationStub(at.offset(half, 0, half), pieces -> pieces.addPiece(kind.make(at, ahead))));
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
        return Optional.of(new GenerationStub(middle, pieces -> pieces.addPiece(kind.make(middle.offset(-half, 0, -half), ahead))));
    }

    @Override
    public StructureType<?> type() {
        return WildSites.SITE;
    }

    /** What to build. The names are used in {@code worldgen/structure}. */
    enum Kind implements StringRepresentable {
        RUIN("ruin", RuinPiece.SIZE),
        ARENA("arena", WildArenaPiece.SIZE),
        ALTAR("altar", AltarPiece.SIZE);

        private final String name;
        private final int size;

        Kind(String name, int size) {
            this.name = name;
            this.size = size;
        }

        private StructurePiece make(BlockPos corner, Direction ahead) {
            return switch (this) {
                case RUIN -> new RuinPiece(corner, ahead);
                case ARENA -> new WildArenaPiece(corner, ahead);
                case ALTAR -> new AltarPiece(corner, ahead);
            };
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}

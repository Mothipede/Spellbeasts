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
import net.minecraft.world.level.levelgen.structure.StructureType;

/** Finds dry and nearly level ground for a big place in the Bookwild. Where and how often is plain data, as for every structure. */
public final class WildSiteStructure extends Structure {
    static final MapCodec<WildSiteStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            StringRepresentable.fromEnum(Kind::values).fieldOf("site").forGetter(structure -> structure.kind)
    ).apply(instance, WildSiteStructure::new));
    /** How much higher one side may be than the other. The piece evens it out. */
    private static final int MAX_SLOPE = 7;
    /** Between the places where the height of the land is asked for. */
    private static final int GRID = 10;

    private final Kind kind;

    private WildSiteStructure(StructureSettings settings, Kind kind) {
        super(settings);
        this.kind = kind;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int half = kind.size / 2;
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

    @Override
    public StructureType<?> type() {
        return WildSites.SITE;
    }

    /** What to build. The names are used in {@code worldgen/structure}. */
    enum Kind implements StringRepresentable {
        RUIN("ruin", RuinPiece.SIZE),
        ARENA("arena", WildArenaPiece.SIZE);

        private final String name;
        private final int size;

        Kind(String name, int size) {
            this.name = name;
            this.size = size;
        }

        private SitePiece make(BlockPos corner, Direction ahead) {
            return this == RUIN ? new RuinPiece(corner, ahead) : new WildArenaPiece(corner, ahead);
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}

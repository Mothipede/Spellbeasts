package dev.spellbeasts.binder;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.lair.LairStructure;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** Finds dry and nearly level ground for a {@link SitePiece}. Where and how often is plain data, as for every structure. */
public final class BinderStructure extends Structure {
    static final MapCodec<BinderStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            StringRepresentable.fromEnum(Kind::values).fieldOf("site").forGetter(structure -> structure.kind)
    ).apply(instance, BinderStructure::new));
    /** How much higher one side of the yard may be than the other. The piece evens it out. */
    private static final int MAX_SLOPE = 6;
    /** So wide is the edge of a piece in which its ground runs out into the land. */
    private static final int EDGE = 4;
    /** At least as high as what stands above the ground. */
    private static final int HEIGHT = 24;
    /** Blocks between a camp or the hold and a lair. */
    private static final int MARGIN = 8;

    private final Kind kind;

    private BinderStructure(StructureSettings settings, Kind kind) {
        super(settings);
        this.kind = kind;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (kind == Kind.HOLD && !SpellbeastsConfig.get().keymaster) {
            return Optional.empty();
        }
        int half = kind.size / 2;
        BlockPos corner = context.chunkPos().getBlockAt(8 - half, 0, 8 - half);
        int[] heights = IntStream.of(EDGE, half, kind.size - 1 - EDGE).flatMap(x -> IntStream.of(EDGE, half, kind.size - 1 - EDGE)
                .map(z -> context.chunkGenerator().getFirstFreeHeight(corner.getX() + x, corner.getZ() + z,
                        Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState()))).sorted().toArray();
        int last = heights.length - 1;
        // Both this map and the sea count the water, so a lake is as high as its shore.
        boolean isWet = Arrays.stream(heights).anyMatch(height -> height <= context.chunkGenerator().getSeaLevel());
        if (isWet || heights[last] - heights[0] > MAX_SLOPE) {
            return Optional.empty();
        }
        BlockPos at = corner.atY(heights[last / 2]);
        if (LairStructure.isAnyAt(context, new BoundingBox(at).encapsulate(at.offset(kind.size - 1, HEIGHT, kind.size - 1)).inflatedBy(MARGIN))) {
            return Optional.empty();
        }
        RandomSource random = context.random();
        Direction ahead = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        return Optional.of(new GenerationStub(at.offset(half, 0, half), pieces -> pieces.addPiece(kind.make(at, ahead, random))));
    }

    @Override
    public StructureType<?> type() {
        return BinderModule.SITE;
    }

    /** What to build. The names are used in {@code worldgen/structure}. */
    enum Kind implements StringRepresentable {
        CAMP("camp", CampPiece.SIZE),
        HOLD("hold", HoldPiece.SIZE);

        private final String name;
        private final int size;

        Kind(String name, int size) {
            this.name = name;
            this.size = size;
        }

        private SitePiece make(BlockPos corner, Direction ahead, RandomSource random) {
            return this == HOLD ? new HoldPiece(corner, ahead)
                    : new CampPiece(corner, ahead, random.nextInt(CampPiece.LOOKS), random.nextInt(CampPiece.CAPTIVE_ONE_IN) == 0);
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}

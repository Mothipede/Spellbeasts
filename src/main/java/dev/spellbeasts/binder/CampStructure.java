package dev.spellbeasts.binder;

import com.mojang.serialization.MapCodec;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Finds a place for a Binders' camp: dry and nearly level ground. Where camps may be and how often is plain data, in
 * {@code worldgen/structure/binder_camp.json}. As part of the terrain they only ever appear in chunks nobody has seen yet.
 */
public final class CampStructure extends Structure {
    static final MapCodec<CampStructure> CODEC = simpleCodec(CampStructure::new);
    /** How much higher one side may be than the other. The terrain is smoothed around the camp for the rest. */
    private static final int MAX_SLOPE = 4;

    public CampStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        // One block inside the chunk, so the whole camp fits into it.
        ChunkPos chunk = context.chunkPos();
        int west = chunk.getMinBlockX() + 1;
        int north = chunk.getMinBlockZ() + 1;
        int last = CampPiece.SIZE - 1;
        int[] heights = {height(context, west, north), height(context, west + last, north), height(context, west, north + last),
                height(context, west + last, north + last), height(context, west + last / 2, north + last / 2)};
        Arrays.sort(heights);
        if (heights[0] <= context.chunkGenerator().getSeaLevel() || heights[4] - heights[0] > MAX_SLOPE) {
            return Optional.empty();
        }
        int floor = heights[2];
        Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());
        return Optional.of(new GenerationStub(new BlockPos(west + last / 2, floor, north + last / 2),
                pieces -> pieces.addPiece(new CampPiece(west, floor, north, facing))));
    }

    /** The lowest free block above the ground or water here. */
    private static int height(GenerationContext context, int x, int z) {
        return context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), context.randomState());
    }

    @Override
    public StructureType<?> type() {
        return BinderModule.CAMP;
    }
}

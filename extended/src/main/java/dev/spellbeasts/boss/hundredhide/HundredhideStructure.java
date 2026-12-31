package dev.spellbeasts.boss.hundredhide;

import com.mojang.serialization.MapCodec;
import dev.spellbeasts.boss.Arena;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Puts Hundredhide's arena onto the Golden Plains. Where and how often is data, in {@code worldgen/structure/hundredhide_arena.json}.
 * The Page is flat, so it only has to keep away from the edges, where the land begins to rise.
 */
final class HundredhideStructure extends Structure {
    static final MapCodec<HundredhideStructure> CODEC = simpleCodec(HundredhideStructure::new);
    /** From the middle to the outside of the rim. */
    private static final int OUTSIDE = HundredhideArena.RADIUS + 2;

    private HundredhideStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos middle = context.chunkPos().getMiddleBlockPosition(0);
        int ground = height(context, middle);
        for (int x = -OUTSIDE; x <= OUTSIDE; x += OUTSIDE) {
            for (int z = -OUTSIDE; z <= OUTSIDE; z += OUTSIDE) {
                if (height(context, middle.offset(x, 0, z)) != ground) {
                    return Optional.empty();
                }
            }
        }
        BlockPos lectern = middle.atY(ground);
        Direction door = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());
        return Optional.of(new GenerationStub(lectern,
                pieces -> pieces.addPiece(new HundredhidePiece(new Arena(HundredhideModule.TYPE, lectern, door)))));
    }

    /** The lowest free block here. */
    private static int height(GenerationContext context, BlockPos pos) {
        return context.chunkGenerator().getFirstFreeHeight(pos.getX(), pos.getZ(), Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), context.randomState());
    }

    @Override
    public StructureType<?> type() {
        return HundredhideModule.STRUCTURE;
    }
}

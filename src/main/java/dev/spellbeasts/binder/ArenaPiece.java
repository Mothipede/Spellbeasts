package dev.spellbeasts.binder;

import dev.spellbeasts.boss.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** The arena at the end of a fortress. The bosses' own {@link Arena} knows what it looks like. */
final class ArenaPiece extends FortressPiece {
    ArenaPiece(Fortress fortress, Arena arena) {
        super(Fortresses.ARENA, fortress, arena.bounds(), arena.door().getOpposite());
    }

    ArenaPiece(CompoundTag tag) {
        super(Fortresses.ARENA, tag);
    }

    /** Worked out from the box, because the game moves nothing but that when it moves a piece. */
    Arena arena() {
        BlockPos middle = boundingBox.getCenter();
        return new Arena(Fortresses.boss(fortress), middle.atY(boundingBox.minY() + 2), getOrientation().getOpposite());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
        if (fortress == Fortress.LONG_THUNDER) {
            openToTheSky(level, chunk);
        }
        arena().build(level, chunk);
    }

    /** This one is a roof under open sky, so here it lies at the bottom of a pit. */
    private void openToTheSky(WorldGenLevel level, BoundingBox chunk) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Math.max(chunk.minX(), boundingBox.minX() + 1); x <= Math.min(chunk.maxX(), boundingBox.maxX() - 1); x++) {
            for (int z = Math.max(chunk.minZ(), boundingBox.minZ() + 1); z <= Math.min(chunk.maxZ(), boundingBox.maxZ() - 1); z++) {
                // Down from the top, so that nothing is left hanging.
                for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z); y >= boundingBox.maxY(); y--) {
                    level.setBlock(pos.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }
}

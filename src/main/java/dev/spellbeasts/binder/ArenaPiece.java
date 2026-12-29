package dev.spellbeasts.binder;

import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.boss.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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

    /**
     * This one is a roof under open sky, so here it lies at the bottom of a pit. The sides of the pit are dark, because the
     * white clouds of the song would be hard to see in front of pale paper.
     */
    private void openToTheSky(WorldGenLevel level, BoundingBox chunk) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Math.max(chunk.minX(), boundingBox.minX()); x <= Math.min(chunk.maxX(), boundingBox.maxX()); x++) {
            for (int z = Math.max(chunk.minZ(), boundingBox.minZ()); z <= Math.min(chunk.maxZ(), boundingBox.maxZ()); z++) {
                boolean isSide = x == boundingBox.minX() || x == boundingBox.maxX() || z == boundingBox.minZ() || z == boundingBox.maxZ();
                // Down from the top, so that nothing is left hanging. Not WORLD_SURFACE_WG, which doesn't count trees.
                for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z); y >= (isSide ? boundingBox.minY() : boundingBox.maxY()); y--) {
                    pos.set(x, y, z);
                    if (!isSide) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    } else if (isPaleGround(level.getBlockState(pos))) {
                        level.setBlock(pos, fortress.wall.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    /** What the land is made of under its turf. Trees and bookcases at the edge of the pit stay as they are. */
    static boolean isPaleGround(BlockState state) {
        return state.is(BookwildBlocks.PRESSED_PAPER) || state.is(BookwildBlocks.PAPER_SOIL);
    }
}

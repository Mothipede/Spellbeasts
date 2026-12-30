package dev.spellbeasts.places;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A place that is a single piece, {@value #SIZE} blocks long and wide, and lies in a single chunk. Each kind comes in
 * {@value #LOOKS} looks, and neighbours always have different ones, see {@link PlaceStructure}.
 *
 * <p>Height 0 is the first block above the ground.
 */
public abstract class PlacePiece extends BuiltPiece {
    public static final int SIZE = 13;
    public static final int LOOKS = 4;
    /** If the ground is further down than this anywhere, it is no slope but a ravine. */
    private static final int DEEPEST = 6;
    /** How far above the middle the ground is looked for. Slopes are gentler than that. */
    private static final int HIGHEST = 4;

    protected final int look;

    protected PlacePiece(StructurePieceType type, BlockPos corner, int height, Direction facing, int look) {
        super(type, makeBoundingBox(corner.getX(), corner.getY(), corner.getZ(), facing, SIZE, height, SIZE), facing);
        this.look = look;
    }

    protected PlacePiece(StructurePieceType type, CompoundTag tag) {
        super(type, tag);
        look = tag.getIntOr("Look", 0);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("Look", look);
    }

    /** Called once, because the place lies in a single chunk. */
    @Override
    public final void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                  BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
        if (hasGround(level, chunk)) {
            build(level, chunk, random);
        }
    }

    protected abstract void build(WorldGenLevel level, BoundingBox chunk, RandomSource random);

    /** Ravines are cut into the land only after the place was chosen, so this can't be asked any earlier. */
    protected boolean hasGround(WorldGenLevel level, BoundingBox chunk) {
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                int depth = 1;
                while (depth <= DEEPEST && isReplaceableByStructures(getBlock(level, x, -depth, z, chunk))) {
                    depth++;
                }
                if (depth > DEEPEST) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The lowest free block above the ground at this spot, for whatever simply lies about there. */
    protected final int surface(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        int y = HIGHEST;
        while (y > -DEEPEST && !getBlock(level, x, y - 1, z, chunk).isSolid()) {
            y--;
        }
        return y;
    }

    /** Something that lies on the ground, however that rises and falls. */
    protected final void drop(WorldGenLevel level, BoundingBox chunk, BlockState state, int x, int z) {
        placeBlock(level, state, x, surface(level, chunk, x, z), z, chunk);
    }

    /** Trodden ground. No kind of dirt, because the trees come after this. */
    protected final void tread(WorldGenLevel level, BoundingBox chunk, RandomSource random, int x, int z) {
        int y = surface(level, chunk, x, z);
        Block ground = random.nextInt(3) == 0 ? Blocks.PACKED_MUD : Blocks.DIRT_PATH;
        put(level, chunk, ground, x, y - 1, z);
        put(level, chunk, Blocks.AIR, x, y, z);
    }
}

package dev.spellbeasts.binder;

import dev.spellbeasts.places.BuiltPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A place of the Binders in the open land, larger than a chunk. It is built chunk by chunk, so nothing but what lies in the
 * barrels may be left to the random source; see {@link #chance}. It makes its own level ground.
 *
 * <p>Height 0 is the first block above the ground. One comes in at low z.
 */
abstract class SitePiece extends BuiltPiece {
    static final int LORE_BOOKS = 4;

    /** Which layout it has, or 0 if there is only one. */
    protected final int look;

    SitePiece(StructurePieceType type, BlockPos corner, int size, int height, Direction ahead, int look) {
        super(type, makeBoundingBox(corner.getX(), corner.getY(), corner.getZ(), ahead, size, height, size), ahead);
        this.look = look;
    }

    SitePiece(StructurePieceType type, CompoundTag tag) {
        super(type, tag);
        look = tag.getIntOr("Look", 0);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("Look", look);
    }

    /**
     * A lectern, which has one of the {@link #LORE_BOOKS} in every second place. They say who the Archivists are and what they
     * want with the beasts. Call it once in each place.
     *
     * @param facing where whoever reads it stands
     */
    protected final void loreBook(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, Direction facing) {
        BlockPos pos = world(x, y, z);
        if (!chunk.isInside(pos)) {
            return;
        }
        int book = chance(x, y, z, LORE_BOOKS * 2) + 1;
        if (book <= LORE_BOOKS) {
            String key = "book.spellbeasts.archivists." + book;
            lectern(level, pos, facing, Component.translatable(key + ".title"),
                    Component.translatable(key + ".1"), Component.translatable(key + ".2"), Component.translatable(key + ".3"));
        } else {
            level.setBlock(pos, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, facing), Block.UPDATE_CLIENTS);
        }
    }

    /** Ground that many feet have trodden. No kind of dirt, because the trees come after this. */
    protected final void ground(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        boolean isCovered = getBlock(level, x, 0, z, chunk).isSolid();
        // In patches, because feet wear a way and not a pattern.
        int patch = chance(x / 3 * 3, -1, z / 3 * 3, 6);
        // A path under a block would turn into dirt.
        Block block = patch == 0 && chance(x, -1, z, 3) > 0 ? Blocks.GRAVEL
                : isCovered || patch == 1 || chance(x, -1, z, 5) == 0 ? Blocks.PACKED_MUD : Blocks.DIRT_PATH;
        put(level, chunk, block, x, -1, z);
        fillColumnDown(level, Blocks.DIRT.defaultBlockState(), x, -2, z, chunk);
    }
}

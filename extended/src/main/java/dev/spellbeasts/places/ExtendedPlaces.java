package dev.spellbeasts.places;

import dev.spellbeasts.bookwild.BookBlock;
import dev.spellbeasts.bookwild.BookwildBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Two more {@link Places}: the den, which leads to its beast, and a reading room that has sunk into the ink of the Bookwild. */
public final class ExtendedPlaces {
    static final StructurePieceType DEN = Places.piece("beast_den", DenPiece::new);
    static final StructurePieceType READING_ROOM = Places.piece("drowned_reading_room", ExtendedPlaces::drownedRoom);

    /** What the reading room is made of in the Bookwild. */
    private static final ReadingRoomPiece.Materials PAPER = new ReadingRoomPiece.Materials(BookwildBlocks.SHELF_PLANKS, BookwildBlocks.SHELF_STAIRS,
            BookwildBlocks.PAPER_LOG, BookwildBlocks.INK, BookwildBlocks.PAGE_BLOCK, Direction.Axis.Z,
            BookwildBlocks.PAGE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true),
            BookwildBlocks.BOOKS.stream().map(book -> book.defaultBlockState().setValue(BookBlock.FACING, Direction.UP)).toList(), "drowned");

    public static void register() {
        PlaceStructure.Kind.add("beast_den", DenPiece::new, false);
        PlaceStructure.Kind.add("drowned_reading_room", ExtendedPlaces::drownedRoom, true);
    }

    static ReadingRoomPiece drownedRoom(BlockPos corner, Direction facing, int look) {
        return new ReadingRoomPiece(READING_ROOM, corner, facing, look, PAPER);
    }

    private static ReadingRoomPiece drownedRoom(CompoundTag tag) {
        return new ReadingRoomPiece(READING_ROOM, tag, PAPER);
    }

    private ExtendedPlaces() {
    }
}

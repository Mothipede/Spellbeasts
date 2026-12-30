package dev.spellbeasts.places;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;

/** A hide that stands in for a lair in the tests of the maps. */
public final class TestLair {
    /** Only written down, not built. */
    public static StructureStart start(Structure structure, ChunkPos chunk, BlockPos corner) {
        return new StructureStart(structure, chunk, 0, new PiecesContainer(List.of(new HidePiece(corner, Direction.SOUTH, 0))));
    }

    private TestLair() {
    }
}

package dev.spellbeasts.boss.hundredhide;

import dev.spellbeasts.boss.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** The whole arena as one piece of a structure. The {@link Arena} itself knows what it looks like. */
final class HundredhidePiece extends StructurePiece {
    HundredhidePiece(Arena arena) {
        super(HundredhideModule.PIECE, 0, arena.bounds());
        setOrientation(arena.door());
    }

    HundredhidePiece(CompoundTag tag) {
        super(HundredhideModule.PIECE, tag);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        // The box and the direction say everything, and the game saves those.
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
        // The bounds of an arena begin two blocks below its lectern.
        BlockPos lectern = boundingBox.getCenter().atY(boundingBox.minY() + 2);
        new Arena(HundredhideModule.TYPE, lectern, getOrientation()).build(level, chunk);
    }
}

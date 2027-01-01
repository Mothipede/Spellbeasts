package dev.spellbeasts.binder;

import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.places.BuiltPiece;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** What the pieces of a fortress share: whose it is, and the light and the pools that go with that. */
abstract class FortressPiece extends BuiltPiece {
    final Fortress fortress;

    FortressPiece(StructurePieceType type, Fortress fortress, BoundingBox box, Direction ahead) {
        super(type, box, ahead);
        this.fortress = fortress;
    }

    FortressPiece(StructurePieceType type, CompoundTag tag) {
        super(type, tag);
        fortress = Fortress.byId(tag.getStringOr("Fortress", ""));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("Fortress", fortress.id());
    }

    final void hook(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, Direction facing) {
        placeBlock(level, Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(TripWireHookBlock.FACING, facing), x, y, z, chunk);
    }

    /** Light that belongs into the walls, the same kind as in the arena. */
    final Block lamp() {
        return switch (fortress) {
            case OLD_CINDER, NINE_SWORDS -> Blocks.SHROOMLIGHT;
            case GRANDMOTHER_SHELL -> Blocks.OCHRE_FROGLIGHT;
            case THE_QUIET_ONE -> Blocks.PEARLESCENT_FROGLIGHT;
            case LONG_THUNDER, SLOW_WINTER -> Blocks.SEA_LANTERN;
            case FATHER_FATHOM -> Blocks.VERDANT_FROGLIGHT;
        };
    }

    /** What stands in the basins. Lava is also a place to heat a weapon. */
    final Block pool() {
        return switch (fortress) {
            case OLD_CINDER -> Blocks.LAVA;
            case GRANDMOTHER_SHELL, THE_QUIET_ONE, FATHER_FATHOM -> BookwildBlocks.INK;
            case LONG_THUNDER, NINE_SWORDS, SLOW_WINTER -> Blocks.WATER;
        };
    }
}

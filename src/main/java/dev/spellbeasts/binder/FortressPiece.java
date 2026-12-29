package dev.spellbeasts.binder;

import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.bookwild.BookwildBlocks;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * What the pieces of a fortress share. In the coordinates of a piece z runs ahead, the way one walks in, and x across. For
 * the direction of a block that means: {@link #AHEAD} is z, and east is x.
 *
 * <p>Every change to the world goes through {@link #placeBlock}, which leaves alone what lies outside the given chunk.
 */
abstract class FortressPiece extends StructurePiece {
    static final Direction AHEAD = Direction.NORTH;
    static final Direction BACK = Direction.SOUTH;

    final Fortress fortress;

    FortressPiece(StructurePieceType type, Fortress fortress, BoundingBox box, Direction ahead) {
        super(type, 0, box);
        this.fortress = fortress;
        setOrientation(ahead);
    }

    FortressPiece(StructurePieceType type, CompoundTag tag) {
        super(type, tag);
        fortress = Fortress.byId(tag.getStringOr("Fortress", ""));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("Fortress", fortress.id());
    }

    /** Light that belongs into the walls, the same kind as in the arena. */
    final Block lamp() {
        return switch (fortress) {
            case OLD_CINDER -> Blocks.SHROOMLIGHT;
            case GRANDMOTHER_SHELL -> Blocks.OCHRE_FROGLIGHT;
            case THE_QUIET_ONE -> Blocks.PEARLESCENT_FROGLIGHT;
            case LONG_THUNDER -> Blocks.SEA_LANTERN;
            case FATHER_FATHOM -> Blocks.VERDANT_FROGLIGHT;
        };
    }

    /** What stands in the basins. Lava is also a place to heat a weapon. */
    final Block pool() {
        return switch (fortress) {
            case OLD_CINDER -> Blocks.LAVA;
            case GRANDMOTHER_SHELL, THE_QUIET_ONE, FATHER_FATHOM -> BookwildBlocks.INK;
            case LONG_THUNDER -> Blocks.WATER;
        };
    }

    final void fill(WorldGenLevel level, BoundingBox chunk, Block block, int x0, int y0, int z0, int x1, int y1, int z1) {
        BlockState state = block.defaultBlockState();
        generateBox(level, chunk, x0, y0, z0, x1, y1, z1, state, state, false);
    }

    final void put(WorldGenLevel level, BoundingBox chunk, Block block, int x, int y, int z) {
        placeBlock(level, block.defaultBlockState(), x, y, z, chunk);
    }

    final BlockPos world(int x, int y, int z) {
        return getWorldPos(x, y, z).immutable();
    }

    /**
     * Puts a creature here that stays, if this chunk is the one it stands in.
     *
     * @param prepare everything else that has to be set. A world that is being made saves a creature the moment it is added,
     *                so whatever is set later is lost
     */
    final <T extends Fighter> void settle(WorldGenLevel level, BoundingBox chunk, EntityType<T> type, int beastLevel,
                                          int x, int y, int z, Consumer<T> prepare) {
        BlockPos pos = world(x, y, z);
        T mob = chunk.isInside(pos) ? type.create(level.getLevel(), EntitySpawnReason.STRUCTURE) : null;
        if (mob != null) {
            mob.setBeastLevel(beastLevel);
            // Looks at whoever comes in.
            mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, getOrientation().getOpposite().toYRot(), 0);
            // Like packmates, so that a beast brings no pack.
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.REINFORCEMENT, null);
            mob.setPersistenceRequired();
            prepare.accept(mob);
            level.addFreshEntityWithPassengers(mob);
        }
    }
}

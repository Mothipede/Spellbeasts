package dev.spellbeasts.places;

import dev.spellbeasts.beast.Fighter;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * What everything has in common that the mod builds into the land: camps, fortresses and the small places. In the coordinates
 * of a piece z runs ahead, the way one walks in, and x across. For the direction of a block that means: {@link #AHEAD} is z,
 * and east is x.
 *
 * <p>Every change to the world goes through {@link #placeBlock}, which leaves alone what lies outside the given chunk.
 */
public abstract class BuiltPiece extends StructurePiece {
    protected static final Direction AHEAD = Direction.NORTH;
    protected static final Direction BACK = Direction.SOUTH;

    protected BuiltPiece(StructurePieceType type, BoundingBox box, Direction ahead) {
        super(type, 0, box);
        setOrientation(ahead);
    }

    protected BuiltPiece(StructurePieceType type, CompoundTag tag) {
        super(type, tag);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
    }

    protected final void fill(WorldGenLevel level, BoundingBox chunk, Block block, int x0, int y0, int z0, int x1, int y1, int z1) {
        BlockState state = block.defaultBlockState();
        generateBox(level, chunk, x0, y0, z0, x1, y1, z1, state, state, false);
    }

    protected final void put(WorldGenLevel level, BoundingBox chunk, Block block, int x, int y, int z) {
        placeBlock(level, block.defaultBlockState(), x, y, z, chunk);
    }

    /** From the coordinates of the piece to those of the world. */
    public final BlockPos world(int x, int y, int z) {
        return getWorldPos(x, y, z).immutable();
    }

    /** A container that rolls what is in it when somebody first opens it. */
    protected final void loot(WorldGenLevel level, BoundingBox chunk, RandomSource random, BlockState container,
                              ResourceKey<LootTable> loot, int x, int y, int z) {
        placeBlock(level, container, x, y, z, chunk);
        BlockPos pos = world(x, y, z);
        if (chunk.isInside(pos)) {
            RandomizableContainer.setBlockEntityLootTable(level, random, pos, loot);
        }
    }

    /**
     * Puts a creature here that stays, if this chunk is the one it stands in.
     *
     * @param prepare everything else that has to be set. A world that is being made saves a creature the moment it is added,
     *                so whatever is set later is lost
     */
    protected final <T extends Fighter> void settle(WorldGenLevel level, BoundingBox chunk, EntityType<T> type, int beastLevel,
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
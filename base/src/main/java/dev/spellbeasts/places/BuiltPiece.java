package dev.spellbeasts.places;

import dev.spellbeasts.beast.Fighter;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.network.Filterable;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * What everything has in common that the mod builds into the land: camps, holds, lairs and all the rest. In the coordinates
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

    /**
     * Two of the four directions mirror a piece. For stairs that face along x the game then forgets that a corner to the left is
     * now one to the right, so this swaps them.
     */
    @Override
    protected void placeBlock(WorldGenLevel level, BlockState state, int x, int y, int z, BoundingBox chunk) {
        boolean isWrong = getMirror() != Mirror.NONE && state.getBlock() instanceof StairBlock && state.getValue(StairBlock.FACING).getAxis() == Direction.Axis.X;
        super.placeBlock(level, isWrong ? state.setValue(StairBlock.SHAPE, switch (state.getValue(StairBlock.SHAPE)) {
            case INNER_LEFT -> StairsShape.INNER_RIGHT;
            case INNER_RIGHT -> StairsShape.INNER_LEFT;
            case OUTER_LEFT -> StairsShape.OUTER_RIGHT;
            case OUTER_RIGHT -> StairsShape.OUTER_LEFT;
            case STRAIGHT -> StairsShape.STRAIGHT;
        }) : state, x, y, z, chunk);
    }

    protected final void fill(WorldGenLevel level, BoundingBox chunk, Block block, int x0, int y0, int z0, int x1, int y1, int z1) {
        BlockState state = block.defaultBlockState();
        generateBox(level, chunk, x0, y0, z0, x1, y1, z1, state, state, false);
    }

    protected final void put(WorldGenLevel level, BoundingBox chunk, Block block, int x, int y, int z) {
        placeBlock(level, block.defaultBlockState(), x, y, z, chunk);
    }

    /** Like {@link #fill}, but old: here and there, and mostly in patches, the wall is cracked or overgrown. */
    protected final void masonry(WorldGenLevel level, BoundingBox chunk, Block main, List<Block> worn, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    BlockPos pos = getWorldPos(x, y, z);
                    boolean isPatch = roll(Math.floorDiv(pos.getX(), 3), Math.floorDiv(pos.getY(), 2), Math.floorDiv(pos.getZ(), 3), 5) < 2;
                    boolean isWorn = !worn.isEmpty() && roll(pos.getX(), pos.getY(), pos.getZ(), 20) < (isPatch ? 11 : 1);
                    put(level, chunk, isWorn ? worn.get(roll(pos.getZ(), pos.getY(), pos.getX(), worn.size())) : main, x, y, z);
                }
            }
        }
    }

    /**
     * A number from 0 up to this one, for things that are left to chance. It depends on the place alone: a piece that is
     * built chunk by chunk gets other random numbers for each.
     */
    protected final int chance(int x, int y, int z, int bound) {
        BlockPos pos = getWorldPos(x, y, z);
        return roll(pos.getX(), pos.getY(), pos.getZ(), bound);
    }

    private static int roll(int x, int y, int z, int bound) {
        long mix = x * 3129871L ^ z * 116129781L ^ y;
        mix = mix * mix * 42317861L + mix * 11;
        return (int) Math.floorMod(mix >> 16, (long) bound);
    }

    /** @param facing the side where it is high */
    protected final void stair(WorldGenLevel level, BoundingBox chunk, Block stairs, Direction facing, Half half, int x, int y, int z) {
        placeBlock(level, stairs.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half), x, y, z, chunk);
    }

    /** A board upright against a wall, for shutters, boxes and tables. @param facing away from the wall */
    protected final void board(WorldGenLevel level, BoundingBox chunk, Block trapdoor, Direction facing, int x, int y, int z) {
        placeBlock(level, trapdoor.defaultBlockState().setValue(TrapDoorBlock.FACING, facing).setValue(TrapDoorBlock.OPEN, true), x, y, z, chunk);
    }

    /** Where something stands, or any other question about a column of the piece. */
    public interface Spot {
        boolean at(int x, int z);
    }

    /**
     * One post of a railing, joined to its neighbours as the game would. Railings that turn or run round something need fences: a
     * trapdoor covers one side of its block only and leaves a gap at every corner.
     *
     * @param joins the rest of the railing, and the walls and posts that it ends at
     */
    protected final void rail(WorldGenLevel level, BoundingBox chunk, Block fence, Spot joins, int x, int y, int z) {
        BlockState state = fence.defaultBlockState();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), joins.at(x + side.getStepX(), z - side.getStepZ()));
        }
        placeBlock(level, state, x, y, z, chunk);
    }

    /**
     * Stairs along all four sides of a rectangle, with proper corners. Upside down they make a cornice under a ceiling or the
     * eaves of a roof, and upright the foot of a wall or the slope of a roof.
     *
     * @param isInside whether they lean against walls around the rectangle, or against something in the middle of it
     */
    protected final void ledge(WorldGenLevel level, BoundingBox chunk, Block stairs, Half half, boolean isInside, int y, int x0, int z0, int x1, int z1) {
        Direction near = isInside ? BACK : AHEAD;
        Direction left = isInside ? Direction.WEST : Direction.EAST;
        for (int x = x0 + 1; x < x1; x++) {
            stair(level, chunk, stairs, near, half, x, y, z0);
            stair(level, chunk, stairs, near.getOpposite(), half, x, y, z1);
        }
        for (int z = z0 + 1; z < z1; z++) {
            stair(level, chunk, stairs, left, half, x0, y, z);
            stair(level, chunk, stairs, left.getOpposite(), half, x1, y, z);
        }
        BlockState corner = stairs.defaultBlockState().setValue(StairBlock.HALF, half);
        StairsShape toRight = isInside ? StairsShape.INNER_RIGHT : StairsShape.OUTER_RIGHT;
        StairsShape toLeft = isInside ? StairsShape.INNER_LEFT : StairsShape.OUTER_LEFT;
        BlockState nearCorner = corner.setValue(StairBlock.FACING, near);
        BlockState farCorner = corner.setValue(StairBlock.FACING, near.getOpposite());
        placeBlock(level, nearCorner.setValue(StairBlock.SHAPE, toRight), x0, y, z0, chunk);
        placeBlock(level, nearCorner.setValue(StairBlock.SHAPE, toLeft), x1, y, z0, chunk);
        placeBlock(level, farCorner.setValue(StairBlock.SHAPE, toLeft), x0, y, z1, chunk);
        placeBlock(level, farCorner.setValue(StairBlock.SHAPE, toRight), x1, y, z1, chunk);
    }

    /** Rounds off the upper corners of a way through a wall, three wide with this in the middle of its top row. */
    protected final void arch(WorldGenLevel level, BoundingBox chunk, Block stairs, boolean isAcross, int x, int y, int z) {
        if (isAcross) {
            stair(level, chunk, stairs, Direction.WEST, Half.TOP, x - 1, y, z);
            stair(level, chunk, stairs, Direction.EAST, Half.TOP, x + 1, y, z);
        } else {
            stair(level, chunk, stairs, BACK, Half.TOP, x, y, z - 1);
            stair(level, chunk, stairs, AHEAD, Half.TOP, x, y, z + 1);
        }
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

    /** Places a lectern with a book on it. */
    public static void lectern(WorldGenLevel level, BlockPos pos, Direction facing, Component title, Component... pages) {
        level.setBlock(pos, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, facing).setValue(LecternBlock.HAS_BOOK, true), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(pos) instanceof LecternBlockEntity lectern) {
            ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
            book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(""), "", 0,
                Stream.of(pages).map(Filterable::passThrough).toList(), true));
            // A book's own title can't be translated, so the item name carries it.
            book.set(DataComponents.ITEM_NAME, title);
            lectern.setBook(book);
        }
    }

    /** So many candles, burning. */
    public static BlockState candles(int count) {
        return Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, count).setValue(CandleBlock.LIT, true);
    }
}

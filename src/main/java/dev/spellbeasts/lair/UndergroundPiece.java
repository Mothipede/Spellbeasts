package dev.spellbeasts.lair;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.minecart.Minecart;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * For lairs that one finds from a cave: a {@link Hollow} that opens the cave in front of the gate, so that there is room to see
 * it, and rock around the rooms that keeps out water, lava and other caves but leaves the rock that is there as it is.
 */
abstract class UndergroundPiece extends LairPiece {
    protected UndergroundPiece(StructurePieceType type, BlockPos door, Direction ahead, int left, int right, int below, int above, int before, int behind) {
        super(type, door, ahead, left, right, below, above, before, behind);
    }

    protected UndergroundPiece(StructurePieceType type, CompoundTag tag) {
        super(type, tag);
    }

    // Rock

    /** Makes sure of solid rock here. What is solid already stays, so that a wall in natural rock looks natural. */
    protected final void rock(WorldGenLevel level, BoundingBox chunk, Mix rock, int x, int y, int z) {
        if (isHere(chunk, x, z) && !isRock(getBlock(level, x, y, z, chunk))) {
            mix(level, chunk, rock, x, y, z);
        }
    }

    /** Sand and gravel don't count, because they fall as soon as something moves next to them. */
    private static boolean isRock(BlockState state) {
        return state.isSolidRender() && !(state.getBlock() instanceof FallingBlock);
    }

    /** Rock in a box and up to three blocks around it, in lumps, so that it isn't a box if it lies bare in a cave. */
    protected final void lump(WorldGenLevel level, BoundingBox chunk, Mix rock, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = x0 - 3; x <= x1 + 3; x++) {
            for (int z = z0 - 3; z <= z1 + 3; z++) {
                if (!isHere(chunk, x, z)) {
                    continue;
                }
                for (int y = y0 - 1; y <= y1 + 3; y++) {
                    int across = Math.max(0, Math.max(x0 - x, x - x1));
                    int along = Math.max(0, Math.max(z0 - z, z - z1));
                    int up = Math.max(0, Math.max(y0 - y, y - y1));
                    double away = Math.sqrt(across * across + along * along + up * up);
                    if (away <= 1 + 0.7 * chance(Math.floorDiv(x, 3), Math.floorDiv(y, 3), Math.floorDiv(z, 3), 4)) {
                        rock(level, chunk, rock, x, y, z);
                    }
                }
            }
        }
    }

    /**
     * The end of a cave in front of a gate: half of a flat dome that ends at the wall with the gate. Its floor is level, and at the
     * outer edge it runs up or down to wherever the floor of the cave is.
     *
     * @param x  its middle, across
     * @param z  its middle, ahead
     * @param wall the first z that is wall
     */
    protected record Hollow(int x, int z, double across, double up, double in, int wall) {
        /** How far the slope at its edge runs. */
        private static final int SLOPE = 5;
    }

    /** From the middle, which is 0, to the edge of its level floor, which is 1. */
    private double out(Hollow hollow, int x, int z) {
        double bump = 1 + 0.03 * chance(Math.floorDiv(x, 3), 0, Math.floorDiv(z, 3), 5);
        return Math.hypot((x - hollow.x) / hollow.across, (z - hollow.z) / hollow.in) * bump;
    }

    protected final boolean isLevel(Hollow hollow, int x, int z) {
        return z < hollow.wall && out(hollow, x, z) <= 1;
    }

    private int width() {
        return getOrientation().getAxis() == Direction.Axis.Z ? getBoundingBox().getXSpan() : getBoundingBox().getZSpan();
    }

    private boolean isOpen(Hollow hollow, int x, int y, int z) {
        // With a block left for the rock around it, within the box.
        if (z >= hollow.wall || y < 0 || x < 1 || z < 1 || x > width() - 2) {
            return false;
        }
        double out = out(hollow, x, z);
        if (out <= 1) {
            return y <= hollow.up * Math.sqrt(1 - 0.8 * out * out);
        }
        double slope = (out - 1) * Math.min(hollow.across, hollow.in);
        return slope <= Hollow.SLOPE && y >= Math.ceil(slope) && y <= 0.45 * hollow.up - 0.3 * slope;
    }

    protected final void hollow(WorldGenLevel level, BoundingBox chunk, Mix rock, Hollow hollow, int below) {
        int reach = Hollow.SLOPE + 2;
        for (int x = Math.max(0, hollow.x - Mth.ceil(hollow.across) - reach); x <= Math.min(width() - 1, hollow.x + Mth.ceil(hollow.across) + reach); x++) {
            for (int z = Math.max(0, hollow.z - Mth.ceil(hollow.in) - reach); z <= hollow.wall + 1; z++) {
                if (!isHere(chunk, x, z)) {
                    continue;
                }
                double slope = (out(hollow, x, z) - 1) * Math.min(hollow.across, hollow.in);
                if (z < hollow.wall && slope <= Hollow.SLOPE) {
                    // Where the cave goes deeper, a slope of rubble leads down.
                    for (int y = -1 - Math.max(0, Mth.ceil(slope)); y >= -below && !isRock(getBlock(level, x, y, z, chunk)); y--) {
                        mix(level, chunk, rock, x, y, z);
                    }
                }
                for (int y = 0; y <= hollow.up + 2; y++) {
                    if (isOpen(hollow, x, y, z)) {
                        put(level, chunk, Blocks.AIR, x, y, z);
                    } else if (isBeside(hollow, x, y, z)) {
                        BlockState state = getBlock(level, x, y, z, chunk);
                        // The cave stays open. Only what would run or fall in is held back, and the wall closed.
                        if (z >= hollow.wall || !state.getFluidState().isEmpty() || state.getBlock() instanceof FallingBlock) {
                            rock(level, chunk, rock, x, y, z);
                        }
                    }
                }
            }
        }
    }

    private boolean isBeside(Hollow hollow, int x, int y, int z) {
        return isOpen(hollow, x + 1, y, z) || isOpen(hollow, x - 1, y, z) || isOpen(hollow, x, y - 1, z) || isOpen(hollow, x, y + 1, z)
                || isOpen(hollow, x, y, z + 1) || isOpen(hollow, x, y, z - 1) || isOpen(hollow, x, y, z - 2);
    }

    /** Like {@link #path}, on the level floor of a hollow. */
    protected final void way(WorldGenLevel level, BoundingBox chunk, Hollow hollow, Mix trodden, int x0, int z0, int x1, int z1, double width) {
        double length = Math.max(1, Math.hypot(x1 - x0, z1 - z0));
        int reach = Mth.ceil(width);
        for (int x = Math.min(x0, x1) - reach; x <= Math.max(x0, x1) + reach; x++) {
            for (int z = Math.min(z0, z1) - reach; z <= Math.max(z0, z1) + reach; z++) {
                if (isHere(chunk, x, z) && isLevel(hollow, x, z)) {
                    double along = Math.clamp(((x - x0) * (x1 - x0) + (z - z0) * (z1 - z0)) / (length * length), 0, 1);
                    double away = Math.hypot(x - x0 - along * (x1 - x0), z - z0 - along * (z1 - z0));
                    double half = width / 2 + 0.6 * Math.sin(along * length * 0.7);
                    if (away <= half - 0.7 || away <= half + 0.4 && chance(x, 7, z, 3) > 0) {
                        mix(level, chunk, trodden, x, -1, z);
                    }
                }
            }
        }
    }

    // Small things

    /** Something that lies around on the level floor in front of the gate. */
    protected final void lie(WorldGenLevel level, BoundingBox chunk, Hollow hollow, BlockState state, int x, int z) {
        if (isLevel(hollow, x, z)) {
            put(level, chunk, state, x, 0, z);
        }
    }

    protected static BlockState along(Block log, Direction.Axis axis) {
        return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    protected final void beam(WorldGenLevel level, BoundingBox chunk, Block log, Direction.Axis axis, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    put(level, chunk, along(log, axis), x, y, z);
                }
            }
        }
    }

    /** A chain from this height down to the other. */
    protected final void chain(WorldGenLevel level, BoundingBox chunk, int x, int top, int bottom, int z) {
        beam(level, chunk, Blocks.IRON_CHAIN, Direction.Axis.Y, x, bottom, z, x, top, z);
    }

    protected final void hang(WorldGenLevel level, BoundingBox chunk, Block lantern, int x, int y, int z) {
        put(level, chunk, lantern.defaultBlockState().setValue(LanternBlock.HANGING, true), x, y, z);
    }

    /** A bowl on a post, with a fire that never goes out. */
    protected final void fire(WorldGenLevel level, BoundingBox chunk, Block post, boolean isSoul, int x, int y, int z) {
        put(level, chunk, post, x, y, z);
        put(level, chunk, isSoul ? Blocks.SOUL_SOIL : Blocks.NETHERRACK, x, y + 1, z);
        put(level, chunk, isSoul ? Blocks.SOUL_FIRE : Blocks.FIRE, x, y + 2, z);
    }

    protected final void candles(WorldGenLevel level, BoundingBox chunk, Block candle, int x, int y, int z, int count) {
        put(level, chunk, candle.defaultBlockState().setValue(CandleBlock.CANDLES, count).setValue(CandleBlock.LIT, true), x, y, z);
    }

    /** @param turn which way it looks, from 0 to 15 */
    protected static BlockState skull(Block skull, int turn) {
        return skull.defaultBlockState().setValue(SkullBlock.ROTATION, turn);
    }

    /** @param facing away from what it leans on */
    protected final void ladder(WorldGenLevel level, BoundingBox chunk, Direction facing, int x, int bottom, int top, int z) {
        for (int y = bottom; y <= top; y++) {
            put(level, chunk, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing), x, y, z);
        }
    }

    /** A cart, loaded with this. */
    protected final void cart(WorldGenLevel level, BoundingBox chunk, BlockState load, int x, int y, int z) {
        BlockPos pos = world(x, y, z);
        Minecart cart = chunk.isInside(pos) ? EntityTypes.MINECART.create(level.getLevel(), EntitySpawnReason.STRUCTURE) : null;
        if (cart != null) {
            cart.setPos(pos.getX() + 0.5, pos.getY() + 0.0625, pos.getZ() + 0.5);
            cart.setCustomDisplayBlockState(Optional.of(load));
            level.addFreshEntity(cart);
        }
    }
}

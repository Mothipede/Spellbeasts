package dev.spellbeasts.lair;

import java.util.function.IntBinaryOperator;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The room in which one fights the beast of a lair: an oval under a dome, with nothing on its floor. Beasts are up to two and a
 * half blocks wide, charge sixteen blocks far and need to see whom they attack. A pillar, a bay in the wall or a heap that is
 * higher than one block would stop their attacks, and one could stand behind it until they give up. So pillars become
 * {@link #ribs} that begin above everybody's heads, and altars and thrones stand in the wall, on a sill that nobody can jump on.
 *
 * <p>Build the {@link #shell} first, then the shells of the ways that lead here, and hollow out both afterwards.
 *
 * @param x      its middle, like z
 * @param floor  the lowest free block
 * @param across half its width, at least 12.5
 * @param in     half its length, at least 12.5
 * @param wall   the height of the room at its edge, at least 4
 * @param height the height of the room in the middle
 * @param end    the row in which its floor ends, at the {@link #sill}
 */
record Arena(int x, int floor, int z, double across, double in, int wall, int height, int end) {
    /** A whole oval, without a sill. */
    Arena(int x, int floor, int z, double across, double in, int wall, int height) {
        this(x, floor, z, across, in, wall, height, Integer.MAX_VALUE);
    }

    /** Every place on its floor. */
    Stream<BlockPos> places() {
        return BlockPos.betweenClosedStream(x - Mth.ceil(across), floor, z - Mth.ceil(in), x + Mth.ceil(across), floor, z + Mth.ceil(in))
                .filter(pos -> pos.getZ() < end && isIn(pos.getX(), pos.getZ())).map(BlockPos::immutable);
    }

    /** How far a column is from the middle. The room ends at 1. */
    double out(int atX, int atZ) {
        return Math.hypot((atX - x) / (across + 0.3), (atZ - z) / (in + 0.3));
    }

    boolean isIn(int atX, int atZ) {
        return out(atX, atZ) <= 1;
    }

    /** Where the dome is, exactly. */
    private double dome(int atX, int atZ) {
        double out = Math.min(1, out(atX, atZ));
        return floor + wall + (height - wall) * Math.sqrt(1 - out * out);
    }

    /** The lowest block of the dome, or above the wall. */
    int ceiling(int atX, int atZ) {
        return (int) Math.round(dome(atX, atZ));
    }

    /** The first block of the wall, from the middle to one side, in the row of this z. */
    int side(int atZ, int side) {
        int atX = x;
        while (isIn(atX, atZ)) {
            atX += side;
        }
        return atX;
    }

    interface Column {
        void at(int x, int z, double out);
    }

    private void each(LairPiece piece, BoundingBox chunk, int skin, Column column) {
        for (int atX = x - Mth.ceil(across) - skin; atX <= x + Mth.ceil(across) + skin; atX++) {
            for (int atZ = z - Mth.ceil(in) - skin; atZ <= z + Mth.ceil(in) + skin; atZ++) {
                if (piece.isHere(chunk, atX, atZ) && Math.hypot((atX - x) / (across + skin + 0.3), (atZ - z) / (in + skin + 0.3)) <= 1) {
                    column.at(atX, atZ, out(atX, atZ));
                }
            }
        }
    }

    /**
     * What the room is cut out of.
     *
     * @param skin  how thick its walls are
     * @param limit the first block in a column that has to stay as it is, or null
     */
    void shell(LairPiece piece, WorldGenLevel level, BoundingBox chunk, LairPiece.Mix rock, int skin, IntBinaryOperator limit) {
        each(piece, chunk, skin, (atX, atZ, out) -> {
            int top = ceiling(atX, atZ) + 1;
            piece.mix(level, chunk, rock, atX, floor - 2, atZ, atX, limit == null ? top : Math.min(top, limit.applyAsInt(atX, atZ) - 1), atZ);
        });
    }

    /** @param slab makes the dome smoother, or null */
    void hollow(LairPiece piece, WorldGenLevel level, BoundingBox chunk, LairPiece.Mix ground, Block slab) {
        each(piece, chunk, 0, (atX, atZ, out) -> {
            int ceiling = ceiling(atX, atZ);
            for (int y = floor; y < ceiling; y++) {
                piece.put(level, chunk, Blocks.AIR.defaultBlockState(), atX, y, atZ);
            }
            piece.mix(level, chunk, ground, atX, floor - 1, atZ);
            if (slab != null && dome(atX, atZ) < ceiling - 0.2) {
                piece.put(level, chunk, slab.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP), atX, ceiling - 1, atZ);
            }
        });
    }

    boolean isRim(int atX, int atZ) {
        return !isIn(atX, atZ) && (isIn(atX - 1, atZ) || isIn(atX + 1, atZ) || isIn(atX, atZ - 1) || isIn(atX, atZ + 1));
    }

    /** The blocks one sees around the room, but not where a way comes in. To paint the wall, never to make it uneven. */
    void rim(LairPiece piece, WorldGenLevel level, BoundingBox chunk, Column column) {
        each(piece, chunk, 1, (atX, atZ, out) -> {
            if (isRim(atX, atZ) && !piece.isFree(level, chunk, atX, floor, atZ)) {
                column.at(atX, atZ, out);
            }
        });
    }

    /**
     * Cuts off the back of the room with a wall as high as a sill that nobody can jump on. The altar, or whatever the lair is about,
     * stands on it, and the chest is in the middle of its front.
     */
    void sill(LairPiece piece, WorldGenLevel level, BoundingBox chunk, LairPiece.Mix rock, BlockState edge, Block stairs) {
        each(piece, chunk, 0, (atX, atZ, out) -> {
            if (atZ >= end) {
                piece.mix(level, chunk, rock, atX, floor, atZ, atX, sill() - 1, atZ);
                if (atZ == end) {
                    piece.put(level, chunk, edge, atX, sill() - 1, atZ);
                    if (Math.abs(atX - x) % 4 == 2) {
                        piece.put(level, chunk, edge, atX, floor, atZ);
                        piece.put(level, chunk, edge, atX, floor + 1, atZ);
                    }
                }
            }
        });
        // Under a whole block it couldn't be opened.
        piece.put(level, chunk, stairs.defaultBlockState().setValue(StairBlock.HALF, Half.TOP), x, floor + 1, end);
        piece.loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH), Lairs.LOOT, x, floor, end);
    }

    /** The lowest free block on the {@link #sill}. */
    int sill() {
        return floor + 3;
    }

    /** How far this column is from the nearest of so many lines that run out from the middle, in blocks. */
    double fromRib(int atX, int atZ, int count, double turn) {
        double angle = Math.atan2(atX - x, atZ - z) * count / (2 * Math.PI) - turn;
        double off = (angle - Math.round(angle)) * 2 * Math.PI / count;
        return Math.abs(off) < Math.PI / 2 ? Math.hypot(atX - x, atZ - z) * Math.abs(Math.sin(off)) : Double.MAX_VALUE;
    }

    /**
     * Ribs that spring from the wall and run up along the dome. Below them the wall shows the same block, so that they look like
     * pillars that carry the dome.
     *
     * @param turn where the first one is, from 0 for straight at the back up to 1 for where the second would be
     * @param from the height above the floor at which they begin, at least 5
     */
    void ribs(LairPiece piece, WorldGenLevel level, BoundingBox chunk, BlockState rib, Block stairs, int count, double turn, int from) {
        each(piece, chunk, 1, (atX, atZ, out) -> {
            if (fromRib(atX, atZ, count, turn) > 0.55) {
                return;
            }
            int ceiling = ceiling(atX, atZ);
            if (out > 1) {
                if (!piece.isFree(level, chunk, atX, floor, atZ)) {
                    for (int y = floor; y <= ceiling; y++) {
                        piece.put(level, chunk, rib, atX, y, atZ);
                    }
                }
                return;
            }
            boolean isEdge = !isIn(atX + Integer.signum(atX - x), atZ) || !isIn(atX, atZ + Integer.signum(atZ - z));
            if (isEdge) {
                for (int y = floor + from; y < ceiling; y++) {
                    piece.put(level, chunk, rib, atX, y, atZ);
                }
                piece.put(level, chunk, stairs.defaultBlockState().setValue(StairBlock.FACING, outwards(atX, atZ)).setValue(StairBlock.HALF, Half.TOP), atX, floor + from - 1, atZ);
            } else if (Math.hypot(atX - x, atZ - z) > 2.5) {
                piece.put(level, chunk, rib, atX, ceiling - 1, atZ);
            }
        });
    }

    /** The side of the nearest wall, for the direction of a block. In a piece north is ahead. */
    Direction outwards(int atX, int atZ) {
        if (Math.abs(atX - x) / across > Math.abs(atZ - z) / in) {
            return atX < x ? Direction.WEST : Direction.EAST;
        }
        return atZ < z ? Direction.SOUTH : Direction.NORTH;
    }
}

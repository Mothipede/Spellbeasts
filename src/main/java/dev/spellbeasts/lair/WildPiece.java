package dev.spellbeasts.lair;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Shapes without straight lines, and the small things that lie about. The lairs of the water, the swamp and the snow share it. */
abstract class WildPiece extends LairPiece {
    protected WildPiece(StructurePieceType type, BlockPos door, Direction ahead, int left, int right, int below, int above, int before, int behind) {
        super(type, door, ahead, left, right, below, above, before, behind);
    }

    protected WildPiece(StructurePieceType type, CompoundTag tag) {
        super(type, tag);
    }

    // Numbers

    /** Hills from 0 to 1, about this many blocks from one to the next. The same place always gives the same, like {@link #chance}. */
    protected final double noise(int x, int z, int scale, int salt) {
        int x0 = Math.floorDiv(x, scale);
        int z0 = Math.floorDiv(z, scale);
        double partX = smooth(Math.floorMod(x, scale) / (double) scale);
        double partZ = smooth(Math.floorMod(z, scale) / (double) scale);
        return Mth.lerp(partZ, Mth.lerp(partX, knot(x0, z0, scale, salt), knot(x0 + 1, z0, scale, salt)),
                Mth.lerp(partX, knot(x0, z0 + 1, scale, salt), knot(x0 + 1, z0 + 1, scale, salt)));
    }

    private double knot(int x, int z, int scale, int salt) {
        return chance(x * scale, salt, z * scale, 1000) / 999.0;
    }

    private static double smooth(double part) {
        return part * part * (3 - 2 * part);
    }

    /** What lies between the given points: {@code {at, value}}, rising by at. Beyond them it stays level. */
    protected static double curve(double[][] points, double at) {
        if (at <= points[0][0]) {
            return points[0][1];
        }
        for (int i = 1; i < points.length; i++) {
            if (at <= points[i][0]) {
                return Mth.lerp((at - points[i - 1][0]) / (points[i][0] - points[i - 1][0]), points[i - 1][1], points[i][1]);
            }
        }
        return points[points.length - 1][1];
    }

    /** How far this place is from the nearest point of a line through these places. */
    protected static double fromLine(double[][] line, double x, double z) {
        double nearest = Double.MAX_VALUE;
        for (int i = 1; i < line.length; i++) {
            double alongX = line[i][0] - line[i - 1][0];
            double alongZ = line[i][1] - line[i - 1][1];
            double part = Math.clamp(((x - line[i - 1][0]) * alongX + (z - line[i - 1][1]) * alongZ) / (alongX * alongX + alongZ * alongZ), 0, 1);
            nearest = Math.min(nearest, Math.hypot(x - line[i - 1][0] - part * alongX, z - line[i - 1][1] - part * alongZ));
        }
        return nearest;
    }

    /** Steps from this place to the rectangle. */
    protected static double away(int x, int z, int x0, int z0, int x1, int z1) {
        return Math.hypot(Math.max(0, Math.max(x0 - x, x - x1)), Math.max(0, Math.max(z0 - z, z - z1)));
    }

    // Shapes

    /** A ball of old rock. Strung together they make arches, roots and boulders. */
    protected final void ball(WorldGenLevel level, BoundingBox chunk, Mix mix, double x, double y, double z, double radius) {
        for (int atX = Mth.floor(x - radius); atX <= Mth.ceil(x + radius); atX++) {
            for (int atZ = Mth.floor(z - radius); atZ <= Mth.ceil(z + radius); atZ++) {
                if (isHere(chunk, atX, atZ)) {
                    for (int atY = Mth.floor(y - radius); atY <= Mth.ceil(y + radius); atY++) {
                        if (Mth.square(atX - x) + Mth.square(atY - y) + Mth.square(atZ - z) <= radius * radius) {
                            mix(level, chunk, mix, atX, atY, atZ);
                        }
                    }
                }
            }
        }
    }

    /** From one end to the other, both included, without gaps. */
    protected final void beam(WorldGenLevel level, BoundingBox chunk, BlockState state, double x0, double y0, double z0, double x1, double y1, double z1) {
        int steps = Mth.ceil(2 * Math.max(Math.abs(x1 - x0), Math.max(Math.abs(y1 - y0), Math.abs(z1 - z0))));
        for (int i = 0; i <= steps; i++) {
            double part = steps == 0 ? 0 : i / (double) steps;
            put(level, chunk, state, (int) Math.round(Mth.lerp(part, x0, x1)), (int) Math.round(Mth.lerp(part, y0, y1)), (int) Math.round(Mth.lerp(part, z0, z1)));
        }
    }

    protected static BlockState log(Block log, Direction.Axis axis) {
        return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    protected static BlockState upperSlab(Block slab) {
        return slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    }

    /** Glass or bars that fill a window in a wall which runs that way. Something has to stand on both sides of it. */
    protected static BlockState pane(Block pane, boolean isAcross) {
        return pane(pane, isAcross, true, true);
    }

    /**
     * It has to be told what it touches, because the game only looks at what is built after it, and that differs from chunk to chunk.
     *
     * @param before whether something stands beside it on the side of the lower x or z
     */
    protected static BlockState pane(Block pane, boolean isAcross, boolean before, boolean after) {
        BlockState state = pane.defaultBlockState();
        return isAcross ? state.setValue(IronBarsBlock.WEST, before).setValue(IronBarsBlock.EAST, after)
                : state.setValue(IronBarsBlock.SOUTH, before).setValue(IronBarsBlock.NORTH, after);
    }

    /** A fence that touches something on these sides, seen from the door. Like a {@link #pane}, it has to be told. */
    protected static BlockState fence(Block fence, Direction... sides) {
        BlockState state = fence.defaultBlockState();
        for (Direction side : sides) {
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), true);
        }
        return state;
    }

    // Small things

    /** On the land as it was, wherever that is. */
    protected final void lie(WorldGenLevel level, BoundingBox chunk, BlockState state, int x, int z) {
        int y = ground(x, z);
        if (y != ELSEWHERE) {
            put(level, chunk, state, x, y, z);
        }
    }

    protected final void hang(WorldGenLevel level, BoundingBox chunk, Block lantern, int x, int y, int z) {
        put(level, chunk, lantern.defaultBlockState().setValue(LanternBlock.HANGING, true), x, y, z);
    }

    protected final void candles(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, int count) {
        put(level, chunk, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, Math.clamp(count, 1, 4)).setValue(CandleBlock.LIT, true), x, y, z);
    }

    /** @param turn which way it looks, from 0 to 15 */
    protected final void skull(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, int turn) {
        put(level, chunk, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, turn), x, y, z);
    }
}

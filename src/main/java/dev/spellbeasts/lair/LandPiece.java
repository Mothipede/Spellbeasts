package dev.spellbeasts.lair;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * What the lairs on dry land have in common: land that is moved to fit them, trodden trails, winding ways down, and roots,
 * trunks and fallen pillars that go in any direction.
 */
abstract class LandPiece extends LairPiece {
    protected LandPiece(StructurePieceType type, BlockPos door, Direction ahead, int left, int right, int below, int above, int before, int behind) {
        super(type, door, ahead, left, right, below, above, before, behind);
    }

    protected LandPiece(StructurePieceType type, CompoundTag tag) {
        super(type, tag);
    }

    /** The first free block above the land once this lair has moved it, or {@link #ELSEWHERE}. */
    protected abstract int top(int x, int z);

    // Chance

    /** Rises and falls smoothly from 0 to 1, with hills of about this size. */
    protected final double noise(int x, int z, int size, int salt) {
        int cellX = Math.floorDiv(x, size);
        int cellZ = Math.floorDiv(z, size);
        double partX = smooth((x - cellX * size) / (double) size);
        double partZ = smooth((z - cellZ * size) / (double) size);
        return Mth.lerp(partZ, Mth.lerp(partX, corner(cellX, cellZ, salt), corner(cellX + 1, cellZ, salt)),
                Mth.lerp(partX, corner(cellX, cellZ + 1, salt), corner(cellX + 1, cellZ + 1, salt)));
    }

    private static double smooth(double part) {
        return part * part * (3 - 2 * part);
    }

    private double corner(int cellX, int cellZ, int salt) {
        return chance(cellX, salt, cellZ, 1000) / 999.0;
    }

    // The land

    /** Cuts the land in this column down, or heaps it up. */
    protected final void shape(WorldGenLevel level, BoundingBox chunk, int x, int z, int from, int to, Block surface, Block under) {
        if (from == ELSEWHERE || from == to) {
            return;
        }
        for (int y = to; y < from; y++) {
            put(level, chunk, Blocks.AIR, x, y, z);
        }
        for (int y = from - 1; y < to - 1; y++) {
            put(level, chunk, under, x, y, z);
        }
        put(level, chunk, surface, x, to - 1, z);
    }

    /** Blocks from this place to the rectangle, or 0 inside of it. */
    protected static double away(int x, int z, int x0, int z0, int x1, int z1) {
        return Math.hypot(Math.max(0, Math.max(x0 - x, x - x1)), Math.max(0, Math.max(z0 - z, z - z1)));
    }

    /** Something that lies on the ground. */
    protected final void lie(WorldGenLevel level, BoundingBox chunk, BlockState state, int x, int z) {
        int y = top(x, z);
        if (y != ELSEWHERE) {
            put(level, chunk, state, x, y, z);
        }
    }

    protected final void lie(WorldGenLevel level, BoundingBox chunk, Block block, int x, int z) {
        lie(level, chunk, block.defaultBlockState(), x, z);
    }

    // Ways

    /**
     * A way that winds through the land or the rock.
     *
     * @param points x, height of one's feet, and z of each bend
     * @param half   half its width
     * @param height from the floor to the ceiling
     */
    protected record Way(double half, int height, double[]... points) {
        /** What this column has to do with it, or null if it is further away than this. */
        Step at(int x, int z, double reach) {
            double nearest = half + reach;
            Step step = null;
            double before = 0;
            for (int i = 1; i < points.length; i++) {
                double[] from = points[i - 1];
                double[] to = points[i];
                double length = Math.hypot(to[0] - from[0], to[2] - from[2]);
                double part = Math.clamp(((x - from[0]) * (to[0] - from[0]) + (z - from[2]) * (to[2] - from[2])) / (length * length), 0, 1);
                double away = Math.hypot(x - Mth.lerp(part, from[0], to[0]), z - Mth.lerp(part, from[2], to[2]));
                if (away <= nearest) {
                    nearest = away;
                    // In half blocks, so that slabs make it easy to walk.
                    int floor = (int) Math.round(2 * Mth.lerp(part, from[1], to[1]));
                    step = new Step(away, before + part * length, Math.floorDiv(floor, 2), Math.floorMod(floor, 2) == 1);
                }
                before += length;
            }
            return step;
        }

        BoundingBox around(int reach) {
            int more = Mth.ceil(half) + reach;
            int x0 = Integer.MAX_VALUE;
            int z0 = Integer.MAX_VALUE;
            int x1 = Integer.MIN_VALUE;
            int z1 = Integer.MIN_VALUE;
            for (double[] point : points) {
                x0 = Math.min(x0, Mth.floor(point[0]) - more);
                z0 = Math.min(z0, Mth.floor(point[2]) - more);
                x1 = Math.max(x1, Mth.ceil(point[0]) + more);
                z1 = Math.max(z1, Mth.ceil(point[2]) + more);
            }
            return new BoundingBox(x0, 0, z0, x1, 0, z1);
        }
    }

    /**
     * @param away   from the middle of the way
     * @param along  from its beginning
     * @param floor  the lowest free block
     * @param isHalf whether a slab lies on the floor
     */
    protected record Step(double away, double along, int floor, boolean isHalf) {
    }

    /** The rock around a way, but nothing above the land. Build it before anything that the way leads to is hollowed out. */
    protected final void wayShell(WorldGenLevel level, BoundingBox chunk, Mix rock, Way way, int skin) {
        BoundingBox around = way.around(skin);
        for (int x = around.minX(); x <= around.maxX(); x++) {
            for (int z = around.minZ(); z <= around.maxZ(); z++) {
                Step step = isHere(chunk, x, z) ? way.at(x, z, skin) : null;
                if (step != null) {
                    mix(level, chunk, rock, x, step.floor - 2, z, x, Math.min(step.floor + way.height + skin - 1, top(x, z) - 1), z);
                }
            }
        }
    }

    /**
     * Cuts out the way itself.
     *
     * @param post what stands at both sides and lies across under the ceiling, every five blocks. Null for none
     */
    protected final void wayHollow(WorldGenLevel level, BoundingBox chunk, Mix floor, Block slab, Way way, BlockState post) {
        BoundingBox around = way.around(0);
        for (int x = around.minX(); x <= around.maxX(); x++) {
            for (int z = around.minZ(); z <= around.maxZ(); z++) {
                Step step = isHere(chunk, x, z) ? way.at(x, z, 0) : null;
                if (step == null) {
                    continue;
                }
                boolean isEdge = step.away > way.half - 1;
                int ceiling = step.floor + way.height - (isEdge && chance(x, 11, z, 3) > 0 ? 1 : 0) + (step.isHalf ? 1 : 0);
                for (int y = step.floor; y < ceiling; y++) {
                    put(level, chunk, Blocks.AIR, x, y, z);
                }
                mix(level, chunk, floor, x, step.floor - 1, z);
                if (step.isHalf) {
                    put(level, chunk, slab, x, step.floor, z);
                }
                if (post != null && Mth.floor(step.along) % 5 == 3 && step.floor + way.height < top(x, z)) {
                    if (isEdge) {
                        for (int y = step.floor; y < ceiling; y++) {
                            put(level, chunk, post, x, y, z);
                        }
                    }
                    put(level, chunk, post, x, step.floor + way.height + (step.isHalf ? 1 : 0), z);
                }
            }
        }
    }

    /** A lantern under the ceiling of a way, in this column. */
    protected final void wayLight(WorldGenLevel level, BoundingBox chunk, Way way, int x, int z) {
        Step step = way.at(x, z, 0);
        if (step != null) {
            hang(level, chunk, x, step.floor + way.height - (step.isHalf ? 0 : 1), z);
        }
    }

    /** A trodden trail along the ground: it widens and narrows, and loses blocks at its edges. The points need no height. */
    protected final void trail(WorldGenLevel level, BoundingBox chunk, Mix trodden, Way way) {
        BoundingBox around = way.around(1);
        for (int x = around.minX(); x <= around.maxX(); x++) {
            for (int z = around.minZ(); z <= around.maxZ(); z++) {
                Step step = isHere(chunk, x, z) ? way.at(x, z, 1) : null;
                int y = step == null ? ELSEWHERE : top(x, z);
                if (y == ELSEWHERE) {
                    continue;
                }
                double half = way.half + 1.8 * noise(x, z, 4, 21) - 0.5;
                if (step.away <= half - 0.8 || step.away <= half + 0.3 && chance(x, 7, z, 3) > 0) {
                    mix(level, chunk, trodden, x, y - 1, z);
                }
            }
        }
    }

    /** Whether nothing should lie here, not even a carpet, because the beast appears here. */
    protected final boolean isHome(int x, int z) {
        BlockPos home = home();
        return home != null && Math.abs(x - home.getX()) <= 2 && Math.abs(z - home.getZ()) <= 2;
    }

    // Things that go in any direction

    /** Paints one block. */
    protected interface Paint {
        void at(int x, int y, int z, Direction.Axis along);
    }

    protected final Paint logs(WorldGenLevel level, BoundingBox chunk, Block log) {
        return (x, y, z, along) -> put(level, chunk, log(log, along), x, y, z);
    }

    protected final Paint stones(WorldGenLevel level, BoundingBox chunk, Mix mix) {
        return (x, y, z, along) -> mix(level, chunk, mix, x, y, z);
    }

    protected static BlockState log(Block log, Direction.Axis along) {
        return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, along);
    }

    /**
     * A root, branch, trunk or fallen pillar that bends at each point.
     *
     * @param points x, y, z and half the thickness; up to 0.7 it is a single block thick
     */
    protected final void limb(BoundingBox chunk, Paint paint, double[]... points) {
        for (int i = 1; i < points.length; i++) {
            double[] from = points[i - 1];
            double[] to = points[i];
            double[] way = {to[0] - from[0], to[1] - from[1], to[2] - from[2]};
            double length = Math.sqrt(way[0] * way[0] + way[1] * way[1] + way[2] * way[2]);
            Direction.Axis along = Math.abs(way[1]) >= Math.max(Math.abs(way[0]), Math.abs(way[2])) ? Direction.Axis.Y
                    : Math.abs(way[0]) > Math.abs(way[2]) ? Direction.Axis.X : Direction.Axis.Z;
            int steps = Math.max(1, Mth.ceil(length * 2));
            for (int step = 0; step <= steps; step++) {
                double part = (double) step / steps;
                double x = Mth.lerp(part, from[0], to[0]);
                double y = Mth.lerp(part, from[1], to[1]);
                double z = Mth.lerp(part, from[2], to[2]);
                double thick = Mth.lerp(part, from[3], to[3]);
                int reach = thick <= 0.7 ? 0 : Mth.ceil(thick);
                int midX = (int) Math.round(x);
                int midY = (int) Math.round(y);
                int midZ = (int) Math.round(z);
                for (int atX = midX - reach; atX <= midX + reach; atX++) {
                    for (int atZ = midZ - reach; atZ <= midZ + reach; atZ++) {
                        if (!isHere(chunk, atX, atZ)) {
                            continue;
                        }
                        for (int atY = midY - reach; atY <= midY + reach; atY++) {
                            if (reach == 0 || Mth.square(atX - x) + Mth.square(atY - y) + Mth.square(atZ - z) <= thick * thick) {
                                paint.at(atX, atY, atZ, along);
                            }
                        }
                    }
                }
            }
        }
    }

    /** A ragged clump of leaves that stay, only where there is nothing yet. */
    protected final void clump(WorldGenLevel level, BoundingBox chunk, Block leaves, double x, double y, double z, double across, double up) {
        BlockState state = leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int atX = Mth.floor(x - across); atX <= Mth.ceil(x + across); atX++) {
            for (int atZ = Mth.floor(z - across); atZ <= Mth.ceil(z + across); atZ++) {
                for (int atY = Mth.floor(y - up); atY <= Mth.ceil(y + up); atY++) {
                    double away = (Mth.square(atX - x) + Mth.square(atZ - z)) / (across * across) + Mth.square((atY - y) / up);
                    if (isHere(chunk, atX, atZ) && away <= 0.65 + 0.07 * chance(atX, atY, atZ, 6) && isFree(level, chunk, atX, atY, atZ)) {
                        put(level, chunk, state, atX, atY, atZ);
                    }
                }
            }
        }
    }

    /** The lowest block over this place that isn't free, or {@link #ELSEWHERE} if there is none within so many. Only for this column. */
    protected final int ceiling(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, int within) {
        if (!isHere(chunk, x, z) || !isFree(level, chunk, x, y, z)) {
            return ELSEWHERE;
        }
        for (int up = 1; up <= within; up++) {
            if (!isFree(level, chunk, x, y + up, z)) {
                return y + up;
            }
        }
        return ELSEWHERE;
    }

    /** Vines down a wall that is known to be there. @param wall the side it is on */
    protected final void vines(WorldGenLevel level, BoundingBox chunk, Direction wall, int x, int y, int z, int length) {
        if (!isHere(chunk, x, z)) {
            return;
        }
        BlockState vine = Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(wall), true);
        for (int down = 0; down < length && isFree(level, chunk, x, y - down, z); down++) {
            put(level, chunk, vine, x, y - down, z);
        }
    }

    // Small things

    protected final void hang(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
        put(level, chunk, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), x, y, z);
    }

    /** A lantern on a chain that ends at this height. */
    protected final void hang(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, int chain) {
        for (int up = 1; up <= chain; up++) {
            put(level, chunk, Blocks.IRON_CHAIN, x, y + up, z);
        }
        hang(level, chunk, x, y, z);
    }

    protected final void candles(WorldGenLevel level, BoundingBox chunk, Block candle, int x, int y, int z, int count) {
        put(level, chunk, candle.defaultBlockState().setValue(CandleBlock.CANDLES, Math.clamp(count, 1, 4)).setValue(CandleBlock.LIT, true), x, y, z);
    }

    /** @param turn which way it looks, from 0 to 15 */
    protected static BlockState skull(int turn) {
        return Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, turn);
    }

    /**
     * Something carved into a wall that looks back to where one comes from, the same to both sides.
     *
     * @param rows  from the top to the bottom. Three characters for each block from the middle outwards: which stone, how many
     *              blocks it stands out, and a space. A row may be shorter; a dot leaves the block as it is
     * @param carve gets the place, and which stone it is
     */
    protected final void relief(BoundingBox chunk, List<String> rows, int middle, int top, int wall, Carve carve) {
        for (int row = 0; row < rows.size(); row++) {
            String line = rows.get(row);
            for (int across = 0; across * 3 + 1 < line.length(); across++) {
                char stone = line.charAt(across * 3);
                if (stone == '.' || stone == ' ') {
                    continue;
                }
                int out = Character.digit(line.charAt(across * 3 + 1), 10);
                for (int side = across == 0 ? 1 : -1; side <= 1; side += 2) {
                    for (int z = wall - out; z <= wall; z++) {
                        if (isHere(chunk, middle + side * across, z)) {
                            carve.at(stone, middle + side * across, top - row, z);
                        }
                    }
                }
            }
        }
    }

    protected interface Carve {
        void at(char stone, int x, int y, int z);
    }
}

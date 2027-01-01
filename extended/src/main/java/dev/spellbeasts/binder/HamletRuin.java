package dev.spellbeasts.binder;

import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.RuinBlocks;
import dev.spellbeasts.lair.Rooms;
import dev.spellbeasts.lair.Rooms.Room;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Five small houses around a dry well, with steep red roofs and horns on their gables. The first on the right was trodden flat, the
 * others have holes. The trapdoors are in the biggest house, at the back.
 *
 * <p>Below is no more than a round cellar with a fire, right under the well, and a small room on each side to sleep in and to keep
 * things in. The smoke of the fire comes out of the well.
 */
final class HamletRuin extends ArchivistRuin {
    // Above the ground

    /**
     * Its measures run from its middle: across, and along towards the door.
     *
     * @param door  the side of the door
     * @param wide  to the walls on both sides
     * @param deep  to the gables
     * @param high  where the roof begins
     * @param hurtAcross where it was hit
     * @param hurtAlong  the same, towards the door
     * @param left  how high it still is there
     * @param slope how much more is left with each block away from there
     */
    private record House(int x, int z, Direction door, int wide, int deep, int high, int hurtAcross, int hurtAlong, double left, double slope) {
        Direction side() {
            return door.getClockWise();
        }

        int across(int x, int z) {
            return (x - this.x) * side().getStepX() - (z - this.z) * side().getStepZ();
        }

        int along(int x, int z) {
            return (x - this.x) * door.getStepX() - (z - this.z) * door.getStepZ();
        }

        /** The place this far from its middle. */
        double[] at(double along, double y, double thick) {
            return new double[] {x + along * door.getStepX(), y, z - along * door.getStepZ(), thick};
        }

        int roof(int across) {
            return high + 2 * (wide - Math.abs(across));
        }
    }

    private static final int HALL_Z = 43;
    private static final List<House> HOUSES = List.of(
            new House(M, HALL_Z, BACK, 5, 7, 6, 6, 2, 3.5, 1.05),
            new House(14, 19, Direction.EAST, 4, 5, 5, 5, -2, 1.5, 1.25),
            new House(46, 18, Direction.WEST, 4, 5, 5, -1, 1, 0.5, 0.8),
            new House(12, 36, Direction.EAST, 3, 4, 8, 4, 3, 6.5, 1.15),
            new House(48, 35, Direction.WEST, 3, 4, 5, -4, 2, 2.5, 1.15));
    private static final int WELL = 27;
    private static final double SQUARE = 8;
    private static final int HATCH = HALL_Z + 3;
    private static final Mix ROOF = Mix.of(Blocks.RED_NETHER_BRICKS);
    private static final Mix PANEL = Mix.of(RuinBlocks.PALE_STONE);

    // Below
    private static final int DEEP = -13;
    private static final double CELLAR = 8.5;
    private static final int BEDS = M - 15;
    private static final int STORE = M + 15;
    private static final Room ROOM = Rooms.dome(M, DEEP, WELL, CELLAR, 7.5, CELLAR, 2.6)
            .and(box(M - 1, WELL - 1, M + 1, WELL + 1, DEEP, -2))
            .and(box(M - 1, WELL, M + 1, HATCH - 3, DEEP, DEEP + 3))
            .and(Rooms.dome(M, DEEP, HATCH - 3, 3.6, 5, 3.6, 2.6)).and(box(M - 1, HATCH, M + 1, HATCH, DEEP, -2))
            .and(Rooms.dome(BEDS, DEEP, WELL, 5.2, 6, 5.2, 2.6)).and(Rooms.dome(STORE, DEEP, WELL, 5.2, 6, 5.2, 2.6))
            .and(box(BEDS, WELL - 1, STORE, WELL + 1, DEEP, DEEP + 3));
    private static final int[] BELOW_GROUND = {6, DEEP - 2, WELL - 12, SIZE - 7, -2, HATCH + 3};

    HamletRuin(BlockPos corner, Direction ahead) {
        super(WildSites.HAMLET, corner, ahead);
    }

    HamletRuin(CompoundTag tag) {
        super(WildSites.HAMLET, tag);
    }

    @Override
    double fromYard(int x, int z) {
        return Math.min(Math.hypot(x - M, z - 30) - 25, away(x, z, M - 7, 3, M + 7, 12));
    }

    @Override
    protected void build(WorldGenLevel level, BoundingBox chunk) {
        land(level, chunk);
        cellar(level, chunk);
        ways(level, chunk);
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                if (isHere(chunk, x, z)) {
                    for (House house : HOUSES) {
                        house(level, chunk, house, x, z);
                    }
                }
            }
        }
        for (House house : HOUSES) {
            horns(chunk, stones(level, chunk, SMOOTH), house);
        }
        gateway(chunk, stones(level, chunk, SMOOTH));
        well(level, chunk);
        hatch(level, chunk, HATCH, DEEP);
    }

    // The houses

    private void ways(WorldGenLevel level, BoundingBox chunk) {
        // No soil, or a tree could grow in a door.
        Mix trodden = Mix.of(BookwildBlocks.PRESSED_PAPER, RuinBlocks.BLACK_BRICKS);
        trail(level, chunk, trodden, new Way(1.8, 3, new double[] {M - 4, 0, 0}, new double[] {M, 0, 5}, new double[] {M, 0, WELL}));
        for (House house : HOUSES) {
            trail(level, chunk, trodden, new Way(1.4, 3, house.at(house.deep, 0, 0), house.at(house.deep + 5, 0, 0), new double[] {M, 0, WELL}));
        }
        for (int x = M - 9; x <= M + 9; x++) {
            for (int z = WELL - 9; z <= WELL + 9; z++) {
                double out = Math.hypot(x - M, z - WELL);
                if (out <= SQUARE && noise(x, z, 4, 14) > 0.09 * (out - 3)) {
                    put(level, chunk, out > 3.6 && out <= 4.6 ? RuinBlocks.SMOOTH_BLACK_STONE : RuinBlocks.BLACK_BRICKS, x, -1, z);
                }
            }
        }
    }

    /** How high this house still is in this column. */
    private double left(House house, int across, int along, int x, int z) {
        return house.left + house.slope * Math.hypot(across - house.hurtAcross, along - house.hurtAlong) + 3 * (noise(x, z, 3, 3) - 0.5);
    }

    /** One column of a house: a foot of bricks, white walls between black timbers, and the roof. */
    private void house(WorldGenLevel level, BoundingBox chunk, House house, int x, int z) {
        int across = house.across(x, z);
        int along = house.along(x, z);
        int side = Math.abs(across);
        int end = Math.abs(along);
        if (side > house.wide + 1 || along > house.deep + 1 || along < -house.deep - 2) {
            return;
        }
        double left = left(house, across, along, x, z);
        boolean isGable = end == house.deep && side <= house.wide;
        boolean isWall = isGable || side == house.wide && end < house.deep;
        if (isWall) {
            foot(level, chunk, RuinBlocks.BLACK_BRICKS, x, -1, z);
            int top = Math.max(house.high, house.roof(across)) - 1;
            for (int y = 0; y <= Math.min(top, left); y++) {
                wall(level, chunk, house, across, along, isGable, x, y, z);
            }
        } else if (side < house.wide && end < house.deep) {
            boolean isCarpet = house.z == HALL_Z && side <= 1 && z < HATCH;
            // Where the floor is gone there is rock. A tree could grow on soil.
            boolean isGone = noise(x, z, 4, 5) > 0.35 + 0.05 * Math.hypot(across - house.hurtAcross, along - house.hurtAlong);
            put(level, chunk, isGone ? BookwildBlocks.PRESSED_PAPER : isCarpet ? Blocks.WOOL.red() : BookwildBlocks.SHELF_PLANKS, x, -1, z);
        }
        if (end <= house.deep + 1) {
            roof(level, chunk, house, across, along, left, x, z);
        }
        if (house.left < 4 && side < house.wide + 2 && end < house.deep) {
            rubble(level, chunk, x, z, (across - house.hurtAcross) * 1.3, (along - house.hurtAlong) * 1.3);
        }
        if (side <= 1 && along <= -house.deep) {
            chimney(level, chunk, house, side, along, left, x, z);
        }
    }

    private void wall(WorldGenLevel level, BoundingBox chunk, House house, int across, int along, boolean isGable, int x, int y, int z) {
        int side = Math.abs(across);
        int end = Math.abs(along);
        boolean isDoorSide = isGable && along > 0;
        boolean isDoor = isDoorSide && (side <= 1 && y <= 2 || side == 0 && y == 3);
        // Two small windows in each side, and a tall one high up in the gable.
        boolean isWindow = isGable ? side == 0 && y > house.high + 1 && y < house.high + 5 : end == 2 && (y == 3 || house.high > 6 && y == 6);
        if (isDoor || isWindow) {
            return;
        }
        boolean isPost = side == house.wide && (end == house.deep || end == 0) || isDoorSide && side == 2 && y < 4 || isDoorSide && side == 1 && y == 3;
        boolean isBeam = y == house.high - 1 || isGable && y == house.high + 5 && side <= 2;
        if (isPost) {
            put(level, chunk, log(BookwildBlocks.BLACK_LOG, Direction.Axis.Y), x, y, z);
        } else if (isBeam) {
            put(level, chunk, log(BookwildBlocks.BLACK_LOG, (isGable ? house.side() : house.door).getAxis()), x, y, z);
        } else {
            mix(level, chunk, y < 2 ? WALL : PANEL, x, y, z);
        }
    }

    /** Two blocks up for each block in. The rafters hold longer than what lies on them. */
    private void roof(WorldGenLevel level, BoundingBox chunk, House house, int across, int along, double left, int x, int z) {
        int side = Math.abs(across);
        int y = house.roof(across);
        boolean isRafter = Math.abs(along) % (house.deep - 1) == 0;
        if (isRafter && side < house.wide && y - 1 <= left + 4) {
            put(level, chunk, log(BookwildBlocks.BLACK_LOG, Direction.Axis.Y), x, y - 1, z);
            put(level, chunk, log(BookwildBlocks.BLACK_LOG, Direction.Axis.Y), x, y, z);
        }
        if (y > left) {
            return;
        }
        if (!isRafter && side < house.wide) {
            mix(level, chunk, ROOF, x, y - 1, z);
        }
        if (side <= house.wide) {
            mix(level, chunk, ROOF, x, y, z);
        }
        if (side == 0) {
            put(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, x, y + 1, z);
        } else {
            stair(level, chunk, Blocks.RED_NETHER_BRICK_STAIRS, across > 0 ? house.side().getOpposite() : house.side(), Half.BOTTOM, x, y + 1, z);
        }
    }

    /** Of stone, so it stands when the rest is gone. */
    private void chimney(WorldGenLevel level, BoundingBox chunk, House house, int side, int along, double left, int x, int z) {
        boolean isInWall = along == -house.deep;
        int top = isInWall ? 3 : (int) Math.min(house.roof(0) + 3, 1.7 * left + 3);
        put(level, chunk, RuinBlocks.BLACK_BRICKS, x, -1, z);
        foot(level, chunk, RuinBlocks.BLACK_BRICKS, x, -2, z);
        for (int y = 0; y <= top; y++) {
            boolean isHearth = side == 0 && y < 2 && along > -house.deep - 2;
            if (isHearth) {
                put(level, chunk, Blocks.AIR, x, y, z);
            } else {
                mix(level, chunk, y == house.roof(0) + 2 || isInWall ? SMOOTH : WALL, x, y, z);
            }
        }
    }

    /** As on the Keymaster's hold, but small: one at each end of a ridge that still stands. */
    private void horns(BoundingBox chunk, Paint paint, House house) {
        int y = house.roof(0) + 1;
        for (int end : new int[] {-1, 1}) {
            double[] foot = house.at(end * (house.deep + 1), y, 0.6);
            if (y <= left(house, 0, end * (house.deep + 1), (int) foot[0], (int) foot[2]) + 1) {
                limb(chunk, paint, foot, house.at(end * (house.deep + 2), y + 1, 0.6), house.at(end * (house.deep + 2.4), y + 3, 0.6), house.at(end * (house.deep + 1.6), y + 5, 0.6));
            }
        }
    }

    /** Two horns that met above the way in. One is broken. */
    private void gateway(BoundingBox chunk, Paint paint) {
        limb(chunk, paint, new double[] {M - 4, -1, 6, 1.3}, new double[] {M - 6, 4, 6, 1.2}, new double[] {M - 5, 8, 6, 0.9}, new double[] {M - 1, 11, 6, 0.6});
        limb(chunk, paint, new double[] {M + 4, -1, 6, 1.3}, new double[] {M + 6, 4, 6, 1.1}, new double[] {M + 5.8, 5.5, 6, 0.8});
    }

    /** Dry, with a grate that lacks its middle. Of the frame for the bucket one post is left. */
    private void well(WorldGenLevel level, BoundingBox chunk) {
        for (int x = M - 2; x <= M + 2; x++) {
            for (int z = WELL - 2; z <= WELL + 2; z++) {
                boolean isRim = Math.max(Math.abs(x - M), Math.abs(z - WELL)) == 2;
                if (isRim) {
                    fill(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, x, -1, z, x, 0, z);
                } else if (x == M && z == WELL) {
                    put(level, chunk, Blocks.AIR, x, -1, z);
                } else {
                    put(level, chunk, Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP), x, -1, z);
                }
            }
        }
        for (int y = 1; y <= 4; y++) {
            put(level, chunk, log(BookwildBlocks.BLACK_LOG, Direction.Axis.Y), M - 2, y, WELL);
        }
        put(level, chunk, log(BookwildBlocks.BLACK_LOG, Direction.Axis.X), M - 1, 4, WELL);
        fill(level, chunk, Blocks.IRON_CHAIN, M - 1, 2, WELL, M - 1, 3, WELL);
    }

    // The cellar

    private void cellar(WorldGenLevel level, BoundingBox chunk) {
        Rooms.carve(this, level, chunk, BELOW_GROUND, ROOM, 2, Blocks.AIR.defaultBlockState(), (x, y, z) -> cellarWall(level, chunk, x, y, z));
        Rooms.soften(this, level, chunk, new int[] {BELOW_GROUND[0], DEEP + 4, BELOW_GROUND[2], BELOW_GROUND[3], DEEP + 8, BELOW_GROUND[5]}, ROOM, covered(this::pillars), Blocks.RED_NETHER_BRICK_STAIRS);
        fill(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, M - 1, DEEP, HATCH + 1, M + 1, -2, HATCH + 1);
        pillars(chunk, (x, y, z, along) -> put(level, chunk, log(BookwildBlocks.BLACK_LOG, Direction.Axis.Y), x, y, z));
        fire(level, chunk);
        beds(level, chunk);
        store(level, chunk);
        binder(level, chunk, BinderModule.GUARD, M, DEEP, HATCH - 6, WELL);
        binder(level, chunk, BinderModule.SCRIBE, M - 4, DEEP, WELL - 4, WELL);
        binder(level, chunk, BinderModule.CATCHER, M + 4, DEEP, WELL - 2, WELL);
        binder(level, chunk, BinderModule.GUARD, STORE - 2, DEEP, WELL, WELL);
    }

    private void cellarWall(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
        int up = y - DEEP;
        double out = Math.hypot(x - M, z - WELL);
        if (up < 0) {
            boolean isCarpet = Math.abs(x - M) <= 1 && z > WELL + 4 && z < HATCH - 1 || Math.abs(z - WELL) <= 1 && Math.abs(x - M) > 4 && x > BEDS && x < STORE;
            put(level, chunk, isCarpet ? Blocks.WOOL.red() : out <= 4 ? RuinBlocks.SMOOTH_BLACK_STONE : RuinBlocks.BLACK_BRICKS, x, y, z);
        } else {
            boolean isRoof = up > 3 && y < DEEP + 9 && ROOM.away(x, y, z) <= 1.3;
            mix(level, chunk, up == 0 || up == 3 ? SMOOTH : up < 3 ? WALL : isRoof ? ROOF : WALL, x, y, z);
        }
    }

    private void pillars(BoundingBox chunk, Paint paint) {
        for (int side : new int[] {-5, 5}) {
            for (int end : new int[] {-5, 5}) {
                limb(chunk, paint, new double[] {M + side, DEEP, WELL + end, 0.6}, new double[] {M + side, DEEP + 4, WELL + end, 0.6},
                        new double[] {M + 0.6 * side, DEEP + 7, WELL + 0.6 * end, 0.6});
            }
        }
    }

    private void fire(WorldGenLevel level, BoundingBox chunk) {
        put(level, chunk, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.SIGNAL_FIRE, true), M, DEEP, WELL);
        put(level, chunk, Blocks.HAY_BLOCK, M, DEEP - 1, WELL);
        for (int side : new int[] {-1, 1}) {
            for (int end : new int[] {-1, 1}) {
                Block seat = Blocks.DARK_OAK_STAIRS;
                put(level, chunk, seat.defaultBlockState().setValue(StairBlock.FACING, end > 0 ? AHEAD : BACK), M + side, DEEP, WELL + 3 * end);
                hang(level, chunk, M + 3 * side, DEEP + 5, WELL + 3 * end);
            }
            put(level, chunk, Blocks.BARREL, M + 5 * side, DEEP, WELL + 6);
            put(level, chunk, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, AHEAD), M + 2 * side, DEEP, WELL - 7);
        }
        candles(level, chunk, Blocks.DYED_CANDLE.red(), M, DEEP, WELL - 7, 4);
        light(level, chunk, M, DEEP + 3, WELL + 9);
    }

    private void beds(WorldGenLevel level, BoundingBox chunk) {
        for (int end : new int[] {-1, 1}) {
            for (int x : new int[] {BEDS - 1, BEDS + 1}) {
                bed(level, chunk, end > 0 ? AHEAD : BACK, x, DEEP, WELL + 3 * end);
            }
            candles(level, chunk, Blocks.CANDLE, BEDS, DEEP, WELL + 4 * end, 2);
        }
        loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST), LOOT, BEDS - 4, DEEP, WELL);
        hang(level, chunk, BEDS, DEEP + 4, WELL, 1);
    }

    private void store(WorldGenLevel level, BoundingBox chunk) {
        for (int end : new int[] {-1, 1}) {
            for (int x = STORE - 1; x <= STORE + 1; x++) {
                put(level, chunk, Blocks.BARREL, x, DEEP, WELL + 4 * end);
            }
            put(level, chunk, Blocks.BARREL, STORE, DEEP + 1, WELL + 4 * end);
            put(level, chunk, Blocks.DECORATED_POT, STORE + 3, DEEP, WELL + 3 * end);
        }
        loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), LOOT, STORE + 4, DEEP, WELL);
        hang(level, chunk, STORE, DEEP + 4, WELL, 1);
    }
}

package dev.spellbeasts.binder;

import dev.spellbeasts.bookwild.RuinBlocks;
import dev.spellbeasts.lair.Rooms;
import dev.spellbeasts.lair.Rooms.Room;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A round observatory whose dome is cracked open like an egg, held by six huge claws of stone. The rings that showed the way of
 * the sky still stand in its middle, and the trapdoors are behind them.
 *
 * <p>Below is a prison: a way winds down along the wall of a deep shaft, past cells. An old stone with a rune lies at the bottom, and
 * from there one gets into the round room where the wardens live.
 */
final class ObservatoryRuin extends ArchivistRuin {
    // Above the ground
    /** The middle, ahead. */
    private static final int C = SIZE / 2;
    private static final double IN = 13.4;
    private static final double OUT = 15;
    /** Where the dome begins. */
    private static final int SPRING = 8;
    private static final int TOP = 25;
    private static final int FRONT = 11;
    private static final int RIBS = 12;
    /** Where it was struck. */
    private static final double[] STRUCK = {M + 13, 18, C - 8};
    private static final double HOLE = 12;
    private static final int[] CLAWS = {30, 90, 150, 210, 270, 330};
    private static final int RINGS = 8;

    // Below
    private static final int HATCH = C + 8;
    private static final int LANDING = -6;
    private static final int DEEP = -22;
    private static final double SHAFT = 8.5;
    /** Inside of the winding way one looks down to the bottom. */
    private static final double EYE = 4.6;
    /** Half of the landing below the ladder, in degrees. */
    private static final int LEVEL = 25;
    /** In degrees. Every second one is open. */
    private static final int[] CELLS = {80, 140, 200, 260};
    private static final double CELL_OUT = 12.4;
    private static final int WARDENS = 11;
    private static final double WARDENS_WIDE = 8.5;

    private static final Room SHAFT_ROOM = (x, y, z) -> Math.max(Math.max(DEEP - y, y - LANDING - 2), out(x, z) - SHAFT);
    private static final Room WARDENS_ROOM = Rooms.dome(M, DEEP, WARDENS, WARDENS_WIDE, 9.5, WARDENS_WIDE, 2.6).and(box(M - 1, WARDENS, M + 1, C - 7, DEEP, DEEP + 3));
    private static final Room CELL_ROOMS = (x, y, z) -> {
        double nearest = Double.MAX_VALUE;
        for (int cell : CELLS) {
            double sin = Math.sin(Math.toRadians(cell));
            double cos = Math.cos(Math.toRadians(cell));
            double along = (x - M) * sin + (z - C) * cos;
            double aside = Math.abs((x - M) * cos - (z - C) * sin);
            int floor = cellFloor(cell);
            nearest = Math.min(nearest, Math.max(Math.max(floor - y, y - floor - 3), Math.max(Math.max(SHAFT - 0.5 - along, along - CELL_OUT - 2.5), aside - (along < SHAFT + 1.5 ? 1.6 : 2.4))));
        }
        return nearest;
    };
    private static final Room ROOM = SHAFT_ROOM.and(WARDENS_ROOM).and(CELL_ROOMS).and(box(M - 1, HATCH, M + 1, HATCH, LANDING, -2));
    private static final int[] BELOW_GROUND = {0, DEEP - 3, 0, SIZE - 1, -2, SIZE - 1};

    ObservatoryRuin(BlockPos corner, Direction ahead) {
        super(WildSites.OBSERVATORY, corner, ahead);
    }

    ObservatoryRuin(CompoundTag tag) {
        super(WildSites.OBSERVATORY, tag);
    }

    private static double out(int x, int z) {
        return Math.hypot(x - M, z - C);
    }

    /** From 0 to 360, from ahead to the right. */
    private static double angle(int x, int z) {
        return Mth.positiveModulo(Math.toDegrees(Math.atan2(x - M, z - C)), 360);
    }

    private static double[] round(double degrees, double radius, double y, double thick) {
        double angle = Math.toRadians(degrees);
        return new double[] {M + radius * Math.sin(angle), y, C + radius * Math.cos(angle), thick};
    }

    @Override
    double fromYard(int x, int z) {
        return Math.min(out(x, z) - 22, away(x, z, M - 8, FRONT - 6, M + 8, C));
    }

    @Override
    protected void build(WorldGenLevel level, BoundingBox chunk) {
        land(level, chunk);
        dungeon(level, chunk);
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                if (isHere(chunk, x, z)) {
                    ground(level, chunk, x, z);
                    porch(level, chunk, x, z);
                    dome(level, chunk, x, z);
                }
            }
        }
        claws(chunk, stones(level, chunk, SMOOTH));
        rings(level, chunk);
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                if (isHere(chunk, x, z) && z < HATCH - 3) {
                    rubble(level, chunk, x, z, (x - M - 13) * 0.75, (z - C + 9) * 0.75);
                }
            }
        }
        gate(level, chunk, FRONT, (x, z) -> 11);
        hatch(level, chunk, HATCH, LANDING);
        wayToGate(level, chunk, FRONT);
    }

    // The ruin

    /** Less than 0 where the dome is gone. */
    private double fromHole(int x, int y, int z) {
        double away = Math.sqrt(Mth.square(x - STRUCK[0]) + Mth.square(y - STRUCK[1]) + Mth.square(z - STRUCK[2]));
        return away - HOLE - 6 * (noise(x + y, z - y, 4, 3) - 0.5);
    }

    private void ground(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        double out = out(x, z);
        court(level, chunk, x, z, FRONT);
        boolean isPorch = Math.abs(x - M) < 5 && z > FRONT && z < C;
        if (out > IN && !isPorch) {
            return;
        }
        if (noise(x, z, 5, 5) > 0.45 + 0.03 * Math.hypot(x - STRUCK[0], z - STRUCK[2])) {
            // The land has come in through the hole.
            return;
        }
        boolean isCarpet = Math.abs(x - M) <= 1 && z < C - 5;
        boolean isLine = out > IN - 1 || Math.abs(out - 9) <= 0.5 || out > 9 && isRib(x, z, out, 0.5);
        put(level, chunk, isCarpet ? Blocks.WOOL.red() : isLine ? RuinBlocks.SMOOTH_BLACK_STONE : RuinBlocks.BLACK_BRICKS, x, -1, z);
    }

    private static boolean isRib(int x, int z, double out, double half) {
        return Math.abs(fromRib(x, z)) * out <= half || out < 2.5;
    }

    /** How far this column is from the nearest rib, as an angle. */
    private static double fromRib(int x, int z) {
        double step = 360.0 / RIBS;
        return Math.toRadians(Mth.positiveModulo(angle(x, z) + step / 2, step) - step / 2);
    }

    private void dome(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        double out = out(x, z);
        if (out > OUT + 1) {
            return;
        }
        boolean isRib = isRib(x, z, out, 0.8);
        // Halfway between two ribs.
        double fromWindow = (Math.PI / RIBS - Math.abs(fromRib(x, z))) * out;
        for (int y = 0; y <= TOP; y++) {
            double away = Math.hypot(out, Math.max(0, y - SPRING) * 0.93);
            boolean isCornice = y == SPRING && out > OUT;
            if (away <= IN || away > OUT && !isCornice || Math.abs(x - M) <= 2 && z < C && y <= (Math.abs(x - M) == 2 ? 5 : 6)) {
                continue;
            }
            double hole = fromHole(x, y, z);
            boolean isWindow = y >= 2 && y <= 6 && fromWindow <= (y == 6 ? 0.6 : 1.3);
            // Through this slit they watched the sky.
            boolean isSlit = y > SPRING + 2 && z < C + 2 && Math.abs(x - M) <= 1;
            boolean isFrame = y > SPRING + 2 && z < C + 2 && Math.abs(x - M) == 2;
            if (isWindow || isSlit || hole < (isRib ? -4.5 : 0)) {
                continue;
            }
            if (y == 0) {
                foot(level, chunk, RuinBlocks.BLACK_BRICKS, x, -1, z);
            }
            mix(level, chunk, isRib || isFrame || y == 0 || y == SPRING ? SMOOTH : hole < 5 ? TORN : WALL, x, y, z);
        }
    }

    /** A short hall between the gate and the dome. */
    private void porch(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        int across = Math.abs(x - M);
        if (across > 6 || z < FRONT || z > C || out(x, z) <= OUT) {
            return;
        }
        int roof = 13 - across / 2;
        if (z == FRONT) {
            foot(level, chunk, RuinBlocks.BLACK_BRICKS, x, -1, z);
            mix(level, chunk, SMOOTH, x, 0, z);
            mix(level, chunk, WALL, x, 1, z, x, roof, z);
            mix(level, chunk, SMOOTH, x, roof + 1, z);
        } else if (across == 5) {
            foot(level, chunk, RuinBlocks.BLACK_BRICKS, x, -1, z);
            mix(level, chunk, SMOOTH, x, 0, z);
            mix(level, chunk, WALL, x, 1, z, x, roof, z);
        } else if (across < 5) {
            mix(level, chunk, WALL, x, roof, z);
        }
    }

    /** They hold the dome like an egg. Two are broken, on the side where it was struck. */
    private void claws(BoundingBox chunk, Paint paint) {
        for (int claw : CLAWS) {
            boolean isBroken = claw == 90 || claw == 150;
            limb(chunk, paint, round(claw, 19.5, -2, 2.3), round(claw, 19.2, 5, 2));
            if (isBroken) {
                limb(chunk, paint, round(claw, 19.2, 5, 2), round(claw, 18.8, claw == 90 ? 11 : 8, 1.5));
            } else {
                limb(chunk, paint, round(claw, 19.2, 5, 2), round(claw, 18.2, 14, 1.7), round(claw, 14.8, 22, 1.4), round(claw, 10, 28, 1.1), round(claw, 7, 32, 0.6));
            }
        }
        // The tip of one of them lies where it fell.
        limb(chunk, paint, round(112, 21, 0.6, 1.5), round(122, 24.5, 1, 1.2), round(131, 26, 1.2, 0.7));
    }

    /** Three rings around a red ball, on a round step. */
    private void rings(WorldGenLevel level, BoundingBox chunk) {
        ledge(level, chunk, STEPS, Half.BOTTOM, false, 0, M - 3, C - 3, M + 3, C + 3);
        fill(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, M - 2, 0, C - 2, M + 2, 0, C + 2);
        int y = 2 + RINGS;
        limb(chunk, stones(level, chunk, SMOOTH), new double[] {M, 1, C, 1.2}, new double[] {M, 2, C, 0.6}, new double[] {M, y + RINGS, C, 0.6});
        Paint brass = (atX, atY, atZ, along) -> put(level, chunk, RuinBlocks.BRASS, atX, atY, atZ);
        ring(chunk, brass, y, RINGS, new double[] {1, 0, 0}, new double[] {0, 1, 0});
        ring(chunk, brass, y, RINGS - 1.5, new double[] {0.6, 0.5, 0.62}, new double[] {-0.64, 0.77, 0});
        ring(chunk, brass, y, RINGS - 2, new double[] {0, -0.35, 0.94}, new double[] {1, 0, 0});
        limb(chunk, (atX, atY, atZ, along) -> put(level, chunk, RuinBlocks.OLD_RUNE, atX, atY, atZ), new double[] {M, y, C, 1.8}, new double[] {M, y, C, 1.8});
    }

    /** @param a and {@code b} two directions at a right angle, between which the ring runs */
    private void ring(BoundingBox chunk, Paint paint, double y, double radius, double[] a, double[] b) {
        double[][] points = new double[33][];
        for (int i = 0; i < points.length; i++) {
            double cos = radius * Math.cos(Math.PI * i / 16);
            double sin = radius * Math.sin(Math.PI * i / 16);
            points[i] = new double[] {M + a[0] * cos + b[0] * sin, y + a[1] * cos + b[1] * sin, C + a[2] * cos + b[2] * sin, 0.6};
        }
        limb(chunk, paint, points);
    }

    // The prison

    /** How high one stands on the winding way, in whole and half blocks. */
    private static double way(double angle) {
        return Math.round(2 * Mth.clampedLerp((angle - LEVEL) / (360 - 2 * LEVEL), LANDING, DEEP)) / 2.0;
    }

    private static int cellFloor(int cell) {
        return Mth.ceil(way(cell));
    }

    private void dungeon(WorldGenLevel level, BoundingBox chunk) {
        Rooms.carve(this, level, chunk, BELOW_GROUND, ROOM, 3, Blocks.AIR.defaultBlockState(), (x, y, z) -> wall(level, chunk, x, y, z));
        Rooms.soften(this, level, chunk, new int[] {M - 9, DEEP + 5, 1, M + 9, DEEP + 10, C - 9}, WARDENS_ROOM, covered(this::pillars), Blocks.RED_NETHER_BRICK_STAIRS);
        fill(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, M - 1, LANDING, HATCH + 1, M + 1, -2, HATCH + 2);
        for (int x = M - 9; x <= M + 9; x++) {
            for (int z = C - 9; z <= C + 9; z++) {
                if (isHere(chunk, x, z)) {
                    windingWay(level, chunk, x, z);
                }
            }
        }
        for (int i = 0; i < CELLS.length; i++) {
            cell(level, chunk, CELLS[i], i % 2 == 1);
        }
        // Down through the middle.
        int[][] lamps = {{-2, LANDING - 2, -1}, {2, LANDING - 6, 1}, {-1, LANDING - 10, 2}};
        for (int[] lamp : lamps) {
            hang(level, chunk, M + lamp[0], lamp[1], C + lamp[2], LANDING + 2 - lamp[1]);
        }
        for (int angle = 0; angle < 360; angle += 40) {
            double[] at = round(angle, 7, 0, 0);
            light(level, chunk, (int) Math.round(at[0]), Mth.ceil(way(angle)) + 2, (int) Math.round(at[2]));
        }
        pillars(chunk, stones(level, chunk, SMOOTH));
        wardens(level, chunk);
        binder(level, chunk, BinderModule.GUARD, M - 2, LANDING, HATCH - 1, HATCH);
        binder(level, chunk, BinderModule.GUARD, M - 3, DEEP, C, C);
        binder(level, chunk, BinderModule.CATCHER, M + 3, DEEP, C - 1, C);
        binder(level, chunk, BinderModule.SCRIBE, M + 2, DEEP, WARDENS - 5, WARDENS);
        binder(level, chunk, BinderModule.GUARD, M - 4, DEEP, WARDENS + 3, WARDENS);
        binder(level, chunk, BinderModule.CATCHER, M + 4, DEEP, WARDENS + 3, WARDENS);
    }

    private void wall(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
        if (WARDENS_ROOM.away(x, y, z) <= 3 && out(x, z) > SHAFT) {
            int up = y - DEEP;
            if (up < 0) {
                boolean isCarpet = Math.abs(x - M) <= 1 && z > WARDENS + 2;
                put(level, chunk, isCarpet ? Blocks.WOOL.red() : Math.hypot(x - M, z - WARDENS) < 7 ? RuinBlocks.SMOOTH_BLACK_STONE : RuinBlocks.BLACK_BRICKS, x, y, z);
            } else {
                mix(level, chunk, up == 0 || up == 5 ? SMOOTH : up < 5 ? WALL : Mix.of(WARDENS_ROOM.away(x, y, z) <= 1.3 ? Blocks.RED_NETHER_BRICKS : RuinBlocks.BLACK_BRICKS), x, y, z);
            }
            return;
        }
        if (y < DEEP) {
            put(level, chunk, bottom(x, z), x, y, z);
        } else if (y > LANDING + 2) {
            put(level, chunk, Blocks.RED_NETHER_BRICKS, x, y, z);
        } else {
            double away = SHAFT_ROOM.away(x, y, z);
            if (Math.floorMod(y - DEEP, 6) == 5 && Math.floorMod((int) angle(x, z), 40) < 14 && out(x, z) > SHAFT && CELL_ROOMS.away(x, y, z) > 1 && z < HATCH) {
                // Red windows with a light behind them.
                put(level, chunk, away <= 1 ? Blocks.STAINED_GLASS.pick(DyeColor.RED) : Blocks.SHROOMLIGHT, x, y, z);
                return;
            }
            // A smooth band below each turn.
            mix(level, chunk, Math.floorMod(y - DEEP, 6) == 5 ? SMOOTH : WALL, x, y, z);
        }
    }

    /** The old stone lies there with its rune up, so that one sees it from above all the way down. */
    private static Block bottom(int x, int z) {
        double out = out(x, z);
        if (Math.abs(x - M) <= 3 && Math.abs(z - C) <= 4) {
            return OldRunes.isCarved(5, x - M, z - C + 3) ? RuinBlocks.OLD_RUNE : RuinBlocks.PALE_STONE;
        }
        return z < C && Math.abs(x - M) <= 1 ? Blocks.WOOL.red() : out <= 6 || out > SHAFT - 1 ? RuinBlocks.SMOOTH_BLACK_STONE : RuinBlocks.BLACK_BRICKS;
    }

    private void windingWay(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        double out = out(x, z);
        if (out <= EYE || out > SHAFT) {
            return;
        }
        double angle = angle(x, z);
        // The landing lies on both sides of its middle.
        double high = angle > 360 - LEVEL ? LANDING : way(angle);
        int floor = Mth.floor(high);
        if (floor == DEEP) {
            if (high > floor) {
                put(level, chunk, RuinBlocks.BLACK_BRICK_SLAB, x, floor, z);
            }
            return;
        }
        // Where it would be too low to walk below it, it is solid.
        for (int y = floor - DEEP < 5 ? DEEP : floor - 2; y < floor; y++) {
            mix(level, chunk, y == floor - 2 ? SMOOTH : WALL, x, y, z);
        }
        if (high > floor) {
            put(level, chunk, RuinBlocks.BLACK_BRICK_SLAB, x, floor, z);
        }
        if (out <= EYE + 1 && floor > DEEP + 1) {
            put(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, x, floor, z);
            put(level, chunk, RuinBlocks.BLACK_BRICK_SLAB, x, floor + 1, z);
        }
    }

    private void cell(WorldGenLevel level, BoundingBox chunk, int cell, boolean isOpen) {
        int floor = cellFloor(cell);
        double sin = Math.sin(Math.toRadians(cell));
        double cos = Math.cos(Math.toRadians(cell));
        Spot front = (x, z) -> {
            double along = (x - M) * sin + (z - C) * cos;
            return along > SHAFT && along <= SHAFT + 1.2 && out(x, z) > SHAFT && CELL_ROOMS.away(x, floor, z) <= 0;
        };
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                double aside = Math.abs((x - M) * cos - (z - C) * sin);
                if (isHere(chunk, x, z) && front.at(x, z) && !(isOpen && aside < 1)) {
                    for (int y = floor; y <= floor + 3; y++) {
                        rail(level, chunk, Blocks.IRON_BARS, (atX, atZ) -> front.at(atX, atZ) || CELL_ROOMS.away(atX, floor, atZ) > 0, x, y, z);
                    }
                }
            }
        }
        double[] middle = round(cell, CELL_OUT, 0, 0);
        int x = (int) Math.round(middle[0]);
        int z = (int) Math.round(middle[2]);
        light(level, chunk, x, floor + 2, z);
        if (isOpen) {
            // Nobody is in there any more, so they keep things in it.
            Direction back = Math.abs(sin) > Math.abs(cos) ? sin > 0 ? Direction.EAST : Direction.WEST : cos > 0 ? AHEAD : BACK;
            int backX = x + back.getStepX();
            int backZ = z - back.getStepZ();
            loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, back.getOpposite()), LOOT, backX, floor, backZ);
            Direction side = back.getClockWise();
            put(level, chunk, Blocks.DECORATED_POT, backX + side.getStepX(), floor, backZ - side.getStepZ());
            put(level, chunk, Blocks.BARREL, backX - side.getStepX(), floor, backZ + side.getStepZ());
        } else {
            put(level, chunk, skull(cell / 23), x, floor, z);
            put(level, chunk, Blocks.IRON_CHAIN, x + 1, floor + 3, z);
            put(level, chunk, Blocks.IRON_CHAIN, x + 1, floor + 2, z);
        }
    }

    // The wardens

    private void pillars(BoundingBox chunk, Paint paint) {
        for (int side : new int[] {-1, 1}) {
            for (int end : new int[] {-1, 1}) {
                limb(chunk, paint, new double[] {M + 5.4 * side, DEEP, WARDENS + 5.4 * end, 1.4}, new double[] {M + 5.4 * side, DEEP + 5, WARDENS + 5.4 * end, 1},
                        new double[] {M + 3.4 * side, DEEP + 8.5, WARDENS + 3.4 * end, 1}, new double[] {M, DEEP + 10, WARDENS, 1});
            }
        }
    }

    private void wardens(WorldGenLevel level, BoundingBox chunk) {
        for (int x = M - 2; x <= M + 2; x++) {
            put(level, chunk, upperSlab(Blocks.DARK_OAK_SLAB), x, DEEP, WARDENS);
        }
        candles(level, chunk, Blocks.CANDLE, M - 1, DEEP + 1, WARDENS, 4);
        candles(level, chunk, Blocks.CANDLE, M + 2, DEEP + 1, WARDENS, 2);
        for (int x : new int[] {M - 1, M + 1}) {
            put(level, chunk, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, BACK), x, DEEP, WARDENS - 1);
            put(level, chunk, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, AHEAD), x, DEEP, WARDENS + 1);
        }
        for (int side : new int[] {-1, 1}) {
            for (int z : new int[] {WARDENS - 2, WARDENS, WARDENS + 2}) {
                bed(level, chunk, side < 0 ? Direction.WEST : Direction.EAST, M + 6 * side, DEEP, z);
            }
            hang(level, chunk, M + 3 * side, DEEP + 5, WARDENS, 2);
            put(level, chunk, Blocks.GILDED_BLACKSTONE, M + 2 * side, DEEP, WARDENS - 7);
            candles(level, chunk, Blocks.DYED_CANDLE.red(), M + 2 * side, DEEP + 1, WARDENS - 7, 4);
            put(level, chunk, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, AHEAD), M + 3 * side, DEEP, WARDENS - 5);
        }
        loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, AHEAD), LOOT, M, DEEP, WARDENS - 7);
    }
}

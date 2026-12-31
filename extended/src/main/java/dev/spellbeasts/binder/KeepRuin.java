package dev.spellbeasts.binder;

import dev.spellbeasts.bookwild.RuinBlocks;
import dev.spellbeasts.lair.Rooms;
import dev.spellbeasts.lair.Rooms.Room;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A square keep with a round tower at each corner. One of them was torn off and lies in the hall, and claws went through the wall
 * on the other side. The trapdoors are in the hearth of the great fireplace.
 *
 * <p>Below is a crypt: a long hall with graves on both sides, and at its end one of the old stones, held by chains. In the middle of
 * the hall one gets to the room where they eat and the room where they sleep.
 */
final class KeepRuin extends ArchivistRuin {
    // Above the ground
    /** From the middle to the outer side of the walls, which are two thick. */
    private static final int WIDE = 13;
    private static final int FRONT = 14;
    private static final int REAR = 44;
    private static final int HIGH = 16;
    private static final double TOWER_IN = 4;
    private static final double TOWER_OUT = 5.6;
    private static final int TOWER_HIGH = 25;
    /** From here up the towers are wider. */
    private static final int TOWER_CROWN = 20;
    /** Where the claws went through the wall on the left, and how far down. */
    private static final int[][] CLAWS = {{23, 7}, {28, 3}, {33, 5}};
    /** The upper floor along that wall. */
    private static final int GALLERY = 7;
    private static final int GALLERY_EDGE = M - 8;
    private static final int[] ARCHES = {24, 34};
    /** The tower on the floor of the hall, from one end to the other. */
    private static final double FALLEN_X = M + 6.8;
    private static final double FALLEN_Y = 3.4;
    private static final int FALLEN_FROM = 20;
    private static final int FALLEN_TO = 36;
    private static final int HATCH = 41;
    private static final int CHIMNEY = 38;

    // Below
    private static final int DEEP = -21;
    private static final double NAVE = 6.5;
    private static final int NAVE_HIGH = 9;
    private static final int NAVE_FROM = 8;
    private static final int NAVE_TO = 32;
    /** Between two ribs. The first is next to the old stone. */
    private static final int[] BAYS = {15, 21, 27};
    private static final int SIDE = 21;
    private static final int TABLE = M - 17;
    private static final int BEDS = M + 17;
    private static final int STONE = 6;
    private static final Room APSE = Rooms.dome(M, DEEP, NAVE_FROM, 8.4, 12.5, 7.4, 2.6);
    private static final Room NAVE_ROOM = (x, y, z) -> Math.max(Math.max(DEEP - y, Math.max(NAVE_FROM - z, z - NAVE_TO)),
            NAVE * (Math.pow(Math.pow(Math.abs(x - M) / NAVE, 2.6) + Math.pow(Math.max(0, y - DEEP) / (double) NAVE_HIGH, 2.6), 1 / 2.6) - 1));
    private static final Room NICHES = box(M - 9, BAYS[0] - 1, M + 9, BAYS[0] + 1, DEEP, DEEP + 3).and(box(M - 9, BAYS[2] - 1, M + 9, BAYS[2] + 1, DEEP, DEEP + 3));
    private static final Room SIDES = Rooms.dome(TABLE, DEEP, SIDE, 6.2, 7.5, 6.2, 2.6).and(Rooms.dome(BEDS, DEEP, SIDE, 6.2, 7.5, 6.2, 2.6))
            .and(box(TABLE, SIDE - 1, BEDS, SIDE + 1, DEEP, DEEP + 3));
    private static final Room FOOT_OF_LADDER = Rooms.dome(M, DEEP, 38, 4.5, 6, 4.5, 2.6).and(box(M - 1, NAVE_TO, M + 1, 36, DEEP, DEEP + 3))
            .and(box(M - 1, HATCH, M + 1, HATCH, DEEP, -2));
    private static final Room ROOM = APSE.and(NAVE_ROOM).and(NICHES).and(SIDES).and(FOOT_OF_LADDER);
    private static final int[] BELOW_GROUND = {0, DEEP - 3, 0, SIZE - 1, -2, 47};

    KeepRuin(BlockPos corner, Direction ahead) {
        super(WildSites.KEEP, corner, ahead);
    }

    KeepRuin(CompoundTag tag) {
        super(WildSites.KEEP, tag);
    }

    @Override
    double fromYard(int x, int z) {
        return Math.min(away(x, z, M - WIDE - 6, FRONT - 6, M + WIDE + 6, REAR + 6) - 1, away(x, z, M - 6, 4, M + 6, FRONT));
    }

    @Override
    protected void build(WorldGenLevel level, BoundingBox chunk) {
        land(level, chunk);
        dungeon(level, chunk);
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                if (isHere(chunk, x, z)) {
                    ground(level, chunk, x, z);
                    walls(level, chunk, x, z);
                    inside(level, chunk, x, z);
                    tower(level, chunk, x, z);
                    fallen(level, chunk, x, z);
                }
            }
        }
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                if (isHere(chunk, x, z)) {
                    rubble(level, chunk, x, z, (x - M - WIDE + 1) * 0.6, (z - FRONT - 2) * 0.6);
                }
            }
        }
        gate(level, chunk, FRONT, this::left);
        gate(level, chunk, FRONT + 1, this::left);
        fireplace(level, chunk);
        hatch(level, chunk, HATCH, DEEP);
        wayToGate(level, chunk, FRONT);
    }

    // The ruin

    private static boolean isInHall(int x, int z) {
        return Math.abs(x - M) < WIDE - 1 && z > FRONT + 1 && z < REAR - 1;
    }

    /** How high the walls still are in this column. */
    private double left(int x, int z) {
        double left = 3 + 0.95 * Math.hypot(x - M - WIDE, z - FRONT);
        if (x < M - WIDE + 3) {
            for (int[] claw : CLAWS) {
                left = Math.min(left, claw[1] + 4.5 * Math.max(0, Math.abs(z - claw[0]) - 0.5));
            }
        }
        return left + 4 * (noise(x, z, 3, 3) - 0.5);
    }

    private void ground(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        court(level, chunk, x, z, FRONT);
        if (!isInHall(x, z) && fromTower(x, z) > TOWER_IN || noise(x, z, 5, 5) > 0.45 + 0.02 * Math.hypot(x - M - WIDE, z - FRONT)) {
            return;
        }
        int across = Math.abs(x - M);
        boolean isCarpet = across <= 1 && z < HATCH;
        boolean isLine = across == 2 || (z - FRONT) % 5 == 0 || x == GALLERY_EDGE;
        put(level, chunk, isCarpet ? Blocks.WOOL.red() : isLine ? RuinBlocks.SMOOTH_BLACK_STONE : RuinBlocks.BLACK_BRICKS, x, -1, z);
    }

    private void walls(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        int across = Math.abs(x - M);
        if (across > WIDE || z < FRONT || z > REAR || isInHall(x, z) || fromTower(x, z) <= TOWER_OUT) {
            return;
        }
        boolean isOuter = across == WIDE || z == FRONT || z == REAR;
        double left = left(x, z);
        boolean isSide = across >= WIDE - 1;
        int along = isSide ? z - (FRONT + REAR) / 2 : x - M;
        foot(level, chunk, RuinBlocks.BLACK_BRICKS, x, -1, z);
        // Battlements on the outer side.
        int high = isOuter ? HIGH + (Math.floorMod(along, 4) < 2 ? 2 : 1) : HIGH;
        for (int y = 0; y <= Math.min(high, left); y++) {
            boolean isWindow = isSide && Math.floorMod(along, 5) == 0 && y >= 10 && y <= 13;
            if (!isWindow) {
                mix(level, chunk, y == 0 || y == HIGH ? SMOOTH : left < high ? TORN : WALL, x, y, z);
            }
        }
    }

    private void inside(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        if (!isInHall(x, z) || fromTower(x, z) <= TOWER_OUT) {
            return;
        }
        for (int arch : ARCHES) {
            // They once reached from wall to wall. What is left of them comes from the left.
            double part = Math.abs(x - M) / (WIDE - 1.0);
            if (z == arch && x < M + 1 + 5 * noise(x, z, 3, 9)) {
                int low = (int) Math.round(8 + 8 * (1 - part * part));
                int next = (int) Math.round(8 + 8 * (1 - Math.pow(Math.min(1, part + 1 / (WIDE - 1.0)), 2)));
                mix(level, chunk, SMOOTH, x, Math.min(low, next + 1), z, x, low + 1, z);
            }
        }
        boolean isStairs = x >= M - 7 && x <= M - 6;
        if (isStairs && z >= 18 && z < 18 + GALLERY + 1) {
            int y = z - 18;
            if (y > 0) {
                mix(level, chunk, WALL, x, 0, z, x, y - 1, z);
            }
            stair(level, chunk, STEPS, AHEAD, Half.BOTTOM, x, y, z);
        }
        boolean isLanding = isStairs && z >= 26 && z <= 28;
        if (x > GALLERY_EDGE && !isLanding) {
            return;
        }
        boolean isPillar = x == GALLERY_EDGE && (z - FRONT) % 5 == 0 || isLanding && z == 28 && x == M - 6;
        if (isPillar) {
            mix(level, chunk, SMOOTH, x, 0, z, x, GALLERY - 1, z);
        }
        if (isPillar || isLanding || x == GALLERY_EDGE || noise(x, z, 4, 17) < 0.7) {
            mix(level, chunk, x == GALLERY_EDGE ? SMOOTH : WALL, x, GALLERY, z);
        }
    }

    /** From the middle of the nearest tower. */
    private static double fromTower(int x, int z) {
        return Math.hypot(Math.abs(x - M) - WIDE, z < (FRONT + REAR) / 2 ? z - FRONT : z - REAR);
    }

    private void tower(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        double out = fromTower(x, z);
        if (out > TOWER_OUT + 1) {
            return;
        }
        boolean isTorn = x > M && z < (FRONT + REAR) / 2;
        // The way in from the hall.
        double toHall = Math.abs(Math.abs(Math.abs(x - M) - WIDE) - Math.abs(z < (FRONT + REAR) / 2 ? z - FRONT : z - REAR));
        boolean isWay = isInHall(x, z) && toHall <= 1;
        double angle = Math.atan2(z - (z < (FRONT + REAR) / 2 ? FRONT : REAR), x - (x < M ? M - WIDE : M + WIDE));
        double high = isTorn ? 5 + 5 * (noise(x, z, 3, 8) - 0.5) + 0.5 * (x - M - WIDE) : TOWER_HIGH + (Math.floorMod((int) Math.floor(angle * 4), 2) == 0 ? 1 : 0);
        for (int y = 0; y <= high; y++) {
            boolean isWide = y >= TOWER_CROWN;
            if (out > (isWide ? TOWER_OUT + 1 : TOWER_OUT) || out <= TOWER_IN && y != TOWER_CROWN || isWay && y <= 3) {
                continue;
            }
            boolean isSlit = y % 8 >= 4 && y % 8 <= 6 && y < TOWER_CROWN && (x == M - WIDE || x == M + WIDE) && !isInHall(x, z);
            if (y == 0) {
                foot(level, chunk, RuinBlocks.BLACK_BRICKS, x, -1, z);
            }
            if (!isSlit) {
                mix(level, chunk, y == 0 || y == TOWER_CROWN || y == TOWER_HIGH - 1 ? SMOOTH : isTorn ? TORN : WALL, x, y, z);
            }
        }
    }

    /** One can walk through it as through a tunnel. It broke in two when it came down. */
    private void fallen(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        if (!isInHall(x, z) || z < FALLEN_FROM || z > FALLEN_TO) {
            return;
        }
        for (int y = 0; y <= 9; y++) {
            double out = Math.hypot(x - FALLEN_X, y - FALLEN_Y);
            double ragged = 3 * noise(x + 2 * y, z / 9, 3, 31);
            boolean isGap = Math.abs(z - 27.5) < ragged - 0.4 || z < FALLEN_FROM + ragged || z > FALLEN_TO - ragged;
            if (out > 3.1 && out <= 4.6 && !isGap) {
                mix(level, chunk, z % 7 == 3 ? SMOOTH : TORN, x, y, z);
            }
        }
    }

    private void fireplace(WorldGenLevel level, BoundingBox chunk) {
        mix(level, chunk, WALL, M - 5, 0, CHIMNEY, M + 5, 8, REAR - 2);
        for (int up = 9; up <= 23; up++) {
            int half = up < 11 ? 13 - up : 3;
            mix(level, chunk, up == 23 ? SMOOTH : WALL, M - half, up, CHIMNEY + 1, M + half, up, REAR - 2);
        }
        for (int side : new int[] {-1, 1}) {
            mix(level, chunk, SMOOTH, M + 5 * side, 0, CHIMNEY - 1, M + 5 * side, 5, CHIMNEY - 1);
        }
        mix(level, chunk, SMOOTH, M - 5, 6, CHIMNEY - 1, M + 5, 6, CHIMNEY);
        for (int x = M - 3; x <= M + 3; x++) {
            fill(level, chunk, Blocks.AIR, x, 0, CHIMNEY, x, Math.abs(x - M) == 3 ? 3 : 4, REAR - 2);
        }
        for (int side : new int[] {-1, 1}) {
            candles(level, chunk, Blocks.CANDLE, M + 4 * side, 7, CHIMNEY - 1, 3);
        }
    }

    // The crypt

    private void dungeon(WorldGenLevel level, BoundingBox chunk) {
        Rooms.carve(this, level, chunk, BELOW_GROUND, ROOM, 3, Blocks.AIR.defaultBlockState(), (x, y, z) -> wall(level, chunk, x, y, z));
        Rooms.soften(this, level, chunk, new int[] {0, DEEP + 5, 0, SIZE - 1, DEEP + 13, NAVE_TO + 1}, ROOM, (x, y, z) -> isRib(x, y, z), Blocks.RED_NETHER_BRICK_STAIRS);
        fill(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, M - 1, DEEP, HATCH + 1, M + 1, -2, HATCH + 2);
        for (int x = M - 7; x <= M + 7; x++) {
            for (int z = NAVE_FROM; z <= NAVE_TO; z++) {
                for (int y = DEEP; y <= DEEP + NAVE_HIGH; y++) {
                    if (isRib(x, y, z)) {
                        mix(level, chunk, SMOOTH, x, y, z);
                    }
                }
            }
        }
        for (int side : new int[] {-1, 1}) {
            grave(level, chunk, side, BAYS[0], side < 0);
            grave(level, chunk, side, BAYS[2], false);
        }
        for (int bay : BAYS) {
            hang(level, chunk, M, DEEP + 6, bay, 3);
            light(level, chunk, M, DEEP + 3, bay);
        }
        hang(level, chunk, M, DEEP + 4, 38, 2);
        stone(level, chunk);
        table(level, chunk);
        beds(level, chunk);
        binder(level, chunk, BinderModule.GUARD, M - 2, DEEP, 37, 30);
        binder(level, chunk, BinderModule.GUARD, M + 3, DEEP, 25, SIDE);
        binder(level, chunk, BinderModule.CATCHER, M - 3, DEEP, 17, SIDE);
        binder(level, chunk, BinderModule.SCRIBE, M + 2, DEEP, STONE + 5, SIDE);
        binder(level, chunk, BinderModule.CATCHER, TABLE + 4, DEEP, SIDE, SIDE);
        binder(level, chunk, BinderModule.GUARD, BEDS - 3, DEEP, SIDE, SIDE);
    }

    /** A row of blocks along the wall and the roof between two bays. */
    private static boolean isRib(int x, int y, int z) {
        // The floor is close by as well, but only from two blocks up on it no longer counts.
        double away = NAVE_ROOM.away(x, Math.max(y, DEEP + 2), z);
        return z > NAVE_FROM + 2 && z < NAVE_TO && (z - BAYS[0]) % 6 == 3 && y >= DEEP && away <= 0 && away > -1.3;
    }

    private void wall(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
        int up = y - DEEP;
        int across = Math.abs(x - M);
        if (up < 0) {
            boolean isCarpet = across <= 1 && z > STONE + 4 && z < HATCH - 1 || Math.abs(z - SIDE) <= 1 && across > 6 && across < 15;
            boolean isLine = across == 2 || across == 6 || z == STONE + 4 && across < 6;
            put(level, chunk, isCarpet ? Blocks.WOOL.red() : isLine && z < NAVE_TO ? RuinBlocks.SMOOTH_BLACK_STONE : RuinBlocks.BLACK_BRICKS, x, y, z);
        } else {
            boolean isRoof = up > 5 && ROOM.away(x, y, z) <= 1.3 && y < DEEP + 14;
            mix(level, chunk, up == 0 || up == 5 ? SMOOTH : Mix.of(isRoof ? Blocks.RED_NETHER_BRICKS : RuinBlocks.BLACK_BRICKS), x, y, z);
        }
    }

    /** A stone coffin in a niche. @param isRobbed whether it was opened, and is now where they hide things */
    private void grave(WorldGenLevel level, BoundingBox chunk, int side, int z, boolean isRobbed) {
        int x = M + 8 * side;
        for (int end = -1; end <= 1; end++) {
            put(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, x, DEEP, z + end);
            if (end < 1 && !isRobbed) {
                put(level, chunk, RuinBlocks.BLACK_BRICK_SLAB, x, DEEP + 1, z + end);
            }
        }
        if (isRobbed) {
            loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, side < 0 ? Direction.EAST : Direction.WEST), LOOT, x, DEEP, z);
            put(level, chunk, RuinBlocks.BLACK_BRICK_SLAB, M + 6 * side, DEEP, z + 1);
        }
        put(level, chunk, skull(side < 0 ? 4 : 12), x, DEEP + 1, z + 1);
        candles(level, chunk, Blocks.DYED_CANDLE.red(), M + 7 * side, DEEP, z - 1, 3);
    }

    /** They are afraid of it, and keep it in chains. */
    private void stone(WorldGenLevel level, BoundingBox chunk) {
        runeStone(level, chunk, 3, M, DEEP, STONE, false);
        for (int side : new int[] {-1, 1}) {
            for (int up : new int[] {2, 5, 7}) {
                for (int out = 4; APSE.isOpen(M + out * side, DEEP + up, STONE); out++) {
                    put(level, chunk, Blocks.IRON_CHAIN.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), M + out * side, DEEP + up, STONE);
                }
            }
            put(level, chunk, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, AHEAD), M + 4 * side, DEEP, STONE + 4);
            candles(level, chunk, Blocks.CANDLE, M + 5 * side, DEEP, STONE + 4, 4);
            candles(level, chunk, Blocks.CANDLE, M + 2 * side, DEEP, STONE + 3, 3);
            hang(level, chunk, M + 5 * side, DEEP + 7, STONE + 3, 5);
        }
        light(level, chunk, M, DEEP + 4, STONE + 4);
    }

    private void table(WorldGenLevel level, BoundingBox chunk) {
        for (int z = SIDE - 3; z <= SIDE + 3; z++) {
            put(level, chunk, upperSlab(Blocks.DARK_OAK_SLAB), TABLE - 1, DEEP, z);
            if (Math.abs(z - SIDE) % 2 == 0) {
                put(level, chunk, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST), TABLE - 2, DEEP, z);
                put(level, chunk, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST), TABLE, DEEP, z);
            } else {
                candles(level, chunk, Blocks.CANDLE, TABLE - 1, DEEP + 1, z, 2);
            }
        }
        for (int end : new int[] {-1, 1}) {
            put(level, chunk, Blocks.BARREL, TABLE + 2, DEEP, SIDE + 5 * end);
            put(level, chunk, Blocks.BARREL, TABLE + 1, DEEP, SIDE + 5 * end);
            put(level, chunk, Blocks.BARREL, TABLE + 1, DEEP + 1, SIDE + 5 * end);
        }
        loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST), LOOT, TABLE - 5, DEEP, SIDE);
        hang(level, chunk, TABLE, DEEP + 4, SIDE, 3);
    }

    private void beds(WorldGenLevel level, BoundingBox chunk) {
        for (int end : new int[] {-1, 1}) {
            for (int x : new int[] {BEDS - 2, BEDS, BEDS + 2}) {
                bed(level, chunk, end > 0 ? AHEAD : BACK, x, DEEP, SIDE + 4 * end);
            }
            put(level, chunk, Blocks.BARREL, BEDS + 1, DEEP, SIDE + 5 * end);
            candles(level, chunk, Blocks.CANDLE, BEDS + 1, DEEP + 1, SIDE + 5 * end, 2);
        }
        loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), LOOT, BEDS + 5, DEEP, SIDE);
        hang(level, chunk, BEDS, DEEP + 4, SIDE, 3);
    }
}

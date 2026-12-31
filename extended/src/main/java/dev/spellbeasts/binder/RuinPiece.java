package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.RuinBlocks;
import dev.spellbeasts.lair.Rooms;
import dev.spellbeasts.lair.Rooms.Room;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * A hall of the Archivists that something huge has torn open, and the dungeon below it where they hide now. A red carpet leads
 * through the ruin to its broken tower, and there three trapdoors in the floor cover a ladder.
 *
 * <p>Below are a guard room at the foot of the ladder, a stair, and the round archive. A stone with an old rune hangs in chains in
 * its middle. The beds are on one side of it and the vault on the other.
 */
final class RuinPiece extends SitePiece {
    static final int SIZE = 61;
    private static final int M = SIZE / 2;

    // Above the ground
    /** The walls of the hall, from the front to the tower. */
    private static final int WIDE = 8;
    private static final int FRONT = 9;
    private static final int BACK_WALL = 33;
    private static final int BAY = 6;
    private static final int HIGH = 13;
    private static final int TOWER = 40;
    private static final double TOWER_IN = 5.4;
    private static final double TOWER_OUT = 7.1;
    /** Where it was struck, right of the hall. */
    private static final int STRUCK_X = M + 11;
    private static final int STRUCK_Z = 17;

    // Below
    private static final int HATCH = 43;
    private static final int GUARD_FLOOR = -17;
    private static final int DEEP = -22;
    private static final int ARCHIVE = 19;
    private static final double ARCHIVE_WIDE = 11.5;
    private static final int BEDS = M - 20;
    private static final int VAULT = M + 20;
    private static final Room GUARD_ROOM = Rooms.dome(M, GUARD_FLOOR, TOWER, 5.4, 7, 5.4, 2.6);
    private static final Room WAY_DOWN = box(M - 1, HATCH, M + 1, HATCH, GUARD_FLOOR, -2);
    private static final Room STAIR = (x, y, z) -> Math.max(floor(z) - y, Math.max(Math.max(29 - z, z - 36), Math.hypot(x - M, Math.max(0, y - floor(z) - 4)) - 2.4));
    private static final Room ARCHIVE_ROOM = Rooms.dome(M, DEEP, ARCHIVE, ARCHIVE_WIDE, 13.5, ARCHIVE_WIDE, 2.6);
    private static final Room SIDES = Rooms.dome(BEDS, DEEP, ARCHIVE, 6.2, 7.5, 6.2, 2.6).and(Rooms.dome(VAULT, DEEP, ARCHIVE, 6.2, 7.5, 6.2, 2.6))
            .and(box(BEDS, ARCHIVE - 1, VAULT, ARCHIVE + 1, DEEP, DEEP + 3));
    private static final Room ROOM = GUARD_ROOM.and(WAY_DOWN).and(STAIR).and(ARCHIVE_ROOM).and(SIDES);
    private static final int[] BELOW_GROUND = {0, -25, 0, SIZE - 1, -2, 50};
    private static final int THICK = 3;
    /** How far round the pillars of the archive stand, in degrees from ahead on both sides. */
    private static final int[] PILLARS = {22, 67, 113, 158};

    private static final Mix WALL = Mix.of(RuinBlocks.BLACK_BRICKS);
    private static final Mix TORN = Mix.of(RuinBlocks.BLACK_BRICKS, RuinBlocks.CRACKED_BLACK_BRICKS);
    private static final Mix SMOOTH = Mix.of(RuinBlocks.SMOOTH_BLACK_STONE);
    private static final Block STEPS = RuinBlocks.BLACK_BRICK_STAIRS;
    private static final Block RED = Blocks.STAINED_GLASS.pick(DyeColor.RED);
    private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/fortress"));
    private static final int STAY_WITHIN = 14;

    RuinPiece(BlockPos corner, Direction ahead) {
        super(WildSites.RUIN, corner, SIZE, 26, 36, ahead, 0);
    }

    RuinPiece(CompoundTag tag) {
        super(WildSites.RUIN, SIZE, 26, 36, tag);
    }

    @Override
    double fromYard(int x, int z) {
        return Math.min(away(x, z, M - WIDE - 3, FRONT - 6, M + WIDE + 3, BACK_WALL), Math.hypot(x - M, z - TOWER) - TOWER_OUT - 2);
    }

    @Override
    Block soil(Block turf) {
        return BookwildBlocks.PAPER_SOIL;
    }

    @Override
    protected void build(WorldGenLevel level, BoundingBox chunk) {
        land(level, chunk);
        dungeon(level, chunk);
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                if (isHere(chunk, x, z)) {
                    ground(level, chunk, x, z);
                    hall(level, chunk, x, z);
                    tower(level, chunk, x, z);
                }
            }
        }
        crown(chunk, stones(level, chunk, SMOOTH));
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                if (isHere(chunk, x, z)) {
                    rubble(level, chunk, x, z);
                }
            }
        }
        gate(level, chunk);
        fallen(chunk, stones(level, chunk, SMOOTH));
        hatch(level, chunk);
        // No soil, or a tree could grow in front of the gate.
        trail(level, chunk, Mix.of(BookwildBlocks.PRESSED_PAPER, RuinBlocks.BLACK_BRICKS),
                new Way(1.8, 3, new double[] {M - 5, 0, 0}, new double[] {M - 2, 0, 4}, new double[] {M, 0, FRONT - 1}));
    }

    // The ruin

    private static double fromStrike(int x, int z) {
        return Math.hypot(x - STRUCK_X, z - STRUCK_Z);
    }

    /** How high the walls of the hall still are in this column. */
    private double left(int x, int z) {
        return 1 + 0.8 * fromStrike(x, z) + 4 * (noise(x, z, 3, 3) - 0.5);
    }

    private static boolean isInHall(int x, int z) {
        return Math.abs(x - M) < WIDE && z > FRONT && z < BACK_WALL;
    }

    private static double fromTower(int x, int z) {
        return Math.hypot(x - M, z - TOWER);
    }

    /** The land has come in through the holes. */
    private boolean isOvergrown(int x, int z) {
        return noise(x, z, 5, 5) > 0.35 + 0.032 * fromStrike(x, z);
    }

    private void ground(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        boolean isTower = fromTower(x, z) <= TOWER_IN;
        boolean isCourt = z < FRONT && z >= 1 && Math.abs(x - M) <= WIDE + 1 && (Math.abs(x - M) <= 3 || noise(x, z, 4, 14) + 0.06 * z > 0.5);
        if (isCourt) {
            // Paving in front of the gate, more and more broken the further out.
            put(level, chunk, RuinBlocks.BLACK_BRICKS, x, top(x, z) - 1, z);
        }
        if (!isTower && !isInHall(x, z) || isOvergrown(x, z)) {
            return;
        }
        int across = Math.abs(x - M);
        boolean isCarpet = across <= 1 && z < HATCH;
        boolean isLine = !isTower && (across == 2 || across == WIDE - 1 || (z - FRONT) % BAY == 0) || isTower && fromTower(x, z) > TOWER_IN - 1;
        put(level, chunk, isCarpet ? Blocks.WOOL.red() : isLine ? RuinBlocks.SMOOTH_BLACK_STONE : RuinBlocks.BLACK_BRICKS, x, -1, z);
    }

    private static double arch(int across) {
        return HIGH + 7.5 * (1 - Math.pow(Math.min(1, across / (double) WIDE), 1.8));
    }

    /** One column of the walls, ribs and roof of the hall. */
    private void hall(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        int across = Math.abs(x - M);
        if (z < FRONT || z > BACK_WALL || across > WIDE + 2) {
            return;
        }
        int inBay = (z - FRONT) % BAY;
        boolean isPillar = inBay == 0;
        double left = left(x, z);
        if (across > WIDE) {
            // Buttresses, lower the further out they stand.
            int high = across == WIDE + 1 ? 10 : 6;
            if (isPillar) {
                for (int y = -1; y <= Math.min(high, left); y++) {
                    if (y == high) {
                        stair(level, chunk, STEPS, x < M ? Direction.EAST : Direction.WEST, Half.BOTTOM, x, y, z);
                    } else {
                        mix(level, chunk, TORN, x, y, z);
                    }
                }
            }
            return;
        }
        boolean isWall = across == WIDE;
        boolean isFront = z == FRONT;
        if (isWall || isFront) {
            foot(level, chunk, RuinBlocks.BLACK_BRICKS, x, -1, z);
            int high = isWall ? HIGH : (int) Math.round(arch(across)) + 1;
            for (int y = 0; y <= Math.min(high, left); y++) {
                // Tall pointed windows between the pillars.
                boolean isWindow = isWall && inBay >= 2 && inBay <= 4 && y >= 3 && (inBay == 3 ? y <= 10 : y <= 9);
                if (!isWindow) {
                    mix(level, chunk, y == 0 || y == HIGH || isWall && isPillar ? SMOOTH : left < high ? TORN : WALL, x, y, z);
                }
            }
        }
        // The ribs hold longer than the roof between them.
        boolean isRib = isPillar && !isFront && fromStrike(x, z) > 12.4;
        boolean isRoof = !isFront && fromStrike(x, z) + 5 * (noise(x, z, 4, 6) - 0.5) > (x < M ? 20.5 : 17.5);
        if (isRib || isRoof) {
            int low = (int) Math.round(arch(across));
            int top = Math.max(low, (int) Math.round(arch(Math.max(0, across - 1))) - 1);
            mix(level, chunk, isRib ? SMOOTH : Mix.of(RuinBlocks.BLACK_BRICKS), x, isRib ? low - 1 : low, z, x, top, z);
        }
    }

    /** Round, and torn off slantwise. Three claws went through what is left of it. */
    private void tower(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        double out = fromTower(x, z);
        if (out <= TOWER_IN) {
            // The roof of the hall ends at the tower.
            generateAirBox(level, chunk, x, 0, z, x, 30, z);
        }
        if (out <= TOWER_IN || out > TOWER_OUT) {
            return;
        }
        double angle = Math.atan2(z - TOWER, x - M);
        double high = 19.5 - 1.15 * (x - M) + 0.35 * (z - TOWER) + 5 * (noise(x, z, 3, 8) - 0.5);
        foot(level, chunk, RuinBlocks.BLACK_BRICKS, x, -1, z);
        for (int y = 0; y <= high; y++) {
            boolean isWay = Math.abs(x - M) <= 2 && z < TOWER && y <= (Math.abs(x - M) == 2 ? 5 : 6);
            double claw = y - 6 - 5.5 * angle;
            boolean isClaw = Math.abs(angle) < 1.35 && y > 3 && y < 15 && claw > -4 && claw < 8.5 && Math.floorMod((int) Math.floor(claw + 4), 5) < 2;
            // From the front left, where one comes from, narrow windows.
            boolean isSlit = y >= 8 && y <= 12 && (z == TOWER && x < M || x == M && z > TOWER);
            if (!isWay && !isClaw && !isSlit) {
                mix(level, chunk, y == 0 || y == 7 || y == 15 ? SMOOTH : Math.abs(angle) < 1.8 ? TORN : WALL, x, y, z);
            }
        }
    }

    /** Horns like those of the Keymaster's hold. Two still stand on the high side of the tower. */
    private void crown(BoundingBox chunk, Paint paint) {
        limb(chunk, paint, new double[] {M - 6.5, 19, TOWER - 2, 1.3}, new double[] {M - 8.5, 25, TOWER - 2.5, 1.2}, new double[] {M - 7, 31, TOWER - 2, 0.9}, new double[] {M - 4, 35, TOWER - 1, 0.6});
        limb(chunk, paint, new double[] {M - 4, 19, TOWER + 5, 1.3}, new double[] {M - 5.5, 24, TOWER + 6.5, 1.2}, new double[] {M - 4.5, 29, TOWER + 5.5, 0.9}, new double[] {M - 2, 32, TOWER + 4, 0.6});
    }

    /** One more lies where it fell. */
    private void fallen(BoundingBox chunk, Paint paint) {
        limb(chunk, paint, new double[] {M + 13, 0.5, 30, 1.6}, new double[] {M + 17, 1, 34, 1.4}, new double[] {M + 19, 0.8, 39, 1.1}, new double[] {M + 18, 1.5, 43, 0.6});
    }

    /** What came down, in heaps on both sides of the broken wall. */
    private void rubble(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        double from = Math.hypot((x - M - 9) * 0.9, (z - STRUCK_Z - 1) * 0.62);
        double high = 3.4 * Math.exp(-from * from / 22) + 2.4 * (noise(x, z, 3, 12) - 0.62);
        int y = top(x, z);
        if (high < 0.35 || Math.abs(x - M) <= 2 || from > 8 || y == ELSEWHERE) {
            return;
        }
        int full = (int) high;
        for (int up = 0; up < full; up++) {
            if (isFree(level, chunk, x, y + up, z)) {
                mix(level, chunk, TORN, x, y + up, z);
            }
        }
        if (high - full > 0.5 && isFree(level, chunk, x, y + full, z)) {
            put(level, chunk, RuinBlocks.BLACK_BRICK_SLAB, x, y + full, z);
        }
    }

    /** A keyhole, as at the hold: round above, with a slot that gets wider towards the ground. */
    private static double fromKeyhole(int x, int y) {
        int across = Math.abs(x - M);
        return Math.min(Math.hypot(across, y - 7) - 2.7, Math.max(across - 1 - 0.3 * Math.max(0, 5 - y), y - 6));
    }

    private void gate(WorldGenLevel level, BoundingBox chunk) {
        for (int x = M - 5; x <= M + 5; x++) {
            for (int y = 0; y <= 11; y++) {
                double away = fromKeyhole(x, y);
                if (away <= 0) {
                    put(level, chunk, Blocks.AIR, x, y, FRONT);
                } else if (away <= 1 && y <= left(x, FRONT)) {
                    put(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, x, y, FRONT);
                }
            }
        }
    }

    // The way down

    private void hatch(WorldGenLevel level, BoundingBox chunk) {
        fill(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, M - 2, -1, HATCH - 1, M + 2, -1, HATCH + 1);
        fill(level, chunk, Blocks.WOOL.red(), M - 1, -1, HATCH - 1, M + 1, -1, HATCH - 1);
        for (int x = M - 1; x <= M + 1; x++) {
            // One of them was left open.
            put(level, chunk, Blocks.DARK_OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, BACK).setValue(TrapDoorBlock.HALF, Half.TOP)
                    .setValue(TrapDoorBlock.OPEN, x == M), x, -1, HATCH);
            for (int y = GUARD_FLOOR; y <= -2; y++) {
                put(level, chunk, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, BACK), x, y, HATCH);
            }
        }
        // Somebody lights it every day.
        put(level, chunk, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), M + 2, 0, HATCH + 1);
    }

    private static Room box(double x0, double z0, double x1, double z1, int y0, int y1) {
        return (x, y, z) -> Math.max(Math.max(y0 - y, y - y1), Math.max(Math.max(x0 - x, x - x1), Math.max(z0 - z, z - z1)));
    }

    // The dungeon

    /** The lowest free block. It falls from the guard room to the archive. */
    private static int floor(int z) {
        return Math.clamp(z - 36 + GUARD_FLOOR, DEEP, GUARD_FLOOR);
    }

    private void dungeon(WorldGenLevel level, BoundingBox chunk) {
        // Around the way up only a thin wall, or it would come out of the ground.
        Rooms.carve(this, level, chunk, BELOW_GROUND, ROOM, THICK, Blocks.AIR.defaultBlockState(), (x, y, z) -> wall(level, chunk, x, y, z));
        Rooms.Covered covered = covered(this::pillars);
        Rooms.soften(this, level, chunk, new int[] {0, DEEP + 6, 0, SIZE - 1, -8, 32}, ROOM, covered, Blocks.RED_NETHER_BRICK_STAIRS);
        fill(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, M - 1, GUARD_FLOOR, HATCH + 1, M + 1, -2, HATCH + 2);
        for (int x = M - 2; x <= M + 2; x++) {
            for (int z = 31; z <= 35; z++) {
                stair(level, chunk, STEPS, AHEAD, Half.BOTTOM, x, floor(z), z);
            }
        }
        pillars(chunk, stones(level, chunk, SMOOTH));
        guardRoom(level, chunk);
        archive(level, chunk);
        beds(level, chunk);
        vault(level, chunk);
        binder(level, chunk, BinderModule.GUARD, M - 2, GUARD_FLOOR, TOWER - 2);
        binder(level, chunk, BinderModule.SCRIBE, M, DEEP, ARCHIVE - 8);
        binder(level, chunk, BinderModule.CATCHER, M + 6, DEEP, ARCHIVE + 4);
        binder(level, chunk, BinderModule.GUARD, M - 6, DEEP, ARCHIVE + 4);
        binder(level, chunk, BinderModule.GUARD, BEDS + 1, DEEP, ARCHIVE);
        binder(level, chunk, BinderModule.CATCHER, VAULT - 1, DEEP, ARCHIVE);
    }

    private void wall(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
        double away = ROOM.away(x, y, z);
        int floor = floor(z);
        if (y < floor) {
            floor(level, chunk, x, y, z, y == floor - 1);
            return;
        }
        int up = y - floor;
        double out = Math.hypot(x - M, z - ARCHIVE);
        if (up < 5 && ARCHIVE_ROOM.away(x, y, z) <= 1 && isShelf(x, z)) {
            put(level, chunk, Blocks.BOOKSHELF, x, y, z);
        } else if (out > ARCHIVE_WIDE - 1 && out < ARCHIVE_WIDE + 3 && up == 6 && isShelf(x, z) && away <= 2) {
            put(level, chunk, away <= 1 ? RED : Blocks.SHROOMLIGHT, x, y, z);
        } else {
            mix(level, chunk, up == 0 || up == 5 ? SMOOTH : up < 5 ? WALL : Mix.of(away <= 1.3 ? Blocks.RED_NETHER_BRICKS : RuinBlocks.BLACK_BRICKS), x, y, z);
        }
    }

    /** The parts of the wall of the archive that are full of books: between the ways, and the whole far side. */
    private static boolean isShelf(int x, int z) {
        double angle = Math.toDegrees(Math.atan2(Math.abs(x - M), z - ARCHIVE));
        for (int pillar : PILLARS) {
            if (Math.abs(angle - pillar) < 8) {
                return false;
            }
        }
        return angle > 20 && angle < 70 || angle > 110;
    }

    private void floor(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, boolean isTop) {
        double out = Math.hypot(x - M, z - ARCHIVE);
        boolean isCarpet = Math.abs(x - M) <= 1 && z > ARCHIVE + 4 && z < HATCH - 1 && (z > 35 || z < 31)
                || Math.abs(z - ARCHIVE) <= 1 && Math.abs(x - M) > 4 && x > BEDS - 1 && x < VAULT + 1;
        boolean isRing = out > 4 && out <= 5 || out > 9.5 && out <= 10.5;
        put(level, chunk, !isTop ? RuinBlocks.BLACK_BRICKS : isCarpet ? Blocks.WOOL.red() : isRing ? Blocks.RED_NETHER_BRICKS
                : out < 9.5 ? RuinBlocks.SMOOTH_BLACK_STONE : RuinBlocks.BLACK_BRICKS, x, y, z);
    }

    private static double[] round(int side, int degrees, double radius, double y, double thick) {
        double angle = Math.toRadians(degrees);
        return new double[] {M + side * radius * Math.sin(angle), y, ARCHIVE + radius * Math.cos(angle), thick};
    }

    /** They run on under the roof as ribs. */
    private void pillars(BoundingBox chunk, Paint paint) {
        for (int side : new int[] {-1, 1}) {
            for (int pillar : PILLARS) {
                limb(chunk, paint, round(side, pillar, 9.4, DEEP, 1.4), round(side, pillar, 9.4, DEEP + 1, 1), round(side, pillar, 9.4, DEEP + 7, 1),
                        round(side, pillar, 8, DEEP + 11, 1.2), round(side, pillar, 5, DEEP + 13, 1), round(side, pillar, 1, DEEP + 14, 1));
            }
        }
    }

    private void light(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
        if (isFree(level, chunk, x, y, z)) {
            put(level, chunk, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), x, y, z);
        }
    }

    private void guardRoom(WorldGenLevel level, BoundingBox chunk) {
        for (int side : new int[] {-1, 1}) {
            hang(level, chunk, M + 3 * side, GUARD_FLOOR + 4, TOWER, 1);
            put(level, chunk, Blocks.BARREL, M + 4 * side, GUARD_FLOOR, TOWER + 2);
            candles(level, chunk, Blocks.CANDLE, M + 4 * side, GUARD_FLOOR + 1, TOWER + 2, 3);
        }
    }

    /** The stone with the rune hangs over a round step, and the Scribes sit around it. */
    private void archive(WorldGenLevel level, BoundingBox chunk) {
        ledge(level, chunk, STEPS, Half.BOTTOM, false, DEEP, M - 4, ARCHIVE - 2, M + 4, ARCHIVE + 2);
        fill(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, M - 3, DEEP, ARCHIVE - 1, M + 3, DEEP, ARCHIVE + 1);
        for (int side = -3; side <= 3; side++) {
            // Its lower end broke off slantwise.
            for (int up = side > 1 ? 1 : 0; up <= 8; up++) {
                for (int deep = -1; deep <= 1; deep++) {
                    put(level, chunk, deep != 0 && OldRunes.isCarved(0, side, up - 1) ? RuinBlocks.OLD_RUNE : RuinBlocks.PALE_STONE, M + side, DEEP + 2 + up, ARCHIVE + deep);
                }
            }
        }
        for (int side : new int[] {-2, 2}) {
            fill(level, chunk, Blocks.IRON_CHAIN, M + side, DEEP + 11, ARCHIVE, M + side, DEEP + 12, ARCHIVE);
        }
        for (int side : new int[] {-1, 1}) {
            // Desks on both sides, with light to read by.
            for (int end : new int[] {-1, 1}) {
                put(level, chunk, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, end > 0 ? AHEAD : BACK), M + 2 * side, DEEP, ARCHIVE + 5 * end);
                candles(level, chunk, Blocks.CANDLE, M + 3 * side, DEEP, ARCHIVE + 5 * end, 3);
            }
            for (int pillar : new int[] {45, 135}) {
                double[] at = round(side, pillar, 7.5, 0, 0);
                hang(level, chunk, (int) Math.round(at[0]), DEEP + 7, (int) Math.round(at[2]), 5);
                light(level, chunk, (int) Math.round(at[0]), DEEP + 3, (int) Math.round(at[2]));
            }
        }
    }

    private void beds(WorldGenLevel level, BoundingBox chunk) {
        for (int end : new int[] {-1, 1}) {
            for (int x : new int[] {BEDS - 2, BEDS, BEDS + 2}) {
                BlockState bed = Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, end > 0 ? AHEAD : BACK);
                put(level, chunk, bed.setValue(BedBlock.PART, BedPart.FOOT), x, DEEP, ARCHIVE + 4 * end);
                put(level, chunk, bed.setValue(BedBlock.PART, BedPart.HEAD), x, DEEP, ARCHIVE + 5 * end);
            }
            for (int x : new int[] {BEDS - 1, BEDS + 1}) {
                put(level, chunk, Blocks.BARREL, x, DEEP, ARCHIVE + 5 * end);
                candles(level, chunk, Blocks.CANDLE, x, DEEP + 1, ARCHIVE + 5 * end, 2);
            }
        }
        table(level, chunk);
        hang(level, chunk, BEDS, DEEP + 4, ARCHIVE, 3);
    }

    /** Against the far wall, with a seat at each end. */
    private void table(WorldGenLevel level, BoundingBox chunk) {
        for (int z = ARCHIVE - 1; z <= ARCHIVE + 1; z++) {
            put(level, chunk, upperSlab(Blocks.DARK_OAK_SLAB), BEDS - 5, DEEP, z);
        }
        candles(level, chunk, Blocks.CANDLE, BEDS - 5, DEEP + 1, ARCHIVE, 4);
        put(level, chunk, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, BACK), BEDS - 5, DEEP, ARCHIVE - 2);
        put(level, chunk, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, AHEAD), BEDS - 5, DEEP, ARCHIVE + 2);
    }

    /** What they saved from above. */
    private void vault(WorldGenLevel level, BoundingBox chunk) {
        for (int end = -1; end <= 1; end++) {
            put(level, chunk, Blocks.GILDED_BLACKSTONE, VAULT + 5, DEEP, ARCHIVE + 2 * end);
            if (end != 0) {
                candles(level, chunk, Blocks.DYED_CANDLE.red(), VAULT + 5, DEEP + 1, ARCHIVE + 2 * end, 4);
                loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, end > 0 ? BACK : AHEAD), LOOT, VAULT, DEEP, ARCHIVE + 5 * end);
                put(level, chunk, Blocks.DECORATED_POT, VAULT - 1, DEEP, ARCHIVE + 5 * end);
                put(level, chunk, Blocks.DECORATED_POT, VAULT + 1, DEEP, ARCHIVE + 5 * end);
            }
        }
        for (int end : new int[] {-1, 1}) {
            // Broken pieces of old stones lean in the corners.
            for (int side = 3; side <= 4; side++) {
                for (int up = 0; up <= (side == 3 ? 2 : 3); up++) {
                    put(level, chunk, up == 1 && side == 4 ? RuinBlocks.OLD_RUNE : RuinBlocks.PALE_STONE, VAULT + side, DEEP + up, ARCHIVE + 4 * end);
                }
            }
        }
        loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), LOOT, VAULT + 5, DEEP + 1, ARCHIVE);
        hang(level, chunk, VAULT, DEEP + 4, ARCHIVE, 3);
    }

    private void binder(WorldGenLevel level, BoundingBox chunk, EntityType<? extends Binder> type, int x, int y, int z) {
        settle(level, chunk, type, BeastEntity.wildLevel(level, world(x, y, z)), x, y, z, binder -> {
            binder.setHomeTo(world(M, DEEP, ARCHIVE), STAY_WITHIN + 8);
            binder.standGuard();
        });
    }
}

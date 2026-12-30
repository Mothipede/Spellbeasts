package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.lair.Rooms;
import dev.spellbeasts.lair.Rooms.Room;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The Keymaster's hold: a black dome in the grip of eight horns, like a crown. One goes in through a keyhole that glows red, into
 * a round hall with his keys on its walls. He waits in the middle, and behind him a rare beast sits in a cage that only his key opens.
 *
 * <p>The pillars round the middle are what one hides behind from his keys.
 */
public final class HoldPiece extends SitePiece {
    static final int SIZE = 43;
    private static final int M = SIZE / 2;
    /** The middle of the hall, ahead. The floor lies one above the ground. */
    private static final int HALL = 23;
    private static final double RADIUS = 12.4;
    private static final int CAGE = 32;
    /** Thick enough for the lights in it, with stone behind them. */
    private static final int THICK = 3;
    private static final int FRONT = 6;
    private static final Room ROOM = Rooms.dome(M, 1, HALL, RADIUS, 12.5, RADIUS, 2.6).and(Rooms.dome(M, 1, CAGE + 0.5, 5.4, 8.5, 5, 2.6));
    /** Everything outside of the walls. */
    private static final Room OUTSIDE = (x, y, z) -> ROOM.away(x, y, z) <= THICK || isFront(x, y, z) ? 1 : 0;
    private static final int[] AROUND = {0, 0, 0, SIZE - 1, 20, SIZE - 1};
    /** Where the walls end and the domes begin, inside and outside. */
    private static final int DOME = 7;
    private static final int[] LOW = {0, 0, 0, SIZE - 1, DOME - 1, SIZE - 1};
    private static final int[] HIGH = {0, DOME, 0, SIZE - 1, 20, SIZE - 1};
    /** Where the pillars and the horns stand on both sides, in degrees from ahead. The lights are between them. */
    private static final int[] HORNS = {42, 78, 114, 150};

    private static final Mix WALL = Mix.of(Blocks.POLISHED_BLACKSTONE_BRICKS);
    private static final Mix ROOF = Mix.of(Blocks.DEEPSLATE_TILES);
    private static final Mix LINING = Mix.of(Blocks.RED_NETHER_BRICKS);
    private static final Mix HORN = Mix.of(Blocks.POLISHED_BLACKSTONE);
    private static final Block STAIR = Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS;
    private static final Block RED = Blocks.STAINED_GLASS.pick(DyeColor.RED);
    private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/keymaster_hold"));

    public HoldPiece(BlockPos corner, Direction ahead) {
        super(BinderModule.HOLD_PIECE, corner, SIZE, ahead, 0);
    }

    HoldPiece(CompoundTag tag) {
        super(BinderModule.HOLD_PIECE, SIZE, tag);
    }

    @Override
    double fromYard(int x, int z) {
        return Math.min(Math.hypot(x - M, z - HALL) - RADIUS - THICK - 2, away(x, z, M - 7, 1, M + 7, SIZE - 4));
    }

    @Override
    protected void build(WorldGenLevel level, BoundingBox chunk) {
        land(level, chunk);
        front(level, chunk);
        Rooms.carve(this, level, chunk, AROUND, ROOM, THICK, Blocks.AIR.defaultBlockState(), (x, y, z) -> wall(level, chunk, x, y, z));
        Rooms.Covered inside = covered(this::pillars);
        Rooms.soften(this, level, chunk, LOW, ROOM, inside, STAIR);
        Rooms.soften(this, level, chunk, HIGH, ROOM, inside, Blocks.RED_NETHER_BRICK_STAIRS);
        Rooms.Covered outside = covered(this::horns);
        Rooms.soften(this, level, chunk, LOW, OUTSIDE, outside, STAIR, Half.BOTTOM);
        Rooms.soften(this, level, chunk, HIGH, OUTSIDE, outside, Blocks.DEEPSLATE_TILE_STAIRS, Half.BOTTOM);
        horns(chunk, stones(level, chunk, HORN));
        gate(level, chunk);
        court(level, chunk);
        pillars(chunk, stones(level, chunk, HORN));
        chandelier(level, chunk);
        keys(level, chunk);
        things(level, chunk);
        cage(level, chunk, M, 1, CAGE, BACK, Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_STAIRS, Blocks.CHISELED_POLISHED_BLACKSTONE,
                Blocks.IRON_DOOR.defaultBlockState(), true);
        captive(level, chunk, M, 1, CAGE, Math.clamp(BeastEntity.wildLevel(level, world(M, 2, CAGE)), 3, 4), BeastEntity::lockIn);
        settle(level, chunk, BinderModule.KEYMASTER, Keymaster.LEVEL, M, 1, HALL, Keymaster::keepHold);
    }

    // Outside

    /** Walls with a foot and a band below, tiles above that are red from inside, and in the walls of the hall red lights behind glass. */
    private void wall(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
        double away = ROOM.away(x, y, z);
        if (y < 1) {
            floor(level, chunk, x, y, z);
        } else if (y >= 3 && y <= 5 && z < CAGE - 3 && z > HALL - 10 && away <= 2 && fromHorn(x, z) > 2.5) {
            put(level, chunk, away <= 1 ? RED : Blocks.SHROOMLIGHT, x, y, z);
        } else {
            mix(level, chunk, y == 1 || y == DOME - 1 ? HORN : y < DOME ? WALL : away <= 1.3 ? LINING : ROOF, x, y, z);
        }
    }

    /** Blocks along the wall from here to the nearest horn. */
    private static double fromHorn(int x, int z) {
        double angle = Math.toDegrees(Math.atan2(Math.abs(x - M), z - HALL));
        double off = 360;
        for (int horn : HORNS) {
            off = Math.min(off, Math.abs(angle - horn));
        }
        return Math.toRadians(off) * Math.hypot(x - M, z - HALL);
    }

    /** All places that these limbs fill, also those in other chunks. */
    private static Rooms.Covered covered(BiConsumer<BoundingBox, Paint> limbs) {
        Set<BlockPos> places = new HashSet<>();
        limbs.accept(BoundingBox.infinite(), (x, y, z, along) -> places.add(new BlockPos(x, y, z)));
        return (x, y, z) -> places.contains(new BlockPos(x, y, z));
    }

    private static double[] round(int side, int degrees, double radius, double y, double thick) {
        double angle = Math.toRadians(degrees);
        return new double[] {M + side * radius * Math.sin(angle), y, HALL + radius * Math.cos(angle), thick};
    }

    /** They stand off from the walls, bend in over the dome and end in the air above it. */
    private void horns(BoundingBox chunk, Paint paint) {
        for (int side : new int[] {-1, 1}) {
            for (int horn : HORNS) {
                limb(chunk, paint, round(side, horn, 16.4, -1, 1.6), round(side, horn, 16.6, 5, 1.5), round(side, horn, 15, 11, 1.3),
                        round(side, horn, 11.6, 16, 1.1), round(side, horn, 9.6, 20, 0.9), round(side, horn, 9.4, 23, 0.6));
            }
        }
    }

    /** The front of the way in, a wide shield whose edge stands out. */
    private static boolean isFront(int x, int y, int z) {
        double out = Math.pow(Math.pow(Math.abs(x - M) / 7.4, 2.6) + Math.pow(Math.max(0, y) / 14.4, 2.6), 1 / 2.6);
        return z >= (out > 0.86 ? FRONT - 1 : FRONT) && z <= HALL - 10 && y >= -1 && out <= 1;
    }

    private void front(WorldGenLevel level, BoundingBox chunk) {
        for (int x = M - 7; x <= M + 7; x++) {
            for (int z = FRONT - 1; z <= HALL - 10; z++) {
                for (int y = -1; y <= 14; y++) {
                    if (isFront(x, y, z)) {
                        mix(level, chunk, z < FRONT ? HORN : WALL, x, y, z);
                    }
                }
            }
        }
    }

    /** A keyhole: round above, and below it a slot that gets wider towards the ground. How far this place is from it. */
    private static double fromKeyhole(int x, int y) {
        int across = Math.abs(x - M);
        double slot = Math.max(across - 1.2 - 0.3 * Math.max(0, 6 - y), y - 7);
        return Math.min(Math.hypot(across, y - 8) - 3.2, slot);
    }

    private void gate(WorldGenLevel level, BoundingBox chunk) {
        for (int x = M - 7; x <= M + 7; x++) {
            for (int y = 1; y <= 13; y++) {
                double away = fromKeyhole(x, y);
                if (away <= 0) {
                    generateAirBox(level, chunk, x, y, FRONT, x, y, HALL - 11);
                } else if (away <= 1) {
                    put(level, chunk, RED, x, y, FRONT);
                    put(level, chunk, Blocks.SHROOMLIGHT, x, y, FRONT + 1);
                } else if (away <= 2 && isFront(x, y, FRONT)) {
                    put(level, chunk, Blocks.CHISELED_POLISHED_BLACKSTONE, x, y, FRONT);
                }
            }
        }
        for (int x = M - 4; x <= M + 4; x++) {
            stair(level, chunk, STAIR, AHEAD, Half.BOTTOM, x, 0, FRONT - 1);
        }
        for (int side : new int[] {-1, 1}) {
            put(level, chunk, Blocks.WALL_BANNER.pick(DyeColor.RED).defaultBlockState().setValue(WallBannerBlock.FACING, BACK), M + 5 * side, 5, FRONT - 1);
        }
    }

    /** What lies before the door: a paved way, two bowls of fire and two columns. */
    private void court(WorldGenLevel level, BoundingBox chunk) {
        for (int side : new int[] {-1, 1}) {
            int bowl = M + 7 * side;
            put(level, chunk, Blocks.CHISELED_POLISHED_BLACKSTONE, bowl, 0, 2);
            put(level, chunk, Blocks.POLISHED_BASALT, bowl, 1, 2);
            ledge(level, chunk, STAIR, Half.TOP, false, 2, bowl - 1, 1, bowl + 1, 3);
            put(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICKS, bowl, 2, 2);
            put(level, chunk, Blocks.CAMPFIRE, bowl, 3, 2);
            column(level, chunk, M + 12 * side, 4);
        }
        for (int x = M - 3; x <= M + 3; x++) {
            for (int z = 0; z < FRONT - 1; z++) {
                int y = top(x, z);
                if (y != ELSEWHERE) {
                    put(level, chunk, Math.abs(x - M) == 3 ? Blocks.POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS, x, y - 1, z);
                }
            }
        }
    }

    private void column(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        int y = top(x, z);
        if (y != ELSEWHERE) {
            fill(level, chunk, Blocks.POLISHED_BASALT, x, y, z, x, y + 5, z);
            put(level, chunk, Blocks.CHISELED_POLISHED_BLACKSTONE, x, y, z);
            put(level, chunk, Blocks.CHISELED_POLISHED_BLACKSTONE, x, y + 5, z);
        }
    }

    // Inside

    /** Rings around the middle, and a carpet from the door to the cage. It lies in the floor, so that nobody trips. */
    private void floor(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
        double out = Math.hypot(x - M, z - HALL);
        if (y == 0 && Math.abs(x - M) <= 1 && z > FRONT + 2 && z < CAGE - 3 && out > 3.4) {
            put(level, chunk, Blocks.WOOL.red(), x, y, z);
        } else if (y == 0 && (out < 1.5 || out > 2.5 && out < 3.5 || out > 6 && out < 7)) {
            put(level, chunk, Blocks.RED_NETHER_BRICKS, x, y, z);
        } else if (y == 0 && out < 7) {
            put(level, chunk, Blocks.POLISHED_DEEPSLATE, x, y, z);
        } else {
            mix(level, chunk, WALL, x, y, z);
        }
    }

    /** Wide at the foot, and at the top they run on as ribs to the middle of the roof. */
    private void pillars(BoundingBox chunk, Paint paint) {
        for (int side : new int[] {-1, 1}) {
            for (int horn : HORNS) {
                limb(chunk, paint, round(side, horn, 8.4, 1, 1.5), round(side, horn, 8.4, 2, 1), round(side, horn, 8.4, 8, 1),
                        round(side, horn, 8, 11, 1.5), round(side, horn, 5, 13, 1), round(side, horn, 1, 14, 1));
            }
        }
    }

    private void chandelier(WorldGenLevel level, BoundingBox chunk) {
        fill(level, chunk, Blocks.IRON_CHAIN, M, 10, HALL, M, 13, HALL);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                double out = Math.hypot(x, z);
                if (out > 2.4 && out < 3.5) {
                    put(level, chunk, Blocks.POLISHED_BLACKSTONE_BRICKS, M + x, 9, HALL + z);
                    if ((x + z) % 2 == 0) {
                        candles(level, chunk, Blocks.DYED_CANDLE.red(), M + x, 10, HALL + z, 3);
                    }
                } else if (out <= 2.4 && (x == 0 || z == 0)) {
                    put(level, chunk, log(Blocks.POLISHED_BASALT, x == 0 ? Direction.Axis.Z : Direction.Axis.X), M + x, 9, HALL + z);
                }
                if (out == 3) {
                    hang(level, chunk, M + x, 8, HALL + z);
                }
            }
        }
        // More light than all these give, or nobody would see the keys and the ribs of the roof.
        for (int side : new int[] {-1, 1}) {
            for (int horn = 24; horn < 180; horn += 36) {
                double[] at = round(side, horn, 9.5, 0, 0);
                for (int y : new int[] {4, 9}) {
                    put(level, chunk, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), (int) Math.round(at[0]), y, (int) Math.round(at[2]));
                }
            }
        }
    }

    /** All the keys he has ever had, on the walls between the lights. */
    private void keys(WorldGenLevel level, BoundingBox chunk) {
        for (int x = M - 13; x <= M + 13; x++) {
            for (int z = HALL - 9; z < CAGE - 3; z++) {
                for (int y = 2; y <= 6 && isHere(chunk, x, z); y++) {
                    Direction in = x < M ? Direction.EAST : Direction.WEST;
                    if (Math.abs(x - M) > 6 && (y + z) % 2 == 0 && ROOM.isOpen(x, y, z) && !ROOM.isOpen(x - in.getStepX(), y, z) && fromHorn(x, z) < 2.4) {
                        put(level, chunk, Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(TripWireHookBlock.FACING, in), x, y, z);
                    }
                }
            }
        }
    }

    /** Beside the cage: what he keeps, and what he makes his keys with. And the book that he writes in. */
    private void things(WorldGenLevel level, BoundingBox chunk) {
        loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), LOOT, M - 6, 1, CAGE);
        put(level, chunk, Blocks.DECORATED_POT, M - 7, 1, CAGE);
        put(level, chunk, Blocks.DECORATED_POT, M - 8, 1, CAGE - 1);
        put(level, chunk, Blocks.ANVIL, M + 6, 1, CAGE);
        put(level, chunk, Blocks.SMITHING_TABLE, M + 7, 1, CAGE);
        put(level, chunk, Blocks.CAULDRON, M + 8, 1, CAGE - 1);
        for (int z = HALL - 1; z <= HALL + 1; z++) {
            fill(level, chunk, Blocks.BOOKSHELF, M - 12, 1, z, M - 12, 2, z);
        }
        book(level, chunk, M - 10, 1, HALL, Direction.EAST);
    }
}

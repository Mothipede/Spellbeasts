package dev.spellbeasts.binder;

import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.RuinBlocks;
import dev.spellbeasts.gate.AltarBlock;
import dev.spellbeasts.shapeshifter.Lands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The temple with the altar: five terraces, each lower than the one below it, so that it seems to reach even higher than it does.
 * One long stair leads straight up to the altar under the open sky. A fire burns on every corner, and six tall stones with glowing
 * runes lean against its foot, one for each of the {@link Lands}.
 */
final class AltarPiece extends RuneSite {
    static final int SIZE = 89;
    /** The middle across, and ahead. More land lies in front than behind, for a gentle way up to the stair. */
    private static final int C = SIZE / 2, D = C + 6;
    /** How high the floor on each terrace is, and how far it reaches from the middle. */
    private static final int[] FLOORS = {8, 15, 21, 26, 30};
    private static final int[] HALVES = {30, 25, 20, 15, 10};
    private static final int LAST = FLOORS.length - 1;
    private static final int TOP = FLOORS[LAST];
    /** Half the width of the stair, without and with the walls beside it. */
    private static final int STAIR = 4, STAIR_WALL = 6;
    /** Half the width of the level ground in front of the stair. */
    private static final int FORECOURT = 15;
    /** Pillars in the wall of a terrace: so wide, and one every so many blocks. */
    private static final int PILLAR = 2, PILLARS = 5;
    /** The altar's step up from the floor around it. */
    private static final int STEP = 4;
    /** Where the pillars with the highest fires stand. */
    private static final int HIGH_FIRES = 8;

    AltarPiece(BlockPos corner, Direction ahead) {
        super(WildSites.ALTAR, corner, SIZE, 10, 45, ahead);
    }

    AltarPiece(CompoundTag tag) {
        super(WildSites.ALTAR, SIZE, 10, 45, tag);
    }

    /** From the middle to the farther of the two sides, because everything here is square. */
    private static int out(int x, int z) {
        return Math.max(Math.abs(x - C), Math.abs(z - D));
    }

    @Override
    double fromYard(int x, int z) {
        // The place in front of the stair is part of it, wide enough that no branches hang over the way up.
        int inFront = Math.max(Math.abs(x - C) - FORECOURT, Math.max(z - D, D - z - TOP - HALVES[LAST] - 3));
        return Math.min(out(x, z) - HALVES[0] - 4, inFront);
    }

    @Override
    protected void build(WorldGenLevel level, BoundingBox chunk) {
        land(level, chunk);
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                if (isHere(chunk, x, z)) {
                    ground(level, chunk, x, z);
                    terraces(level, chunk, x, z);
                    stair(level, chunk, x, z);
                }
            }
        }
        fires(level, chunk);
        stones(level, chunk);
        altar(level, chunk);
        offerings(level, chunk);
    }

    /** Bare around the foot, so that no tree grows into the walls or in the way up. */
    private void ground(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        // In front it goes on to the edge of the land that belongs to the temple.
        double away = z < D - HALVES[0] ? Math.abs(x - C) - FORECOURT : fromYard(x, z);
        if (away + 2 * noise(x, z, 4, 3) <= 0) {
            put(level, chunk, BookwildBlocks.PRESSED_PAPER, x, top(x, z) - 1, z);
        }
    }

    // The terraces

    private void terraces(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        int out = out(x, z);
        if (out <= HALVES[0]) {
            // Down into the ground, because there may be a cave below.
            fill(level, chunk, RuinBlocks.PALE_STONE, x, -4, z, x, -1, z);
        }
        for (int i = 0; i <= LAST && out <= HALVES[i]; i++) {
            int bottom = i == 0 ? 0 : FLOORS[i - 1];
            if (out < HALVES[i]) {
                fill(level, chunk, RuinBlocks.PALE_STONE, x, bottom, z, x, FLOORS[i] - 1, z);
            } else {
                wall(level, chunk, x, z, bottom, FLOORS[i] - 1);
            }
        }
        if (out < HALVES[LAST] - 1) {
            put(level, chunk, floor(Math.abs(x - C), Math.abs(z - D)), x, TOP - 1, z);
        }
    }

    /** The outermost layer: a dark foot and a dark edge, and between them pillars with the wall set back behind them. */
    private void wall(WorldGenLevel level, BoundingBox chunk, int x, int z, int bottom, int top) {
        int out = out(x, z);
        int along = Math.min(Math.abs(x - C), Math.abs(z - D));
        put(level, chunk, RuinBlocks.BLACK_BRICKS, x, bottom, z);
        put(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, x, top, z);
        if ((out - along) % PILLARS < PILLAR) {
            fill(level, chunk, RuinBlocks.PALE_STONE, x, bottom + 1, z, x, top - 1, z);
        } else {
            Direction inward = Math.abs(z - D) == out ? z < D ? AHEAD : BACK : x < C ? Direction.EAST : Direction.WEST;
            stair(level, chunk, RuinBlocks.PALE_STONE_STAIRS, inward, Half.TOP, x, top - 1, z);
        }
    }

    /** Dark, with a line of light from each of the four fires to the altar. */
    private static Block floor(int across, int along) {
        return across == along && across > STEP && across < HIGH_FIRES - 1 ? RuinBlocks.OLD_RUNE : RuinBlocks.SMOOTH_BLACK_STONE;
    }

    // The way up

    /** One block up for each block ahead, over all terraces, between two walls that rise with it. */
    private void stair(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        int side = Math.abs(x - C);
        int y = TOP - (D - z - HALVES[LAST]);
        if (side > STAIR_WALL || y < 0 || y >= TOP) {
            return;
        }
        boolean isWall = side > STAIR;
        int top = isWall ? y + 2 : y;
        fill(level, chunk, RuinBlocks.PALE_STONE, x, -4, z, x, top - 1, z);
        stair(level, chunk, isWall ? RuinBlocks.BLACK_BRICK_STAIRS : RuinBlocks.PALE_STONE_STAIRS, AHEAD, Half.BOTTOM, x, top, z);
    }

    // Fires, stones and the altar

    private void fires(WorldGenLevel level, BoundingBox chunk) {
        for (int side : new int[] {-1, 1}) {
            for (int end : new int[] {-1, 1}) {
                for (int i = 0; i < LAST; i++) {
                    int far = HALVES[i] - 1;
                    fire(level, chunk, C + side * far, FLOORS[i], D + end * far);
                }
                int x = C + side * HIGH_FIRES, z = D + end * HIGH_FIRES;
                fill(level, chunk, RuinBlocks.BLACK_BRICKS, x - 1, TOP, z - 1, x + 1, TOP, z + 1);
                fill(level, chunk, RuinBlocks.PALE_STONE, x - 1, TOP + 1, z - 1, x + 1, TOP + 4, z + 1);
                fire(level, chunk, x, TOP + 5, z);
            }
            // Where the walls beside the stair end.
            int x = C + side * STAIR_WALL, z = D - HALVES[LAST] - TOP - 1;
            fill(level, chunk, RuinBlocks.PALE_STONE, x - 1, -4, z - 1, x + 1, 2, z + 1);
            fire(level, chunk, x, 3, z);
        }
    }

    /** A bowl of black stone, three blocks wide, with a fire that never goes out. */
    private void fire(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
        ledge(level, chunk, RuinBlocks.BLACK_BRICK_STAIRS, Half.BOTTOM, true, y, x - 1, z - 1, x + 1, z + 1);
        put(level, chunk, Blocks.NETHERRACK, x, y, z);
        put(level, chunk, Blocks.FIRE, x, y + 1, z);
    }

    /** Two in front, two at the back, and one on each side. */
    private void stones(WorldGenLevel level, BoundingBox chunk) {
        int far = HALVES[0] + 1, aside = 18;
        int[][] places = {{-aside, -far}, {far, 0}, {aside, far}, {-aside, far}, {-far, 0}, {aside, -far}};
        for (int i = 0; i < Lands.values().length; i++) {
            slab(level, chunk, C + places[i][0], D + places[i][1], places[i][0] % far != 0, 13, i, 0);
        }
    }

    /** At the foot of the temple, right beside the stair. */
    private void offerings(WorldGenLevel level, BoundingBox chunk) {
        int x = C + STAIR_WALL + 3, z = D - HALVES[0] - 1;
        loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), BinderLoot.table("chests/altar_temple"), x, 0, z);
        put(level, chunk, Blocks.DECORATED_POT, x - 1, 0, z);
        candles(level, chunk, Blocks.DYED_CANDLE.red(), x + 1, 0, z, 3);
    }

    private void altar(WorldGenLevel level, BoundingBox chunk) {
        ledge(level, chunk, RuinBlocks.PALE_STONE_STAIRS, Half.BOTTOM, false, TOP, C - STEP, D - STEP, C + STEP, D + STEP);
        fill(level, chunk, RuinBlocks.PALE_STONE, C - STEP + 1, TOP, D - STEP + 1, C + STEP - 1, TOP, D + STEP - 1);
        fill(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, C - 2, TOP, D - 2, C + 2, TOP, D + 2);
        for (int side : new int[] {-1, 1}) {
            for (int far = 2; far < STEP; far++) {
                put(level, chunk, RuinBlocks.OLD_RUNE, C + side * far, TOP, D + far);
                put(level, chunk, RuinBlocks.OLD_RUNE, C + side * far, TOP, D - far);
            }
        }
        // One reads it with one's back to the stair.
        AltarBlock.build(world(C, TOP + 1, D), getOrientation().getOpposite(), (pos, state) -> {
            if (chunk.isInside(pos)) {
                level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                if (!state.hasBlockEntity()) {
                    level.getChunk(pos).removeBlockEntity(pos);
                }
            }
        });
    }
}

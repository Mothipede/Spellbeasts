package dev.spellbeasts.binder;

import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.RuinBlocks;
import dev.spellbeasts.shapeshifter.ShapeshifterModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * An open arena of the people who made the runes: a round floor sunk into the land, steps to sit on around it, and a ring of
 * tall white stones whose runes still glow. One goes in through a stone gate and down a stair. On one side the steps have
 * slid down, which is a second way in and out.
 *
 * <p>The floor is flat and empty, because the fight needs all of it.
 */
final class WildArenaPiece extends SitePiece {
    static final int SIZE = 87;
    /** The middle, across and ahead. */
    private static final int C = SIZE / 2;
    private static final int DEPTH = 7;
    /** The floor for the fight. */
    static final double FLOOR = 22;
    /** The wall around it is higher than a jump. */
    private static final int WALL = 3;
    private static final double RIM = 31;
    private static final double YARD = 38;
    /** Half the width of the stair at the front. */
    private static final int STAIR = 3;
    private static final double STONES = 34.5;
    private static final int STONE_COUNT = 12;
    /** Where the steps have slid down, in degrees from ahead to the right. */
    private static final int SLIDE = 62;

    private static final Mix STONE = Mix.of(RuinBlocks.PALE_STONE);
    private static final Mix GROUND = Mix.of(RuinBlocks.SMOOTH_BLACK_STONE);

    WildArenaPiece(BlockPos corner, Direction ahead) {
        super(WildSites.ARENA, corner, SIZE, 14, 24, ahead, 0);
    }

    WildArenaPiece(CompoundTag tag) {
        super(WildSites.ARENA, SIZE, 14, 24, tag);
    }

    @Override
    double fromYard(int x, int z) {
        return out(x, z) - YARD;
    }

    @Override
    Block soil(Block turf) {
        return BookwildBlocks.PAPER_SOIL;
    }

    private static double out(int x, int z) {
        return Math.hypot(x - C, z - C);
    }

    private static boolean isStair(int x, int z) {
        return Math.abs(x - C) <= STAIR && z < C;
    }

    /** From 0 beside the slide to 1 in its middle. */
    private double slide(int x, int z) {
        double angle = Math.toDegrees(Math.atan2(x - C, z - C));
        return Math.clamp((30 - Math.abs(angle - SLIDE) + 10 * (noise(x, z, 5, 3) - 0.5)) / 12, 0, 1);
    }

    @Override
    int rise(int x, int z) {
        double out = out(x, z);
        if (isStair(x, z)) {
            return Math.clamp(C - z - (int) RIM, -DEPTH, 0);
        }
        if (out <= FLOOR + 0.5) {
            return -DEPTH;
        }
        int step = Math.min(0, (int) Math.floor((out - FLOOR - 0.5) / 2) - DEPTH + WALL);
        double slope = Math.clamp((out - RIM) / (RIM - FLOOR) * DEPTH + noise(x, z, 4, 4) - 0.5, -DEPTH, 0);
        double slide = slide(x, z);
        return slide > 0.5 ? (int) Math.round(slope) : step;
    }

    @Override
    protected void build(WorldGenLevel level, BoundingBox chunk) {
        land(level, chunk);
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                if (isHere(chunk, x, z) && out(x, z) <= RIM + 1.5) {
                    column(level, chunk, x, z);
                }
            }
        }
        gate(level, chunk);
        for (int i = 0; i < STONE_COUNT; i++) {
            stone(level, chunk, i);
        }
        trail(level, chunk, Mix.of(BookwildBlocks.PRESSED_PAPER, RuinBlocks.PALE_STONE),
                new Way(2.6, 3, new double[] {C - 3, 0, 0}, new double[] {C, 0, 6}, new double[] {C, 0, C - RIM - 1}));
        settle(level, chunk, ShapeshifterModule.SHAPESHIFTER.entity(), Fighter.WILD_LEVEL, C, -DEPTH, C, shapeshifter -> { });
    }

    private void column(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        double out = out(x, z);
        int top = rise(x, z);
        if (out <= FLOOR + 0.5) {
            // Three deep, because there may be a cave below.
            mix(level, chunk, STONE, x, top - 3, z, x, top - 2, z);
            put(level, chunk, floor(x, z, out), x, top - 1, z);
        } else if (isStair(x, z)) {
            mix(level, chunk, STONE, x, top - 3, z, x, top - 1, z);
            if (top > -DEPTH && top < 0 || top == -DEPTH && C - z == (int) RIM - DEPTH) {
                stair(level, chunk, RuinBlocks.PALE_STONE_STAIRS, BACK, Half.BOTTOM, x, top, z);
            }
        } else if (slide(x, z) <= 0.5) {
            // The wall below the first step shows from the floor.
            mix(level, chunk, STONE, x, Math.min(top - 3, out < FLOOR + 2.5 ? -DEPTH - 3 : 0), z, x, top - 1, z);
        }
    }

    /** Dark, with a circle of runes in white and red. Near the slide bare rock has covered it, where no tree can grow. */
    private Block floor(int x, int z, double out) {
        double slide = slide(x, z);
        if (slide > 0 && out > 21.5 - 6 * slide - 5 * noise(x, z, 4, 5)) {
            return BookwildBlocks.PRESSED_PAPER;
        }
        if (out > 20 && out <= 21 || out > 9.5 && out <= 10.5) {
            return RuinBlocks.PALE_STONE;
        }
        int across = x - C;
        int along = z - C;
        if (out < 9.5 && OldRunes.isCarved(0, Math.floorDiv(across + 1, 2), Math.floorDiv(along + 7, 2))) {
            return RuinBlocks.OLD_RUNE;
        }
        if (out > 10.5 && out <= 20) {
            // Four lines and four runes between the two circles.
            if (across == 0 || along == 0) {
                return RuinBlocks.PALE_STONE;
            }
            int side = (across > 0 ? 1 : 0) + (along > 0 ? 2 : 0);
            if (OldRunes.isCarved(side + 1, Math.abs(across) - 11, Math.abs(along) - 8)) {
                return RuinBlocks.OLD_RUNE;
            }
        }
        return GROUND.main();
    }

    // The stones

    /** Two of them carry a third. */
    private void gate(WorldGenLevel level, BoundingBox chunk) {
        int z = C - (int) RIM - 3;
        for (int side : new int[] {-1, 1}) {
            slab(level, chunk, C + 7 * side, z, true, 14, side < 0 ? 1 : 4, 0);
        }
        mix(level, chunk, STONE, C - 12, 14, z - 1, C + 12, 16, z + 1);
        for (int x : new int[] {C - 12, C + 12}) {
            fill(level, chunk, Blocks.AIR, x, 16, z - 1, x, 16, z + 1);
        }
    }

    private void stone(WorldGenLevel level, BoundingBox chunk, int i) {
        double angle = Math.toRadians(15 + 30 * i);
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        // The gate stands in the place of two.
        if (cos < -0.9) {
            return;
        }
        int x = (int) Math.round(C + STONES * sin);
        int z = (int) Math.round(C + STONES * cos);
        boolean isAcross = Math.abs(cos) > Math.abs(sin);
        int tall = 15 + i * 5 % 7;
        boolean isBroken = i == 2 || i == 9;
        slab(level, chunk, x, z, isAcross, isBroken ? 5 : tall, i, isBroken ? 0.9 : (i % 2 == 0 ? 0.5 : -0.5));
        if (isBroken) {
            // What broke off lies behind it.
            int dirX = isAcross ? 0 : sin > 0 ? 1 : -1;
            int dirZ = isAcross ? cos > 0 ? 1 : -1 : 0;
            for (int along = 3; along <= 8; along++) {
                for (int side = -3; side <= 3; side++) {
                    int atX = x + dirX * along + (isAcross ? side : 0);
                    int atZ = z + dirZ * along + (isAcross ? 0 : side);
                    if (isHere(chunk, atX, atZ) && atX >= 0 && atZ >= 0 && atX < SIZE && atZ < SIZE) {
                        int y = top(atX, atZ);
                        mix(level, chunk, STONE, atX, y - 1, atZ, atX, y + (along == 8 && side > 0 ? 0 : 1), atZ);
                    }
                }
            }
        }
    }

    /**
     * One upright stone, 7 wide and 3 thick, with a glowing rune on both sides.
     *
     * @param isAcross whether its broad side is along x
     * @param slant    how much its top falls for each block to the right
     */
    private void slab(WorldGenLevel level, BoundingBox chunk, int x, int z, boolean isAcross, int tall, int rune, double slant) {
        for (int side = -3; side <= 3; side++) {
            for (int deep = -1; deep <= 1; deep++) {
                int atX = isAcross ? x + side : x + deep;
                int atZ = isAcross ? z + deep : z + side;
                if (!isHere(chunk, atX, atZ)) {
                    continue;
                }
                int top = (int) Math.round(tall - 1 - slant * (side + 3));
                mix(level, chunk, STONE, atX, -4, atZ, atX, top, atZ);
                for (int y = 4; y <= top && deep != 0; y++) {
                    if (tall > 9 && OldRunes.isCarved(rune, side, y - 4)) {
                        put(level, chunk, RuinBlocks.OLD_RUNE, atX, y, atZ);
                    }
                }
            }
        }
    }
}

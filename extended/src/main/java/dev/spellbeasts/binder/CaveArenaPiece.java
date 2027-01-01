package dev.spellbeasts.binder;

import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.CaveBlocks;
import dev.spellbeasts.bookwild.CaveFeature;
import dev.spellbeasts.bookwild.HangingBlock;
import dev.spellbeasts.bookwild.RuinBlocks;
import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.shapeshifter.ShapeshifterModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The same arena as in the open, but in a wide cavern: a round floor, steps around it and a ring of stones. It is no room that one
 * enters by a door. The ground of the cave goes on around it and up to the passage, and its light shows from far away. Two
 * stairs lead down to the floor, and the gate looks at the passage.
 *
 * <p>The caves are dug first. This takes the place of the last and deepest hall, and height 0 is about its floor.
 */
final class CaveArenaPiece extends RuneArena {
    static final int SIZE = 89;
    /** Height 0 never lies deeper in the world than this, or there would be no rock left below the floor. */
    static final int LOWEST = 11;
    /** The middle, across and ahead. */
    private static final int C = SIZE / 2;
    private static final int DEPTH = 5;
    private static final int BELOW = 10;
    private static final int ABOVE = 28;
    /** From here on it is cave again. */
    private static final double RIM = 26.5;
    /** Where the rock begins. */
    private static final double EDGE = 42;
    /** Half the width of the stairs, and how far from the middle they reach the ground above. */
    private static final int STAIR = 3;
    private static final int STAIR_TOP = 28;
    private static final double STONES = 30;
    private static final int STONE_COUNT = 10;

    CaveArenaPiece(BlockPos corner, Direction ahead) {
        super(WildSites.CAVE_ARENA, corner, SIZE, BELOW, ABOVE, ahead);
    }

    CaveArenaPiece(CompoundTag tag) {
        super(WildSites.CAVE_ARENA, SIZE, BELOW, ABOVE, tag);
    }

    /** At the top of the stair in front. */
    BlockPos front() {
        return world(C, 0, C - STAIR_TOP - 1);
    }

    @Override
    double fromYard(int x, int z) {
        return out(x, z) - EDGE;
    }

    private static double out(int x, int z) {
        return Math.hypot(x - C, z - C);
    }

    private static boolean isStair(int x, int z) {
        return Math.abs(x - C) <= STAIR && Math.abs(z - C) <= STAIR_TOP;
    }

    /** How high the cave is so far from the middle. */
    static double roof(double out) {
        return 5 + 19 * Math.sqrt(Math.max(0, 1 - out * out / (EDGE * EDGE)));
    }

    /** The first free block. Towards the edge it meets the floors of the passages. */
    private int floor(WorldGenLevel level, int x, int z) {
        double out = out(x, z);
        if (out <= FLOOR + 0.5) {
            return -DEPTH;
        }
        if (isStair(x, z)) {
            return Math.clamp(Math.abs(z - C) - STAIR_TOP, -DEPTH, 0);
        }
        if (out < RIM) {
            return -DEPTH + WALL + (int) ((out - FLOOR - 0.5) / 2);
        }
        BlockPos here = world(x, 0, z), middle = world(C, 0, C);
        CaveFeature.Cave cave = CaveFeature.at(level.getSeed(), CaveFeature.Land.of(level.getLevel()), middle.getX(), middle.getZ());
        if (cave == null) {
            return 0;
        }
        double passage = Math.max(cave.floor(here.getX(), here.getZ()), 9) - here.getY();
        double part = Math.clamp((out - STONES) / (EDGE - STONES - 1), 0, 1);
        return Mth.floor(passage * part + 0.8 * part * noise(x, z, 5, 2));
    }

    @Override
    protected void build(WorldGenLevel level, BoundingBox chunk) {
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                if (isHere(chunk, x, z) && out(x, z) <= EDGE - 3 * noise(x, z, 6, 6)) {
                    column(level, chunk, x, z);
                }
            }
        }
        gate(level, chunk);
        for (int i = 0; i < STONE_COUNT; i++) {
            stone(level, chunk, i);
        }
        settle(level, chunk, ShapeshifterModule.SHAPESHIFTER.entity(), Fighter.WILD_LEVEL, C, -DEPTH, C, shapeshifter -> shapeshifter.setLands(Lands.CAVES));
    }

    private void column(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        double out = out(x, z);
        int floor = floor(level, x, z);
        int roof = Math.max(floor + 4, (int) (roof(out) - 3 * noise(x, z, 5, 4)));
        for (int y = floor; y < roof; y++) {
            put(level, chunk, Blocks.AIR, x, y, z);
        }
        if (out < RIM || isStair(x, z)) {
            arena(level, chunk, x, z, out, floor);
        } else {
            cave(level, chunk, x, z, out, floor);
        }
        if ((x - C) % 6 == 0 && (z - C) % 6 == 0) {
            put(level, chunk, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), x, out < RIM ? 3 : Math.min(floor + 6, roof - 1), z);
        }
        vines(level, chunk, x, z, out, roof);
    }

    private void arena(WorldGenLevel level, BoundingBox chunk, int x, int z, double out, int floor) {
        // There may be a pool below.
        mix(level, chunk, STONE, x, -DEPTH - 3, z, x, floor - 1, z);
        if (out <= FLOOR + 0.5) {
            put(level, chunk, pattern(x - C, z - C), x, floor - 1, z);
        } else if (isStair(x, z) && floor < 0) {
            stair(level, chunk, RuinBlocks.PALE_STONE_STAIRS, z < C ? BACK : AHEAD, Half.BOTTOM, x, floor, z);
        }
    }

    /** What grows here is what grows in the other caves, but nothing that hurts. */
    private void cave(WorldGenLevel level, BoundingBox chunk, int x, int z, double out, int floor) {
        boolean isWay = Math.abs(x - C) <= STAIR;
        boolean isMoss = !isWay && noise(x, z, 6, 5) > 0.42;
        for (int y = floor - 4; y < floor; y++) {
            put(level, chunk, isMoss && y == floor - 1 ? BookwildBlocks.CRIMSON_MOSS : BookwildBlocks.PRESSED_PAPER, x, y, z);
        }
        int roll = chance(x, 1, z, 100);
        if (isMoss && roll < 22) {
            put(level, chunk, roll < 16 ? BookwildBlocks.CRIMSON_GRASS : roll < 20 ? BookwildBlocks.CRIMSON_FERN : BookwildBlocks.INKCAP, x, floor, z);
        } else if (!isMoss && !isWay && roll < 5 && out > STONES + 3) {
            candles(level, chunk, Blocks.DYED_CANDLE.red(), x, floor, z, 2 + roll % 3);
        }
    }

    /** Strings with glowing buds, over the steps and not over the fight. */
    private void vines(WorldGenLevel level, BoundingBox chunk, int x, int z, double out, int roof) {
        if (isFree(level, chunk, x, roof, z)) {
            // The hall that was here was even higher.
            return;
        }
        if (out > FLOOR + 1 && out < EDGE - 4 && noise(x, z, 5, 8) > 0.5 && chance(x, 2, z, 7) == 0) {
            int length = 2 + chance(x, 3, z, 6);
            for (int down = 1; down <= length; down++) {
                put(level, chunk, CaveBlocks.CRIMSON_VINE.defaultBlockState().setValue(HangingBlock.TIP, down == length), x, roof - down, z);
            }
        }
    }

    // The stones

    /** Two of them carry a third, over the stair in front. */
    private void gate(WorldGenLevel level, BoundingBox chunk) {
        int z = C - STAIR_TOP - 2;
        for (int side : new int[] {-1, 1}) {
            slab(level, chunk, C + 7 * side, z, true, 12, side < 0 ? 1 : 4, 0);
        }
        mix(level, chunk, STONE, C - 11, 12, z - 1, C + 11, 13, z + 1);
    }

    private void stone(WorldGenLevel level, BoundingBox chunk, int i) {
        // Five on each side, between the stairs.
        double angle = Math.toRadians((i < STONE_COUNT / 2 ? 38 : 218) + 26 * (i % (STONE_COUNT / 2)));
        int x = (int) Math.round(C + STONES * Math.sin(angle));
        int z = (int) Math.round(C + STONES * Math.cos(angle));
        slab(level, chunk, x, z, Math.abs(Math.cos(angle)) > Math.abs(Math.sin(angle)), i == 3 ? 5 : 11 + i * 5 % 3, i, i == 3 ? 0.9 : i % 2 == 0 ? 0.4 : -0.4);
    }
}

package dev.spellbeasts.colosseum;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Oceans, rivers and wetlands: a sunken temple in a lagoon with corals, and mangroves on the mud around it. The
 * lagoon flows over the edge and its falls end in the void. Water stays as it is placed here, see {@code ServerLevelMixin}.
 */
final class WaterIsland {
    private static final double HILLS = 0.9;
    /** The surface of the lagoon, just below the shore. */
    private static final int SURFACE = -1;
    private static final int SLOPE = 3;
    private static final int FALLING = 8;

    static void build(IslandShape island) {
        island.rock(HILLS, 15, (x, down, z, inland) -> {
            if (down <= 2) {
                return island.noise(x, 0, z, 4, 6) > 0.25 ? Blocks.MUD : inland < 4 ? Blocks.SAND : Blocks.MOSS_BLOCK;
            }
            double layer = down + 2 * island.noise(x, 0, z, 5, 7);
            return layer < 5 ? Blocks.CLAY : layer < 11 ? Blocks.PRISMARINE : Blocks.DARK_PRISMARINE;
        });
        lagoon(island);
        temple(island);
        mangrove(island, -11, 7, 9);
        mangrove(island, -5, 13, 7);
        mangrove(island, 13, 6, 8);
        plants(island);
    }

    /** How deep the lagoon is here, or 0 on land. An arm of it reaches the edge, where it falls down. */
    private static double depth(IslandShape island, int x, int z) {
        double pool = 1 - Math.sqrt(sq((x - 1) / 10.5) + sq((z + 3) / 8.5)) + 0.18 * island.noise(x, 0, z, 4, 8);
        double arm = z < -3 && island.inland(x, z) >= 0 ? 0.5 - Math.abs(x - 4 - 0.8 * Math.sin(z * 0.5)) / 6 : 0;
        return Math.max(0, Math.max(pool * 6, arm * 5));
    }

    private static double sq(double number) {
        return number * number;
    }

    private static void lagoon(IslandShape island) {
        Block[] corals = {Blocks.TUBE_CORAL_BLOCK, Blocks.BRAIN_CORAL_BLOCK, Blocks.BUBBLE_CORAL_BLOCK, Blocks.HORN_CORAL_BLOCK, Blocks.FIRE_CORAL_BLOCK};
        for (int x = -22; x <= 22; x++) {
            for (int z = -22; z <= 22; z++) {
                double depth = depth(island, x, z);
                if (depth <= 0.4 || island.inland(x, z) < 0) {
                    continue;
                }
                int bottom = SURFACE - 1 - (int) depth;
                for (int y = bottom; y <= 4; y++) {
                    island.remove(x, y, z);
                }
                boolean isLight = island.chance(x, 0, z, 9) < 0.09;
                island.set(x, bottom, z, isLight ? Blocks.SEA_LANTERN : Blocks.SAND);
                island.set(x, bottom - 1, z, Blocks.PRISMARINE);
                double reef = island.noise(x, 0, z, 3, 10);
                if (depth > 1.5 && reef > 0.25) {
                    // Some reefs reach out of the lagoon.
                    int high = 1 + (int) (reef * 6 * island.chance(x, 1, z, 9));
                    Block coral = corals[Math.floorMod((int) Math.floor(2.4 * island.noise(x, 5, z, 5, 11) + 2.5), corals.length)];
                    for (int y = 1; y <= high; y++) {
                        island.set(x, bottom + y, z, coral);
                    }
                }
                for (int y = bottom + 1; y < SURFACE; y++) {
                    island.setIfFree(x, y, z, water(0));
                }
                island.setIfFree(x, SURFACE, z, water(z < -8 ? slope(island, x, z) : 0));
                if (z < -8 && island.inland(x, z - 1) < 0) {
                    falls(island, x, z - 1);
                }
            }
        }
    }

    /** @param level 0 is still and full, 1 to 7 are lower and lower, and {@link #FALLING} falls */
    private static BlockState water(int level) {
        return Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, level);
    }

    /** The surface sinks a little in the last blocks before the edge, which makes it flow that way. */
    private static int slope(IslandShape island, int x, int z) {
        int steps = 1;
        while (steps <= SLOPE && island.inland(x, z - steps) >= 0) {
            steps++;
        }
        return SLOPE + 1 - steps;
    }

    /** Down from the end of the arm in strands of different lengths, thinner and thinner. */
    private static void falls(IslandShape island, int x, int z) {
        int length = 16 + (int) (14 * island.chance(x, 0, 0, 12));
        for (int down = 0; down < length; down++) {
            island.set(x, SURFACE - down, z, water(FALLING));
            if (down > 0 && down < length / 2) {
                island.setIfFree(x, SURFACE - down, z - 1, water(FALLING));
            }
        }
    }

    /** Rows of columns out of the lagoon, a few of them broken, and a piece of the roof they carried. */
    private static void temple(IslandShape island) {
        int[] heights = {14, 14, 9, 14, 6, 14, 14, 4};
        for (int i = 0; i < 8; i++) {
            int x = -5 + i / 2 * 4, z = i % 2 == 0 ? -7 : 1;
            for (int dx = 0; dx < 2; dx++) {
                for (int dz = 0; dz < 2; dz++) {
                    for (int y = -7; y < heights[i] - (heights[i] < 14 ? dx + dz : 0); y++) {
                        island.set(x + dx, y, z + dz, y == 6 || y == 0 ? Blocks.DARK_PRISMARINE : Blocks.PRISMARINE_BRICKS);
                    }
                }
            }
        }
        for (int x = -6; x <= 8; x++) {
            for (int z = -8; z <= 3; z++) {
                // What is left of the roof lies on the columns that still stand.
                if (x + 0.7 * z < 0.5 + 2 * island.noise(x, 0, z, 3, 14) && !(x > -4 && x < 0 && z > -5 && z < 0)) {
                    island.set(x, 14, z, x == -6 || z == -8 || z == 3 ? Blocks.DARK_PRISMARINE : Blocks.PRISMARINE_BRICKS);
                    if (x > -6 && z > -8 && z < 3 && x + 0.7 * z < -2) {
                        island.set(x, 15, z, Blocks.PRISMARINE);
                    }
                }
            }
        }
    }

    /** On stilts, as they grow in the swamp. */
    private static void mangrove(IslandShape island, int x, int z, int height) {
        int foot = island.top(x, z, HILLS);
        Vec3 crown = new Vec3(x + 1.5, foot + height, z - 1);
        island.log(Blocks.MANGROVE_LOG, new Vec3(x, foot + 3, z), crown, 0.6);
        for (int i = 0; i < 6; i++) {
            double angle = i * Math.PI / 3;
            Vec3 end = new Vec3(x + Math.cos(angle) * 3, foot - 2, z + Math.sin(angle) * 3);
            Vec3 way = end.subtract(x, foot + 4, z);
            for (int step = 0; step <= 14; step++) {
                Vec3 at = new Vec3(x, foot + 4, z).add(way.scale(step / 14.0));
                island.setIfFree((int) Math.round(at.x), (int) Math.round(at.y), (int) Math.round(at.z), Blocks.MANGROVE_ROOTS.defaultBlockState());
            }
        }
        island.leaves(Blocks.MANGROVE_LEAVES, crown, 4, 2.2);
        island.leaves(Blocks.MANGROVE_LEAVES, crown.add(-2.5, -1.5, 2), 2.8, 1.6);
        island.leaves(Blocks.MANGROVE_LEAVES, crown.add(2, 1.5, 1), 2.4, 1.6);
    }

    private static void plants(IslandShape island) {
        island.eachGround(HILLS, (x, top, z, ground) -> {
            if (ground.is(Blocks.MOSS_BLOCK) && island.chance(x, 0, z, 15) < 0.4) {
                island.setIfFree(x, top, z, (island.chance(x, 1, z, 15) < 0.2 ? Blocks.BLUE_ORCHID : Blocks.SHORT_GRASS).defaultBlockState());
            }
        });
        // A trunk that the current left on the shore.
        BlockState trunk = Blocks.STRIPPED_MANGROVE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int x = 3; x < 9; x++) {
            island.set(x, island.top(x, 10, HILLS), 10, trunk);
        }
    }

    private WaterIsland() {
    }
}

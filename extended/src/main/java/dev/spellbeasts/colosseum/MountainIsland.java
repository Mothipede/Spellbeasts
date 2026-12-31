package dev.spellbeasts.colosseum;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Mountains and cold lands: one sharp peak with its ridges under snow, ice in its gullies, and dark spruces at its foot. */
final class MountainIsland {
    private static final double HILLS = 1.8;

    static void build(IslandShape island) {
        island.rock(HILLS, 20, (x, down, z, inland) -> {
            if (down == 1) {
                return island.noise(x, 0, z, 5, 6) > 0 ? Blocks.SNOW_BLOCK : Blocks.GRASS_BLOCK;
            }
            return down == 2 ? Blocks.DIRT : rock(island, x, -down, z);
        });
        for (int x = -20; x <= 20; x++) {
            for (int z = -20; z <= 20; z++) {
                if (island.inland(x, z) > 1.5) {
                    column(island, x, z);
                }
            }
        }
        int[][] spruces = {{12, 6, 9}, {8, 11, 11}, {14, 0, 7}, {1, 14, 8}, {12, -8, 8}, {-8, 13, 7}, {5, 15, 6}};
        for (int[] spruce : spruces) {
            spruce(island, spruce[0], spruce[1], spruce[2]);
        }
        island.eachGround(HILLS, (x, top, z, ground) -> {
            if (ground.is(Blocks.GRASS_BLOCK) && island.chance(x, 0, z, 9) < 0.35) {
                island.setIfFree(x, top, z, (island.chance(x, 1, z, 9) < 0.5 ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState());
            }
        });
    }

    /** How high the mountain is here: a main peak, a lower one beside it, and ridges that run down from both. */
    private static double height(IslandShape island, double x, double z) {
        double main = peak(x + 3, z + 3, 34, 15, 0.4), side = peak(x - 6, z + 8, 19, 10, 1.7), front = peak(x + 9, z - 7, 15, 9, 2.9);
        double high = Math.max(main, Math.max(side, front));
        return high <= 0 ? 0 : high + 2.2 * island.noise(x, 0, z, 3, 7);
    }

    private static double peak(double x, double z, double height, double wide, double turn) {
        double ridges = 1 + 0.28 * Math.cos(5 * Math.atan2(z, x) + turn);
        double part = 1 - Math.sqrt(x * x + z * z) / (wide * ridges);
        return part <= 0 ? 0 : height * Math.pow(part, 1.25);
    }

    private static void column(IslandShape island, int x, int z) {
        int foot = island.top(x, z, HILLS), high = (int) Math.round(height(island, x, z));
        if (high < 1) {
            return;
        }
        double steep = Math.max(Math.abs(height(island, x + 1, z) - height(island, x - 1, z)), Math.abs(height(island, x, z + 1) - height(island, x, z - 1))) / 2;
        // Snow lies where it is high or flat enough. Ice hangs in the steep gullies.
        double snow = high - 9 + 5 * island.noise(x, 0, z, 4, 8) - 1.1 * steep;
        for (int y = 0; y < high; y++) {
            int below = high - 1 - y;
            Block block = rock(island, x, foot + y, z);
            if (steep > 2.6 && high > 9 && below < 5 && island.noise(x, 0, z, 3, 10) > 0.45) {
                block = Blocks.PACKED_ICE;
            } else if (snow > 0 && below < 1 + Math.min(6, snow / 2)) {
                block = Blocks.SNOW_BLOCK;
            }
            island.set(x, foot + y, z, block);
        }
    }

    /** Slanted layers, so that the mountain looks pushed up. */
    private static Block rock(IslandShape island, int x, int y, int z) {
        double layer = y + 0.6 * x - 0.3 * z + 2.5 * island.noise(x, y, z, 6, 11);
        return switch (Math.floorMod((int) Math.floor(layer / 2), 7)) {
            case 0 -> Blocks.ANDESITE;
            case 3 -> Blocks.CALCITE;
            case 4 -> Blocks.TUFF;
            default -> Blocks.STONE;
        };
    }

    private static void spruce(IslandShape island, int x, int z, int height) {
        if (island.at(x, island.top(x, z, HILLS) + 1, z) != null) {
            return;
        }
        int foot = island.top(x, z, HILLS);
        island.log(Blocks.SPRUCE_LOG, new Vec3(x + 0.5, foot - 1, z + 0.5), new Vec3(x + 0.5, foot + height, z + 0.5), 0.5);
        for (int y = 2; y <= height + 2; y++) {
            double wide = (height + 2.5 - y) * 0.36 + (y % 2 == 0 ? 0.7 : 0);
            island.leaves(Blocks.SPRUCE_LEAVES, new Vec3(x + 0.5, foot + y, z + 0.5), wide, 0.6);
            if (y > height) {
                island.setIfFree(x, foot + y, z, Blocks.SNOW_BLOCK.defaultBlockState());
            }
        }
    }

    private MountainIsland() {
    }
}

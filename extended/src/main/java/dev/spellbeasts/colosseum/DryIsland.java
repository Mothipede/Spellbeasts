package dev.spellbeasts.colosseum;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Deserts and badlands: striped towers of rock and a natural arch, with dunes and cacti before them. */
final class DryIsland {
    private static final double HILLS = 2.4;

    static void build(IslandShape island) {
        island.rock(HILLS, 17, (x, down, z, inland) -> {
            if (down <= 2) {
                return isDesert(island, x, z) ? Blocks.SAND : Blocks.RED_SAND;
            }
            return down < 5 && isDesert(island, x, z) ? Blocks.SANDSTONE : stripe(island, x, island.top(x, z, HILLS) - down, z);
        });
        // Highest at the back, as one sees it from the arena.
        tower(island, 9, 5, 5.2, 24);
        tower(island, 1, 11, 4.4, 17);
        tower(island, 13, -3, 3.4, 13);
        arch(island);
        for (int[] cactus : new int[][] {{-10, -4}, {-4, -11}, {-12, 2}, {1, -13}, {-6, -5}}) {
            cactus(island, cactus[0], cactus[1]);
        }
        plants(island);
    }

    private static boolean isDesert(IslandShape island, int x, int z) {
        return -x - z > 4 + 4 * island.noise(x, 0, z, 5, 6);
    }

    /** The layers of the badlands, which run level through the ground and the towers and are only a little wavy. */
    private static Block stripe(IslandShape island, int x, int y, int z) {
        int layer = Math.floorMod((int) Math.round(y + 1.3 * island.noise(x, 0, z, 9, 7)), 13);
        return switch (layer) {
            case 0, 7 -> Blocks.DYED_TERRACOTTA.white();
            case 2, 3 -> Blocks.TERRACOTTA;
            case 5 -> Blocks.DYED_TERRACOTTA.yellow();
            case 9 -> Blocks.DYED_TERRACOTTA.red();
            case 11 -> Blocks.DYED_TERRACOTTA.brown();
            default -> Blocks.DYED_TERRACOTTA.orange();
        };
    }

    /** Steep, with grooves from the rain, wider at its foot and flat on top. */
    private static void tower(IslandShape island, int x, int z, double wide, int height) {
        int foot = island.top(x, z, HILLS), reach = (int) wide + 4;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double far = Math.sqrt(dx * dx + dz * dz) + 1.5 * island.noise(x + dx, 0, z + dz, 2.6, 8);
                for (int y = -3; y < height; y++) {
                    double ledge = y > height * 0.55 ? 0.85 : y > height * 0.3 ? 1 : 1.2 + 0.5 * (1 - y / (height * 0.3));
                    if (far < wide * ledge) {
                        island.set(x + dx, foot + y, z + dz, stripe(island, x + dx, foot + y, z + dz));
                    }
                }
            }
        }
    }

    /** From the lower tower to the edge, a bridge that the wind has cut out. */
    private static void arch(IslandShape island) {
        for (int step = 0; step <= 60; step++) {
            double part = step / 60.0, up = Math.sin(part * Math.PI);
            double x = -14 + 14 * part, z = 4 + 6 * part, y = -2 + 14 * Math.pow(up, 0.6), thick = 2.5 - 0.8 * up;
            for (int dx = -3; dx <= 3; dx++) {
                for (int dy = -3; dy <= 3; dy++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        if (dx * dx + dy * dy + dz * dz < thick * thick) {
                            int px = (int) Math.round(x) + dx, py = (int) Math.round(y) + dy, pz = (int) Math.round(z) + dz;
                            if (island.inland(px, pz) > 0) {
                                island.set(px, py, pz, stripe(island, px, py, pz));
                            }
                        }
                    }
                }
            }
        }
    }

    private static void cactus(IslandShape island, int x, int z) {
        int top = island.top(x, z, HILLS), height = 2 + (int) (2 * island.chance(x, 0, z, 9));
        for (int y = 0; y < height; y++) {
            island.set(x, top + y, z, Blocks.CACTUS);
        }
        if (height == 3) {
            island.set(x, top + height, z, Blocks.CACTUS_FLOWER);
        }
    }

    private static void plants(IslandShape island) {
        island.eachGround(HILLS, (x, top, z, ground) -> {
            double chance = island.chance(x, 0, z, 10);
            boolean isSand = ground.is(Blocks.SAND) || ground.is(Blocks.RED_SAND);
            // Nothing right beside a cactus.
            if (isSand && chance < 0.13 && !isBesideCactus(island, x, top, z)) {
                island.setIfFree(x, top, z, (chance < 0.05 ? Blocks.DEAD_BUSH : Blocks.SHORT_DRY_GRASS).defaultBlockState());
            }
        });
    }

    private static boolean isBesideCactus(IslandShape island, int x, int top, int z) {
        for (int[] side : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            for (int up = -1; up <= 1; up++) {
                BlockState beside = island.at(x + side[0], top + up, z + side[1]);
                if (beside != null && beside.is(Blocks.CACTUS)) {
                    return true;
                }
            }
        }
        return false;
    }

    private DryIsland() {
    }
}

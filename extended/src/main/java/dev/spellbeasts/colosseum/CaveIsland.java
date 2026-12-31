package dev.spellbeasts.colosseum;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The caves: a hollow rock, broken open towards the arena, with great crystals, glowing vines and stone teeth inside. */
final class CaveIsland {
    private static final double HILLS = 1.6;
    /** The middle of the hollow above the ground, and how wide it and the rock around it are. */
    private static final double MIDDLE = 3, HOLLOW = 13, SHELL = 17;
    /** Towards the arena, which lies in the south-west. */
    private static final double OPEN_X = -0.81, OPEN_Z = 0.59;

    static void build(IslandShape island) {
        island.rock(HILLS, 17, (x, down, z, inland) -> {
            if (down == 1) {
                double patch = island.noise(x, 0, z, 5, 6);
                return patch > 0.25 ? Blocks.MOSS_BLOCK : patch < -0.4 ? Blocks.SCULK : Blocks.DEEPSLATE;
            }
            return rock(island, x, -down, z);
        });
        shell(island);
        crystal(island, new Vec3(5, -1, -4), new Vec3(-1, 12, 0), 2.3, true);
        crystal(island, new Vec3(6, -1, -2), new Vec3(-5, 7, -5), 1.6, false);
        crystal(island, new Vec3(3, -1, -6), new Vec3(5, 10, -9), 1.5, false);
        crystal(island, new Vec3(1, -1, 7), new Vec3(-3, 7, 9), 1.4, false);
        crystal(island, new Vec3(-7, -1, -8), new Vec3(-10, 5, -9), 1.2, true);
        crystal(island, new Vec3(9, 14, 5), new Vec3(3, 7, 3), 1.4, true);
        for (int[] tooth : new int[][] {{-8, 2, 5}, {-3, 11, 6}, {-11, -3, 4}, {9, 4, 8}, {-2, -11, 6}}) {
            tooth(island, tooth[0], island.top(tooth[0], tooth[1], HILLS), tooth[1], tooth[2], 1);
        }
        ceiling(island);
        island.eachGround(HILLS, (x, top, z, ground) -> {
            double chance = island.chance(x, 0, z, 9);
            if (ground.is(Blocks.MOSS_BLOCK) && chance < 0.45) {
                island.setIfFree(x, top, z, (chance < 0.08 ? Blocks.FLOWERING_AZALEA : chance < 0.22 ? Blocks.MOSS_CARPET : Blocks.SHORT_GRASS).defaultBlockState());
            }
        });
    }

    private static Block rock(IslandShape island, int x, int y, int z) {
        double kind = island.noise(x, y, z, 5, 7);
        double height = y + 3 * island.noise(x, 0, z, 6, 8);
        if (kind > 0.55) {
            return height > 4 ? Blocks.DRIPSTONE_BLOCK : Blocks.SMOOTH_BASALT;
        }
        return height > 9 ? Blocks.STONE : height > 2 ? Blocks.TUFF : Blocks.DEEPSLATE;
    }

    /** The walls and the roof. Between the rock and the hollow lies a thin layer of calcite and amethyst, as in a geode. */
    private static void shell(IslandShape island) {
        for (int x = -20; x <= 20; x++) {
            for (int z = -20; z <= 20; z++) {
                int foot = island.top(x, z, HILLS);
                for (int y = Math.min(foot, -1) - 1; y <= 22; y++) {
                    double up = (y - MIDDLE) * (y > MIDDLE ? 1.05 : 0.8);
                    double far = Math.sqrt(x * x + z * z + up * up) + 1.6 * island.noise(x, y, z, 4, 10) + 0.6 * island.noise(x, y, z, 2, 11);
                    // The break is ragged, and higher in the middle than at its sides.
                    double out = x * OPEN_X + z * OPEN_Z + 0.35 * Math.max(0, y - 9) + 2.5 * island.noise(x, y, z, 3.5, 12);
                    if (far > SHELL || far < HOLLOW || out > 3 || y < foot) {
                        continue;
                    }
                    double inside = far - HOLLOW;
                    double lining = island.noise(x, y, z, 5, 13);
                    Block block = inside < 1 && lining > -0.15 ? Blocks.AMETHYST_BLOCK : inside < 1.8 && lining > -0.3 ? Blocks.CALCITE : rock(island, x, y, z);
                    island.set(x, y, z, block);
                }
            }
        }
    }

    /** Six-sided, with a point. Its core glows. */
    private static void crystal(IslandShape island, Vec3 from, Vec3 to, double thick, boolean isPale) {
        Vec3 way = to.subtract(from);
        double length = way.length();
        Vec3 along = way.normalize();
        int reach = (int) Math.ceil(thick) + 1;
        for (int x = (int) Math.floor(Math.min(from.x, to.x)) - reach; x <= Math.max(from.x, to.x) + reach; x++) {
            for (int y = (int) Math.floor(Math.min(from.y, to.y)) - reach; y <= Math.max(from.y, to.y) + reach; y++) {
                for (int z = (int) Math.floor(Math.min(from.z, to.z)) - reach; z <= Math.max(from.z, to.z) + reach; z++) {
                    Vec3 at = new Vec3(x, y, z).subtract(from);
                    double part = at.dot(along);
                    double wide = Math.min(1, (length - part) / (2.2 * thick)) * thick;
                    double far = at.subtract(along.scale(part)).length();
                    if (part < 0 || part > length || far > wide) {
                        continue;
                    }
                    Block outside = isPale ? Blocks.STAINED_GLASS.magenta() : Blocks.STAINED_GLASS.purple();
                    island.set(x, y, z, far < 0.75 ? Blocks.PEARLESCENT_FROGLIGHT : island.chance(x, y, z, 14) < 0.45 ? Blocks.AMETHYST_BLOCK : outside);
                }
            }
        }
    }

    /** A cone of dripstone. @param way 1 if it stands and -1 if it hangs */
    private static void tooth(IslandShape island, int x, int y, int z, int height, int way) {
        for (int step = -1; step < height; step++) {
            double wide = 1.7 * (1 - (double) step / height);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx * dx + dz * dz <= wide * wide) {
                        island.setIfFree(x + dx, y + step * way, z + dz, Blocks.DRIPSTONE_BLOCK.defaultBlockState());
                    }
                }
            }
        }
    }

    /** Glowing vines and teeth that hang from the roof. */
    private static void ceiling(IslandShape island) {
        for (int x = -14; x <= 14; x++) {
            for (int z = -14; z <= 14; z++) {
                int y = 5;
                while (y < 20 && island.at(x, y, z) == null) {
                    y++;
                }
                if (y == 20 || y < 8) {
                    continue;
                }
                double chance = island.chance(x, 0, z, 15);
                if (chance > 0.975) {
                    tooth(island, x, y - 1, z, 5, -1);
                } else if (chance < 0.09) {
                    int length = 2 + (int) (6 * island.chance(x, 1, z, 15));
                    for (int down = 1; down <= length && island.at(x, y - down, z) == null; down++) {
                        boolean isTip = down == length || island.at(x, y - down - 1, z) != null;
                        BlockState vine = (isTip ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState();
                        island.set(x, y - down, z, vine.setValue(CaveVines.BERRIES, island.chance(x, down, z, 16) < 0.6));
                    }
                }
            }
        }
        // Small crystals on the ground around the great ones.
        BlockState bud = Blocks.AMETHYST_CLUSTER.defaultBlockState();
        island.eachGround(HILLS, (x, top, z, ground) -> {
            if (ground.is(Blocks.DEEPSLATE) && island.chance(x, 2, z, 15) < 0.1) {
                island.setIfFree(x, top, z, bud.setValue(AmethystClusterBlock.FACING, Direction.UP));
            }
        });
    }

    private CaveIsland() {
    }
}

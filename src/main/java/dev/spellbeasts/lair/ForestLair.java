package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * The stump of a tree that was bigger than any that grows now. Two of its roots make a gate. Inside it is hollow and open to the
 * sky, with a hole in its floor; the way down begins behind it and winds round to a hall among the roots. The light falls through the
 * stump into a pool.
 */
final class ForestLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_forest", Piece::new);

    ForestLair() {
        super("forest", BeastGroup.FOREST);
    }

    @Override
    protected OptionalInt height(Site site) {
        return site.level(-14, -12, 14, 32, 7);
    }

    @Override
    protected int tries() {
        return 6;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        String path = biome.unwrapKey().map(key -> key.identifier().getPath()).orElse("");
        return List.of(new Piece(door, ahead, WOODS.containsKey(path) ? path : "forest"));
    }

    /** @param carpet and {@code moss} go with it, and {@code leaves} for the few twigs that still live */
    // Leaf litter in the pale garden: pale moss carpet climbs its neighbours, which differs at chunk borders.
    private record Wood(Block log, Block stripped, Block leaves, Block slab, Block fence, Block moss, Block carpet) {
    }

    private static final Wood OAK = new Wood(Blocks.OAK_LOG, Blocks.STRIPPED_OAK_LOG, Blocks.OAK_LEAVES, Blocks.OAK_SLAB, Blocks.OAK_FENCE,
            Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET);
    private static final Wood BIRCH = new Wood(Blocks.BIRCH_LOG, Blocks.STRIPPED_BIRCH_LOG, Blocks.BIRCH_LEAVES, Blocks.BIRCH_SLAB, Blocks.BIRCH_FENCE,
            Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET);
    /** By biome. Everywhere else it is oak. */
    private static final Map<String, Wood> WOODS = Map.of(
            "forest", OAK,
            "birch_forest", BIRCH,
            "old_growth_birch_forest", BIRCH,
            "dark_forest", new Wood(Blocks.DARK_OAK_LOG, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_LEAVES, Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_FENCE,
                    Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET),
            "pale_garden", new Wood(Blocks.PALE_OAK_LOG, Blocks.STRIPPED_PALE_OAK_LOG, Blocks.PALE_OAK_LEAVES, Blocks.PALE_OAK_SLAB, Blocks.PALE_OAK_FENCE,
                    Blocks.PALE_MOSS_BLOCK, Blocks.LEAF_LITTER),
            "cherry_grove", new Wood(Blocks.CHERRY_LOG, Blocks.STRIPPED_CHERRY_LOG, Blocks.CHERRY_LEAVES, Blocks.CHERRY_SLAB, Blocks.SPRUCE_FENCE,
                    Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET),
            "dappled_forest", new Wood(Blocks.POPLAR_LOG, Blocks.STRIPPED_POPLAR_LOG, Blocks.ORANGE_POPLAR_LEAVES, Blocks.POPLAR_SLAB, Blocks.SPRUCE_FENCE,
                    Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET));

    static final class Piece extends LandPiece {
        private static final int C = 20;
        private static final int D = 22;
        /** The middle of the stump, ahead. */
        private static final int S = D + 8;
        private static final int LENGTH = 58;
        private static final int FLOOR = -13;
        /** The middle of the hall. */
        private static final int HX = C - 1;
        private static final int HZ = S + 9;
        private static final double ACROSS = 12.5;
        private static final double IN = 14;
        private static final double UP = 10;

        private static final Mix EARTH = Mix.of(Blocks.PACKED_MUD, Blocks.ROOTED_DIRT, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.PACKED_MUD);
        private static final Mix TRODDEN = Mix.of(Blocks.DIRT_PATH, Blocks.PACKED_MUD, Blocks.GRAVEL, Blocks.DIRT_PATH, Blocks.PACKED_MUD);
        /** Where the sky can be seen: nothing that a tree would grow on. */
        private static final Mix STONES = Mix.of(Blocks.MOSSY_COBBLESTONE, Blocks.PACKED_MUD, Blocks.COBBLESTONE, Blocks.GRAVEL);
        private static final Way DOWN = new Way(2, 4, new double[][] {{C + 3.5, 0, S + 1}, {C + 8, -1, S + 1}, {C + 14, -4.5, S + 5}, {C + 15.5, -9, S + 14},
                {C + 12, -12.5, S + 20}, {C + 5, FLOOR, S + 20}});
        private static final Way TRAIL = new Way(1.8, 0, new double[][] {{C + 8, 0, 0}, {C + 7, 0, 6}, {C + 1, 0, 13}, {C, 0, S - 5}});

        /** The ground in front of the gate is trampled, so that no tree hides it. */
        private static final Way CLEARING = new Way(5, 0, new double[][] {{C + 1, 0, 11}, {C, 0, S - 8}});

        private final String kind;
        private final Wood wood;

        Piece(BlockPos door, Direction ahead, String kind) {
            super(PIECE, door, ahead, C, C, -FLOOR + 4, 23, D, LENGTH - D);
            this.kind = kind;
            wood = WOODS.get(kind);
        }

        Piece(CompoundTag tag) {
            super(PIECE, tag);
            kind = tag.getStringOr("Kind", "forest");
            wood = WOODS.getOrDefault(kind, OAK);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putString("Kind", kind);
        }

        @Override
        public BlockPos entrance() {
            return new BlockPos(C, 0, D - 5);
        }

        @Override
        public BlockPos home() {
            return new BlockPos(HX, FLOOR, HZ + 1);
        }

        @Override
        public int homeRadius() {
            return 14;
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = 0; z <= LENGTH; z++) {
                    shape(level, chunk, x, z, ground(x, z), top(x, z), Blocks.GRASS_BLOCK, Blocks.DIRT);
                }
            }
            trail(level, chunk, TRODDEN, TRAIL);
            trail(level, chunk, TRODDEN, CLEARING);
            wayShell(level, chunk, EARTH, DOWN, 2);
            shell(level, chunk, EARTH, HX, FLOOR, HZ, ACROSS, UP, IN, 2);
            stump(level, chunk);
            roots(level, chunk);
            hollow(level, chunk, HX, FLOOR, HZ, ACROSS, UP, IN);
            inside(level, chunk);
            wayHollow(level, chunk, EARTH, wood.slab, DOWN, log(wood.log, Direction.Axis.Y));
            wayLight(level, chunk, DOWN, C + 13, S + 5);
            wayLight(level, chunk, DOWN, C + 15, S + 15);
            shaft(level, chunk);
            hall(level, chunk);
            nest(level, chunk);
            snags(level, chunk);
            camp(level, chunk);
        }

        // The land

        @Override
        protected int top(int x, int z) {
            int ground = ground(x, z);
            if (ground == ELSEWHERE) {
                return ELSEWHERE;
            }
            double fromStump = Math.hypot(x - C, z - S);
            double away = Math.min(away(x, z, C - 3, 12, C + 3, S), Math.max(0, fromStump - 8));
            int top = (int) Math.clamp(ground, -away * 0.6, away * 0.6);
            // The hall has to be covered, and the soil is heaped up between the roots.
            double overHall = Math.hypot((x - HX) / (ACROSS + 2), (z - HZ) / (IN + 2));
            if (overHall < 1.3) {
                top = Math.max(top, (int) Math.round(1 - Math.max(0, overHall - 0.9) * 10));
            }
            if (fromStump > 6 && (z > S - 4 || Math.abs(x - C) > 5)) {
                top = Math.max(top, (int) Math.round(3.2 - (fromStump - 7) * 0.45 + noise(x, z, 3, 2)));
            }
            return top;
        }

        // The stump

        /** 0 is towards whoever comes in, and it grows to the right. */
        private static double angle(int x, int z) {
            return Math.atan2(x - C, S - z);
        }

        /** The jagged edge: high behind and to the right, and broken off low at the front. */
        private int edge(int x, int z) {
            double angle = angle(x, z);
            int splinter = Mth.floor((angle + Math.PI) * 5);
            double tooth = Math.abs((angle + Math.PI) * 5 - splinter - 0.5) * 2;
            return (int) Math.round(12 + 5 * Math.cos(angle - 2.3) + chance(splinter, 51, 0, 5) * (1 - tooth));
        }

        private static double thickness(double y, double angle) {
            return 6.2 + 2.6 * Math.exp(-Math.max(0, y) / 2.5) + 0.7 * Math.cos(7 * angle + 0.5) * Math.exp(-Math.max(0, y) / 9);
        }

        private static final double INSIDE = 4.6;

        private void stump(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 10; x <= C + 10; x++) {
                for (int z = S - 10; z <= S + 10; z++) {
                    if (!isHere(chunk, x, z)) {
                        continue;
                    }
                    double away = Math.hypot(x - C, z - S);
                    double angle = angle(x, z);
                    int edge = edge(x, z);
                    for (int y = -5; y <= edge; y++) {
                        if (away > thickness(y, angle)) {
                            break;
                        }
                        if (away < INSIDE) {
                            if (y < -1) {
                                mix(level, chunk, EARTH, x, y, z);
                            }
                        } else if (away < INSIDE + 1.1) {
                            put(level, chunk, log(chance(x, y / 3, z, 5) == 0 ? wood.log : wood.stripped, Direction.Axis.Y), x, y, z);
                        } else if (y < 5 && noise(x + y, z, 3, 3) > 0.72) {
                            put(level, chunk, wood.moss, x, y, z);
                        } else {
                            put(level, chunk, log(wood.log, Direction.Axis.Y), x, y, z);
                        }
                    }
                }
            }
        }

        private void roots(WorldGenLevel level, BoundingBox chunk) {
            Paint log = logs(level, chunk, wood.log);
            // All around, and down into the ground.
            int[][] ways = {{62, 16, 8}, {-58, 18, -10}, {98, 18, -8}, {-100, 16, 12}, {135, 17, 10}, {-140, 18, -8}, {176, 16, 6}};
            for (int[] way : ways) {
                double from = Math.toRadians(way[0]);
                double to = Math.toRadians(way[0] + way[2]);
                double end = Math.toRadians(way[0] + 2.5 * way[2]);
                limb(chunk, log, radial(from, 5.5, 5, 1.9), radial(from, 9.5, 3.4, 1.6), radial(to, way[1] * 0.78, 1.4, 1.3), radial(end, way[1], -2.5, 0.8));
            }
            // The gate: they come far out, high over the path, and cross each other.
            limb(chunk, log, new double[] {C - 4, 6, S - 5, 1.9}, new double[] {C - 5.5, 6.5, S - 10, 1.6}, new double[] {C - 7, 3.5, S - 13.5, 1.4},
                    new double[] {C - 8, -3, S - 15.5, 1.1});
            limb(chunk, log, new double[] {C + 4, 7, S - 5, 1.9}, new double[] {C + 6, 8, S - 9, 1.6}, new double[] {C + 7.5, 4.5, S - 13, 1.4},
                    new double[] {C + 7, -3, S - 15, 1.2});
            limb(chunk, log, new double[] {C - 6, 6.5, S - 10, 1.3}, new double[] {C - 1, 8.5, S - 11.5, 1.1}, new double[] {C + 3, 8.3, S - 11, 0.9},
                    new double[] {C + 7, 6, S - 11.5, 1});
            limb(chunk, log, new double[] {C - 7, 4, S - 13, 0.6}, new double[] {C - 10, 1, S - 14, 0.6}, new double[] {C - 12, -2, S - 13, 0.6});
            limb(chunk, log, new double[] {C + 7, 5, S - 13, 0.6}, new double[] {C + 11, 2, S - 12, 0.6}, new double[] {C + 13, -2, S - 13, 0.6});
            for (int[] at : new int[][] {{-3, -11}, {-2, -11}, {0, -12}, {2, -11}, {4, -11}, {-1, -12}, {3, -11}, {5, -11}, {1, -12}}) {
                int x = C + at[0];
                int z = S + at[1];
                // Down from the crossing root. What is over it is only known where it is being built.
                if (isHere(chunk, x, z)) {
                    int up = ceiling(level, chunk, x, 4, z, 6);
                    if (up != ELSEWHERE && up > 5) {
                        if (chance(x, 52, z, 2) == 0) {
                            put(level, chunk, Blocks.MANGROVE_ROOTS, x, up - 1, z);
                            put(level, chunk, Blocks.HANGING_ROOTS, x, up - 2, z);
                        } else {
                            put(level, chunk, Blocks.HANGING_ROOTS, x, up - 1, z);
                        }
                    }
                }
            }
        }

        private static double[] radial(double angle, double away, double y, double thick) {
            return new double[] {C + Math.sin(angle) * away, y, S - Math.cos(angle) * away, thick};
        }

        /** A ring of floor around the hole. */
        private void inside(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 5; x <= C + 5; x++) {
                for (int z = S - 5; z <= S + 5; z++) {
                    if (isHere(chunk, x, z) && Math.hypot(x - C, z - S) < INSIDE) {
                        generateAirBox(level, chunk, x, 0, z, x, 22, z);
                        mix(level, chunk, STONES, x, -1, z);
                    }
                }
            }
            // The door is a crack in the wood: narrower towards the top.
            for (int x = C - 2; x <= C + 2; x++) {
                int high = 5 - Math.abs(x - C) / 2 + (x == C ? 1 : 0);
                generateAirBox(level, chunk, x, 0, S - 10, x, high - 1, S - 4);
                mix(level, chunk, TRODDEN, x, -1, S - 10, x, -1, S - 4);
            }
            for (int[] at : new int[][] {{-4, 3, 2}, {-4, 1, 5}, {4, -2, 4}, {-2, 4, 7}, {4, -1, 8}, {-4, -2, 6}}) {
                boolean isLeft = at[0] < 0;
                if (Math.abs(at[0]) == 4 && Math.abs(at[1]) <= 2) {
                    put(level, chunk, Blocks.SHELF_MUSHROOM.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,
                            isLeft ? Direction.EAST : Direction.WEST), C + at[0], at[2], S + at[1]);
                }
            }
            put(level, chunk, Blocks.BARREL, C - 3, 0, S - 2);
            put(level, chunk, skull(6), C - 3, 1, S - 2);
            put(level, chunk, wood.carpet, C - 3, 0, S + 1);
            put(level, chunk, wood.carpet, C - 2, 0, S + 3);
        }

        // Below

        /** From the stump into the hall. Whoever dares can jump: there is water at the bottom. */
        private void shaft(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 4; x <= C + 4; x++) {
                for (int z = S - 4; z <= S + 4; z++) {
                    double away = Math.hypot(x - C, z - S);
                    if (!isHere(chunk, x, z) || away > 3.6) {
                        continue;
                    }
                    if (away <= 2.3) {
                        generateAirBox(level, chunk, x, FLOOR, z, x, -1, z);
                    } else {
                        // Roots hold the edge together.
                        for (int y = FLOOR + 6; y < 0; y++) {
                            if (y < -1 || chance(x, 53, z, 3) == 0) {
                                put(level, chunk, chance(x, y, z, 3) == 0 ? Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState() : log(wood.log, Direction.Axis.Y), x, y, z);
                            }
                        }
                    }
                }
            }
            // A chain with a lantern, from a beam high up.
            limb(chunk, logs(level, chunk, wood.stripped), new double[] {C - 6, 8, S + 2, 0.5}, new double[] {C + 6, 9, S - 1, 0.5});
            hang(level, chunk, C, -3, S, 10);
        }

        private void hall(WorldGenLevel level, BoundingBox chunk) {
            Paint log = logs(level, chunk, wood.log);
            for (int x = HX - 13; x <= HX + 13; x++) {
                for (int z = HZ - 15; z <= HZ + 15; z++) {
                    double flat = Mth.square((x - HX) / ACROSS) + Mth.square((z - HZ) / IN);
                    if (!isHere(chunk, x, z) || flat > 1.05) {
                        continue;
                    }
                    double fromPool = Math.hypot(x - C, z - S) + noise(x, z, 3, 4) - 0.5;
                    if (fromPool < 3.5) {
                        put(level, chunk, Blocks.WATER, x, FLOOR - 1, z);
                        put(level, chunk, chance(x, 54, z, 3) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.CLAY, x, FLOOR - 2, z);
                    } else if (fromPool < 5.5) {
                        mix(level, chunk, STONES, x, FLOOR - 1, z);
                    } else {
                        put(level, chunk, noise(x, z, 5, 5) > 0.55 ? wood.moss : noise(x, z, 4, 6) > 0.6 ? Blocks.PODZOL : Blocks.PACKED_MUD, x, FLOOR - 1, z);
                    }
                }
            }
            // From the stump along the ceiling and down the walls, all but where the way comes in.
            for (int angle : new int[] {-80, -40, -5, 28, 95, 130, 165, 205, 240}) {
                double x = Math.cos(Math.toRadians(angle));
                double z = Math.sin(Math.toRadians(angle));
                double thick = angle % 2 == 0 ? 0.9 : 1.2;
                limb(chunk, log, new double[] {C + 2.8 * x, FLOOR + 9, S + 1 + 2.8 * Math.max(z, -0.6), thick},
                        new double[] {HX + 0.62 * ACROSS * x, FLOOR + 8.3, HZ + 0.62 * IN * z, thick},
                        new double[] {HX + 0.86 * ACROSS * x, FLOOR + 4.6, HZ + 0.86 * IN * z, thick},
                        new double[] {HX + 0.97 * ACROSS * x, FLOOR - 1, HZ + 0.97 * IN * z, thick + 0.2});
            }
            // Finer ones hang from the ceiling, and things grow on the floor.
            for (int x = HX - 13; x <= HX + 13; x++) {
                for (int z = HZ - 15; z <= HZ + 15; z++) {
                    if (!isHere(chunk, x, z) || Math.hypot(x - C, z - S) < 5) {
                        continue;
                    }
                    int kind = chance(x, 55, z, 24);
                    int ceiling = ceiling(level, chunk, x, FLOOR + 1, z, 12);
                    if (ceiling == ELSEWHERE) {
                        continue;
                    }
                    if (kind < 3) {
                        if (kind < 1 && ceiling > FLOOR + 6) {
                            put(level, chunk, Blocks.MANGROVE_ROOTS, x, ceiling - 1, z);
                            put(level, chunk, Blocks.HANGING_ROOTS, x, ceiling - 2, z);
                        } else {
                            put(level, chunk, Blocks.HANGING_ROOTS, x, ceiling - 1, z);
                        }
                    }
                    if (isFree(level, chunk, x, FLOOR, z) && !isHome(x, z)) {
                        if (kind >= 3 && kind < 6) {
                            put(level, chunk, wood.carpet, x, FLOOR, z);
                        } else if (kind == 6 && x % 2 == 0) {
                            put(level, chunk, chance(x, 56, z, 2) == 0 ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM, x, FLOOR, z);
                        } else if (kind == 8) {
                            put(level, chunk, Blocks.LEAF_LITTER, x, FLOOR, z);
                        }
                    }
                }
            }
            for (int[] at : new int[][] {{-2, -3}, {6, -5}, {-8, 2}, {9, 3}, {3, 11}}) {
                put(level, chunk, wood.moss, HX + at[0], FLOOR - 1, HZ + at[1]);
                put(level, chunk, Blocks.FIREFLY_BUSH, HX + at[0], FLOOR, HZ + at[1]);
            }
            for (int[] at : new int[][] {{5, 6}, {-5, 8}, {8, -2}, {-6, 0}}) {
                int x = HX + at[0];
                int z = HZ + at[1];
                int ceiling = ceiling(level, chunk, x, FLOOR + 2, z, 10);
                if (ceiling != ELSEWHERE && ceiling > FLOOR + 5) {
                    int low = Math.max(FLOOR + 4, ceiling - 4);
                    hang(level, chunk, x, low, z, ceiling - low - 1);
                }
            }
        }

        /** Woven from branches and bones, in the corner furthest from the way in. */
        private void nest(WorldGenLevel level, BoundingBox chunk) {
            int x0 = HX - 7;
            int z0 = HZ - 5;
            for (int x = x0 - 3; x <= x0 + 3; x++) {
                for (int z = z0 - 3; z <= z0 + 3; z++) {
                    double away = Math.hypot(x - x0, z - z0);
                    if (!isHere(chunk, x, z) || away > 3.3) {
                        continue;
                    }
                    if (away > 2.1) {
                        Direction.Axis along = Math.abs(x - x0) > Math.abs(z - z0) ? Direction.Axis.Z : Direction.Axis.X;
                        int kind = chance(x, 57, z, 6);
                        put(level, chunk, kind == 0 ? log(Blocks.BONE_BLOCK, along) : kind < 3 ? Blocks.MANGROVE_ROOTS.defaultBlockState() : log(wood.stripped, along), x, FLOOR, z);
                    } else {
                        put(level, chunk, chance(x, 58, z, 3) == 0 ? Blocks.HAY_BLOCK : wood.moss, x, FLOOR - 1, z);
                        put(level, chunk, Blocks.AIR, x, FLOOR, z);
                    }
                }
            }
            loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST), Lairs.LOOT, x0 - 1, FLOOR, z0);
            put(level, chunk, skull(5), x0, FLOOR, z0 + 1);
            put(level, chunk, skull(9), x0 + 1, FLOOR, z0 - 1);
            candles(level, chunk, Blocks.CANDLE, x0 - 1, FLOOR, z0 + 1, 3);
            candles(level, chunk, Blocks.CANDLE, x0, FLOOR, z0 - 1, 2);
        }

        // Around it

        /** Dead trees, forked and bare. */
        private void snags(WorldGenLevel level, BoundingBox chunk) {
            Paint log = logs(level, chunk, wood.log);
            int[][] trees = {{6, 8, 10, 1}, {33, 14, 12, -1}, {35, 40, 9, -1}, {5, 47, 11, 1}, {31, 3, 7, 1}};
            for (int[] tree : trees) {
                double x = tree[0];
                double z = tree[1];
                double high = tree[2];
                int side = tree[3];
                limb(chunk, log, new double[] {x, -5, z, 1.1}, new double[] {x + 0.5 * side, high * 0.5, z, 0.9});
                limb(chunk, log, new double[] {x + 0.5 * side, high * 0.5, z, 0.6}, new double[] {x - 2 * side, high * 0.8, z + 1, 0.6},
                        new double[] {x - 2.5 * side, high + 1, z + 1, 0.5});
                limb(chunk, log, new double[] {x + 0.5 * side, high * 0.5, z, 0.6}, new double[] {x + 2.5 * side, high * 0.7, z - 1, 0.6},
                        new double[] {x + 4 * side, high, z - 2, 0.5});
                limb(chunk, log, new double[] {x + 2.5 * side, high * 0.7, z - 1, 0.5}, new double[] {x + 4 * side, high * 0.65, z + 1, 0.5});
                clump(level, chunk, wood.leaves, x + 4 * side, high, z - 2, 1.6, 1.2);
            }
        }

        /** Somebody has waited here for whatever lives below, with an axe that was too small. */
        private void camp(WorldGenLevel level, BoundingBox chunk) {
            lie(level, chunk, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false), C - 4, 10);
            lie(level, chunk, log(wood.stripped, Direction.Axis.X), C - 5, 8);
            lie(level, chunk, log(wood.stripped, Direction.Axis.X), C - 4, 8);
            lie(level, chunk, log(wood.stripped, Direction.Axis.Z), C - 7, 10);
            lie(level, chunk, Blocks.BARREL, C - 7, 12);
            lie(level, chunk, skull(3), C - 3, 13);
            hang(level, chunk, C + 2, 5, S - 11, 2);
        }
    }
}

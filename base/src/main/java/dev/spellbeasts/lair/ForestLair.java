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
    private record Wood(Block log, Block bark, Block stripped, Block leaves, Block slab, Block fence, Block moss, Block carpet) {
    }

    private static final Wood OAK = new Wood(Blocks.OAK_LOG, Blocks.OAK_WOOD, Blocks.STRIPPED_OAK_LOG, Blocks.OAK_LEAVES, Blocks.OAK_SLAB, Blocks.OAK_FENCE,
            Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET);
    private static final Wood BIRCH = new Wood(Blocks.BIRCH_LOG, Blocks.BIRCH_WOOD, Blocks.STRIPPED_BIRCH_LOG, Blocks.BIRCH_LEAVES, Blocks.BIRCH_SLAB, Blocks.BIRCH_FENCE,
            Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET);
    /** By biome. Everywhere else it is oak. */
    private static final Map<String, Wood> WOODS = Map.of(
            "forest", OAK,
            "birch_forest", BIRCH,
            "old_growth_birch_forest", BIRCH,
            "dark_forest", new Wood(Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_WOOD, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_LEAVES, Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_FENCE,
                    Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET),
            "pale_garden", new Wood(Blocks.PALE_OAK_LOG, Blocks.PALE_OAK_WOOD, Blocks.STRIPPED_PALE_OAK_LOG, Blocks.PALE_OAK_LEAVES, Blocks.PALE_OAK_SLAB, Blocks.PALE_OAK_FENCE,
                    // Its own carpet climbs walls, and would end at the edge of each chunk.
                    Blocks.PALE_MOSS_BLOCK, Blocks.CARPET.lightGray()),
            "cherry_grove", new Wood(Blocks.CHERRY_LOG, Blocks.CHERRY_WOOD, Blocks.STRIPPED_CHERRY_LOG, Blocks.CHERRY_LEAVES, Blocks.CHERRY_SLAB, Blocks.SPRUCE_FENCE,
                    Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET),
            "dappled_forest", new Wood(Blocks.POPLAR_LOG, Blocks.POPLAR_WOOD, Blocks.STRIPPED_POPLAR_LOG, Blocks.ORANGE_POPLAR_LEAVES, Blocks.POPLAR_SLAB, Blocks.SPRUCE_FENCE,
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
        private static final Arena HALL = new Arena(HX, FLOOR, HZ, 13, 14, 5, 10);

        private static final Mix EARTH = Mix.of(Blocks.PACKED_MUD, Blocks.ROOTED_DIRT, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.PACKED_MUD);
        private static final Mix TRODDEN = Mix.of(Blocks.DIRT_PATH, Blocks.PACKED_MUD, Blocks.GRAVEL, Blocks.DIRT_PATH, Blocks.PACKED_MUD);
        /** Where the sky can be seen: nothing that a tree would grow on. */
        private static final Mix STONES = Mix.of(Blocks.MOSSY_COBBLESTONE, Blocks.PACKED_MUD, Blocks.COBBLESTONE, Blocks.GRAVEL);
        private static final Way DOWN = new Way(2, 4, new double[][] {{C + 3.5, 0, S + 1}, {C + 8, -1, S + 1}, {C + 14, -4.5, S + 5}, {C + 15.5, -9, S + 14},
                {C + 14, -12, S + 20}, {C + 6, FLOOR, S + 16}});
        private static final Way TRAIL = new Way(1.8, 0, new double[][] {{C + 8, 0, 0}, {C + 7, 0, 6}, {C + 1, 0, 13}, {C, 0, S - 5}});

        /** The ground in front of the gate is trampled, so that no tree hides it. */
        private static final Way CLEARING = new Way(5, 0, new double[][] {{C + 1, 0, 11}, {C, 0, S - 8}});

        private static final Layout LAYOUT = new Layout(C, C, -FLOOR + 4, 23, D, LENGTH - D,
                new BlockPos(C, 0, D - 5), new BlockPos(HX, FLOOR, HZ + 1), 14);

        private final String kind;
        private final Wood wood;

        Piece(BlockPos door, Direction ahead, String kind) {
            super(PIECE, LAYOUT, door, ahead);
            this.kind = kind;
            wood = WOODS.get(kind);
        }

        Piece(CompoundTag tag) {
            super(PIECE, LAYOUT, tag);
            kind = tag.getStringOr("Kind", "forest");
            wood = WOODS.getOrDefault(kind, OAK);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putString("Kind", kind);
        }

        @Override
        Arena arena() {
            return HALL;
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
            HALL.shell(this, level, chunk, EARTH, 2, null);
            stump(level, chunk);
            roots(level, chunk);
            inside(level, chunk);
            wayHollow(level, chunk, EARTH, wood.slab, DOWN, log(wood.log, Direction.Axis.Y));
            wayLight(level, chunk, DOWN, C + 13, S + 5);
            // After the way, or its posts would stand in the hall.
            HALL.hollow(this, level, chunk, EARTH, null);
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
            double overHall = Math.hypot((x - HX) / 15.0, (z - HZ) / 16.0);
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

        /** The jagged edge, in splinters: high behind and to the right, and broken off low at the front. */
        private int edge(int x, int z) {
            double angle = angle(x, z);
            double splinter = (angle + Math.PI) * 14 / (2 * Math.PI);
            double tooth = 1 - 2 * Math.abs(splinter - Math.floor(splinter) - 0.5);
            return (int) Math.round(10.5 + 4 * Math.cos(angle - 2.3) + (Mth.floor(splinter) % 2 == 0 ? 6 : 3) * tooth);
        }

        /** Its foot runs out into the roots, and furrows go up from there. */
        private static double thickness(double y, double angle) {
            return 6.3 + 2.4 * Math.exp(-Math.max(0, y) / 2.5) + 0.9 * Math.cos(7 * angle) * Math.exp(-Math.max(0, y) / 12);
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
                            put(level, chunk, log(wood.stripped, Direction.Axis.Y), x, y, z);
                        } else {
                            put(level, chunk, log(wood.bark, Direction.Axis.Y), x, y, z);
                        }
                    }
                }
            }
        }

        private void roots(WorldGenLevel level, BoundingBox chunk) {
            Paint bark = logs(level, chunk, wood.bark);
            // All around, and down into the ground. Each goes on from one of the ridges of the stump.
            for (int ridge = 1; ridge <= 6; ridge++) {
                double from = 2 * Math.PI * ridge / 7;
                double bend = ridge % 2 == 0 ? 0.2 : -0.2;
                limb(chunk, bark, radial(from, 5.5, 4.5, 2.2), radial(from, 9, 2.8, 1.8), radial(from + bend, 13, 1.2, 1.3), radial(from + 2.5 * bend, 17, -2.5, 0.8));
            }
            for (int side : new int[] {-1, 1}) {
                // The gate: two of them come out over the path, like an arch, and lesser ones branch off.
                limb(chunk, bark, new double[] {C + side * 1.5, 9, S - 5, 1.9}, new double[] {C + side * 3.5, 8.6, S - 9, 1.7}, new double[] {C + side * 6.5, 6, S - 12, 1.5},
                        new double[] {C + side * 8, 1, S - 13.5, 1.4}, new double[] {C + side * 9, -3, S - 14.5, 1.4});
                limb(chunk, bark, new double[] {C + side * 7, 5, S - 12, 1}, new double[] {C + side * 11, 2.5, S - 13, 0.8}, new double[] {C + side * 13, -2, S - 14, 0.8});
                limb(chunk, bark, new double[] {C + side * 8, 1, S - 13.5, 1}, new double[] {C + side * 8, -1, S - 17, 0.8});
            }
            for (int x = C - 3; x <= C + 3; x++) {
                // Down from the arch. What is over it is only known where it is being built.
                for (int z = S - 9; z <= S - 8; z++) {
                    int up = (x + z) % 2 == 0 ? ceiling(level, chunk, x, 5, z, 6) : ELSEWHERE;
                    if (up != ELSEWHERE && up > 5) {
                        put(level, chunk, Blocks.HANGING_ROOTS, x, up - 1, z);
                    }
                }
            }
            // One branch still lives.
            limb(chunk, bark, new double[] {C - 4.5, 7, S + 4, 1}, new double[] {C - 8, 10.5, S + 4, 0.8}, new double[] {C - 9, 13, S + 3, 0.6});
            clump(level, chunk, wood.leaves, C - 9, 14, S + 3, 3.6, 2);
            clump(level, chunk, wood.leaves, C - 11, 11.5, S + 5, 2.4, 1.4);
            moss(level, chunk);
        }

        /** It grows on what lies level, most of it on the shady side. */
        private void moss(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 17; x <= C + 17; x++) {
                for (int z = S - 17; z <= S + 17; z++) {
                    if (!isHere(chunk, x, z) || Math.hypot(x - C, z - S) < 6 || noise(x, z, 4, 3) < (x < C ? 0.45 : 0.65)) {
                        continue;
                    }
                    for (int y = 11; y > 0; y--) {
                        if (getBlock(level, x, y - 1, z, chunk).is(wood.bark)) {
                            put(level, chunk, wood.carpet, x, y, z);
                            break;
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
            limb(chunk, logs(level, chunk, wood.stripped), new double[] {C - 6, 8, S + 1, 0.5}, new double[] {C + 6, 8, S - 1, 0.5});
            hang(level, chunk, C, -3, S, 10);
        }

        private void hall(WorldGenLevel level, BoundingBox chunk) {
            Paint log = logs(level, chunk, wood.log);
            for (int x = HX - 13; x <= HX + 13; x++) {
                for (int z = HZ - 15; z <= HZ + 15; z++) {
                    if (!isHere(chunk, x, z) || !HALL.isIn(x, z)) {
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
            // From the stump along the ceiling and down in the walls, all but where the way comes in.
            for (int angle : new int[] {-80, -40, -5, 18, 95, 130, 165, 205, 240}) {
                double x = Math.cos(Math.toRadians(angle));
                double z = Math.sin(Math.toRadians(angle));
                double thick = angle % 2 == 0 ? 0.9 : 1.2;
                limb(chunk, log, new double[] {C + 2.8 * x, FLOOR + 9, S + 1 + 2.8 * Math.max(z, -0.6), thick},
                        new double[] {HX + 8 * x, FLOOR + 8.3, HZ + 8.7 * z, thick}, new double[] {HX + 12.4 * x, FLOOR + 5.7, HZ + 13.4 * z, thick},
                        new double[] {HX + 15 * x, FLOOR + 4, HZ + 16 * z, thick}, new double[] {HX + 15 * x, FLOOR - 1, HZ + 16 * z, thick});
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

        /** Woven from branches and roots, and trodden flat, against the wall opposite the way in. */
        private void nest(WorldGenLevel level, BoundingBox chunk) {
            int z0 = HZ - 4;
            int x0 = HALL.side(z0, -1) + 3;
            for (int x = x0 - 3; x <= x0 + 4; x++) {
                for (int z = z0 - 4; z <= z0 + 4; z++) {
                    double away = Math.hypot(x - x0, z - z0);
                    if (away <= 4.2 && isHere(chunk, x, z) && HALL.isIn(x, z)) {
                        Direction.Axis along = Math.abs(x - x0) > Math.abs(z - z0) ? Direction.Axis.Z : Direction.Axis.X;
                        put(level, chunk, away <= 2.4 ? (chance(x, 58, z, 3) == 0 ? wood.moss : Blocks.HAY_BLOCK).defaultBlockState()
                                : chance(x, 57, z, 3) == 0 ? Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState() : log(wood.stripped, along), x, FLOOR - 1, z);
                        put(level, chunk, Blocks.AIR, x, FLOOR, z);
                    }
                }
            }
            loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST), Lairs.LOOT, x0 - 2, FLOOR, z0);
            put(level, chunk, skull(5), x0 - 2, FLOOR, z0 + 2);
            candles(level, chunk, Blocks.CANDLE, x0 - 2, FLOOR, z0 + 1, 3);
            candles(level, chunk, Blocks.CANDLE, x0 - 2, FLOOR, z0 - 1, 2);
        }

        // Around it

        /** Dead trees, clear of the way down. */
        private void snags(WorldGenLevel level, BoundingBox chunk) {
            Paint bark = logs(level, chunk, wood.bark);
            int[][] trees = {{5, 10, 11, 1}, {36, 25, 10, -1}};
            for (int[] tree : trees) {
                double x = tree[0];
                double z = tree[1];
                double high = tree[2];
                int side = tree[3];
                limb(chunk, bark, new double[] {x, -5, z, 1.8}, new double[] {x, 1, z, 1.4}, new double[] {x + 0.6 * side, high * 0.6, z, 1}, new double[] {x, high, z, 0.5});
                limb(chunk, bark, new double[] {x, high * 0.45, z, 0.8}, new double[] {x + 3 * side, high * 0.6, z - 1, 0.6}, new double[] {x + 4 * side, high * 0.9, z - 1, 0.5});
                limb(chunk, bark, new double[] {x, high * 0.6, z, 0.7}, new double[] {x - 2 * side, high * 0.7, z + 1, 0.5}, new double[] {x - 3 * side, high * 0.85, z + 2, 0.5});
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
            for (int x : new int[] {C - 4, C + 4}) {
                // From the arch, which is only known where it is being built.
                int up = ceiling(level, chunk, x, 4, S - 9, 7);
                if (up != ELSEWHERE) {
                    hang(level, chunk, x, up - 3, S - 9, 2);
                }
            }
        }
    }
}

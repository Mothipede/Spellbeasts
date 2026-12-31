package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A snapping turtle as big as a hill, so old that the swamp has grown over it. It lies in the mud with its mouth open, the way they
 * wait for fish. Over its tongue one walks down its neck into the shell, which is a round den with its eggs at the far end. One
 * plate of the shell has broken in, and there daylight and roots come through.
 */
final class SwampLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_swamp", Piece::new);

    SwampLair() {
        super("swamp", BeastGroup.SWAMP);
    }

    @Override
    protected OptionalInt height(Site site) {
        int[] heights = new int[9];
        for (int i = 0; i < 9; i++) {
            int across = -16 + 16 * (i % 3);
            int in = -8 + 24 * (i / 3);
            heights[i] = site.surface(across, in);
            // The bed of a deep lake is too far down.
            if (heights[i] <= site.seaLevel() && site.ground(across, in) < site.seaLevel() - 7) {
                return OptionalInt.empty();
            }
        }
        Arrays.sort(heights);
        return heights[8] - heights[0] > 8 ? OptionalInt.empty() : OptionalInt.of(heights[4]);
    }

    @Override
    protected int tries() {
        return 8;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        return List.of(new Piece(door, ahead, biome.is(Biomes.MANGROVE_SWAMP) ? 1 : biome.is(Biomes.MUSHROOM_FIELDS) ? 2 : 0));
    }

    /** What differs from swamp to swamp: the ground, and what has grown over the turtle. */
    private record Look(Block turf, Block earth, Block moss, Block carpet, Block log, Block leaves, Block fence) {
        static final Look[] ALL = {
                new Look(Blocks.GRASS_BLOCK, Blocks.MUD, Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET, Blocks.DARK_OAK_LOG, Blocks.OAK_LEAVES, Blocks.DARK_OAK_FENCE),
                new Look(Blocks.MUD, Blocks.MUD, Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET, Blocks.MANGROVE_LOG, Blocks.MANGROVE_LEAVES, Blocks.MANGROVE_FENCE),
                new Look(Blocks.MYCELIUM, Blocks.DIRT, Blocks.MYCELIUM, Blocks.CARPET.brown(), Blocks.DARK_OAK_LOG, null, Blocks.DARK_OAK_FENCE)};
    }

    static final class Piece extends LandPiece {
        private static final Mix SKIN = Mix.of(Blocks.DYED_TERRACOTTA.green());
        private static final Mix HORN = Mix.of(Blocks.SMOOTH_SANDSTONE);
        private static final Mix TONGUE = Mix.of(Blocks.DYED_TERRACOTTA.red());
        private static final Mix TRODDEN = Mix.of(Blocks.PACKED_MUD, Blocks.COARSE_DIRT, Blocks.MUD, Blocks.ROOTED_DIRT);
        private static final Mix FLOORING = Mix.of(Blocks.PACKED_MUD);

        /** The middle, across. */
        private static final int C = 23;
        /** The tip of its beak. */
        private static final int DOOR = 11;
        /** The middle of the shell, ahead, and half its size: across, ahead and up. */
        private static final int S = 47;
        private static final double ACROSS = 17;
        private static final double IN = 19;
        private static final double HIGH = 13;
        private static final int LENGTH = 74;
        private static final int FLOOR = -5;
        /** The head lies a little to one side, and the neck bends back to the middle. */
        private static final int HEAD = C - 5;
        private static final Arena DEN = new Arena(C, FLOOR, S, 12.5, 13, 5, 14, S + 11);
        private static final Way THROAT = new Way(2, 4, new double[][] {{HEAD, 0, DOOR - 1}, {HEAD, 0, DOOR + 9}, {HEAD + 1, -1.5, DOOR + 14}, {C, FLOOR, S - 13}, {C, FLOOR, S - 10}});
        private static final Way TRAIL = new Way(2, 0, new double[][] {{C + 1, 0, 0}, {HEAD, 0, 6}, {HEAD, 0, DOOR + 2}});

        private static final Layout LAYOUT = new Layout(C, C, 9, 26, DOOR, LENGTH - DOOR,
                new BlockPos(HEAD, 0, DOOR - 3), new BlockPos(C, FLOOR, S - 1), 15);

        private final int kind;
        private final Look look;

        Piece(BlockPos door, Direction ahead, int kind) {
            super(PIECE, LAYOUT, door, ahead);
            this.kind = kind;
            look = Look.ALL[kind];
        }

        Piece(CompoundTag tag) {
            super(PIECE, LAYOUT, tag);
            kind = tag.getIntOr("Look", 0);
            look = Look.ALL[kind];
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putInt("Look", kind);
        }

        @Override
        Arena arena() {
            return DEN;
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = 0; z <= LENGTH; z++) {
                    shape(level, chunk, x, z, ground(x, z), top(x, z), look.turf, look.earth);
                }
            }
            trail(level, chunk, TRODDEN, TRAIL);
            limbs(level, chunk);
            shell(level, chunk);
            head(level, chunk);
            growth(level, chunk);
            moss(level, chunk);
            posts(level, chunk);
            limb(chunk, stones(level, chunk, TONGUE), new double[] {HEAD, 2, DOOR + 11, 3.5}, new double[] {HEAD + 1, 0.5, DOOR + 14, 3.5}, new double[] {C, FLOOR + 1.5, S - 14, 3.5});
            wayHollow(level, chunk, TONGUE, Blocks.RED_NETHER_BRICK_SLAB, THROAT, null);
            den(level, chunk);
        }

        @Override
        protected int top(int x, int z) {
            int ground = ground(x, z);
            if (ground == ELSEWHERE) {
                return ELSEWHERE;
            }
            double away = Math.max(0, Math.min(away(x, z, HEAD - 6, 5, HEAD + 6, S), Math.hypot((x - C) / ACROSS, (z - S) / IN) * 18 - 20));
            return (int) Math.clamp(ground, -away * 0.6, away * 0.6);
        }

        // The turtle

        private void limbs(WorldGenLevel level, BoundingBox chunk) {
            Paint skin = stones(level, chunk, SKIN);
            limb(chunk, skin, new double[] {HEAD, 2, DOOR + 11, 4}, new double[] {HEAD + 1, 1.5, DOOR + 15, 4.6}, new double[] {C - 2, 0, S - 17, 5.4}, new double[] {C, -1, S - 12, 5.4});
            for (int side : new int[] {-1, 1}) {
                for (int end : new int[] {-1, 1}) {
                    // The feet point forward, and each has claws.
                    double z = S + end * 11;
                    double foot = z - 5 + (end > 0 ? 9 : 0);
                    limb(chunk, skin, new double[] {C + side * 11, 1, z, 4}, new double[] {C + side * 18, 1, z + end, 3.4}, new double[] {C + side * 19, 0, foot, 3});
                    for (int toe = -1; toe <= 1; toe++) {
                        limb(chunk, stones(level, chunk, HORN), new double[] {C + side * 19 + 2 * toe, 0, foot - 2, 0.9}, new double[] {C + side * 19 + 2 * toe, -0.4, foot - 4, 0.5});
                    }
                }
            }
            limb(chunk, skin, new double[] {C, 0, S + 17, 3}, new double[] {C + 2, 0, S + 22, 2.2}, new double[] {C + 6, 0, S + 25, 1.3}, new double[] {C + 11, 0, S + 25, 0.6});
        }

        /** Its back: five plates along the middle, four on each side, and small ones round the rim. What lies between them is overgrown. */
        private void shell(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 19; x <= C + 19; x++) {
                for (int z = S - 21; z <= S + 21; z++) {
                    double out = Math.hypot((x - C) / ACROSS, (z - S) / IN);
                    if (!isHere(chunk, x, z) || out > 1.08) {
                        continue;
                    }
                    double[] plate = plate(x - C, z - S, out);
                    double seam = plate[0];
                    double up = out < 0.98 ? 1 + (HIGH - 1) * Math.sqrt(1 - out * out) + (seam < 0.8 ? 0 : 1) + plate[1] : 2;
                    int top = (int) Math.round(up);
                    for (int y = out > 0.93 ? 0 : -8; y < top; y++) {
                        Block block = out > 0.93 ? Blocks.DYED_TERRACOTTA.brown() : y < top - 2 ? Blocks.PACKED_MUD : seam < 0.8 ? look.moss
                                : seam < 1.8 ? Blocks.DYED_TERRACOTTA.gray() : seam < 2.8 ? Blocks.DYED_TERRACOTTA.brown() : Blocks.PACKED_MUD;
                        put(level, chunk, block, x, y, z);
                    }
                }
            }
        }

        /** How far this place is from the edge of its plate, and how much the plate rises there to its spike. */
        private static double[] plate(int across, int in, double out) {
            int side = Math.abs(across);
            if (out > 0.86) {
                double part = Math.atan2(across, in) / Math.PI * 13 + 13.5;
                double seam = 1.6 * Math.min(part - Math.floor(part), Math.ceil(part) - part) * 4;
                return new double[] {Math.min(seam, 2), 0};
            }
            boolean isMiddle = side < 5;
            double length = isMiddle ? 6.6 : 8;
            double place = in / length + (isMiddle ? 0.5 : 0);
            double off = (place - Math.floor(place)) * length;
            double seam = Math.min(Math.min(off, length - off), Math.min(isMiddle ? 5 - side : side - 5, (0.86 - out) * 17));
            // The spikes lean back.
            double keel = isMiddle ? side : Math.abs(side - 9);
            return new double[] {seam, seam < 0.8 ? 0 : Math.max(0, 3.6 * off / length + 0.4 - 1.2 * keel)};
        }

        /** Two jaws with a sharp edge, open wide. The upper one is lifted. */
        private void head(WorldGenLevel level, BoundingBox chunk) {
            for (int x = HEAD - 7; x <= HEAD + 7; x++) {
                for (int z = DOOR; z <= DOOR + 15; z++) {
                    if (!isHere(chunk, x, z)) {
                        continue;
                    }
                    double in = z - DOOR;
                    double side = Math.abs(x - HEAD);
                    double half = Math.min(6.4, 2.6 + 1.5 * Math.sqrt(in));
                    double part = side / half;
                    if (part > 1) {
                        continue;
                    }
                    int gum = (int) Math.round(Math.max(3, 6 - in * 0.35));
                    int top = (int) Math.round(gum + 2 + Math.min(4, 1.7 + in * 0.5) * Math.sqrt(1 - part * part));
                    boolean isEdge = in < 10 && (side > half - 1.2 || in < 1);
                    for (int y = -3; y < top; y++) {
                        if (y >= 1 && y < gum && in < 10) {
                            put(level, chunk, Blocks.AIR, x, y, z);
                            continue;
                        }
                        boolean isHorn = isEdge && (y == 0 || y == gum || y == gum + 1 && in < 2 && side < 1.5);
                        boolean isGum = in < 12 && !isEdge && y >= 0 && y <= gum;
                        mix(level, chunk, isHorn ? HORN : isGum ? TONGUE : SKIN, x, y, z);
                    }
                    if (in < 2 && side < 1.5) {
                        mix(level, chunk, HORN, x, gum - (side < 0.5 ? 2 : 1), z, x, gum - 1, z);
                    }
                }
            }
            // Nostrils, and eyes under heavy brows.
            for (int side : new int[] {-1, 1}) {
                put(level, chunk, Blocks.BLACKSTONE, HEAD + side, 8, DOOR + 1);
                mix(level, chunk, SKIN, HEAD + side * 5, 6, DOOR + 4, HEAD + side * 5, 9, DOOR + 9);
                mix(level, chunk, SKIN, HEAD + side * 2, 8, DOOR + 1);
                for (int z = DOOR + 3; z <= DOOR + 9; z++) {
                    int brow = z < DOOR + 5 ? 8 : 9;
                    mix(level, chunk, SKIN, HEAD + side * 6, brow, z);
                    mix(level, chunk, SKIN, HEAD + side * 5, brow + 1, z);
                    if (z > DOOR + 3 && z < DOOR + 8) {
                        for (int y = 7; y < brow; y++) {
                            put(level, chunk, z == DOOR + 5 ? Blocks.BLACKSTONE : Blocks.OCHRE_FROGLIGHT, HEAD + side * 6, y, z);
                        }
                    }
                }
            }
        }

        /** What has come to live on it: moss in the seams, and a tree that found hold there. */
        private void growth(WorldGenLevel level, BoundingBox chunk) {
            double[][] trunk = {{C - 7, 9, S + 5, 1.2}, {C - 8, 14, S + 5, 0.9}, {C - 6.5, 17, S + 4, 0.7}};
            if (look.leaves == null) {
                limb(chunk, stones(level, chunk, Mix.of(Blocks.MUSHROOM_STEM)), trunk);
                for (int ring = 0; ring < 3; ring++) {
                    for (int x = C - 12; x <= C; x++) {
                        for (int z = S - 2; z <= S + 10; z++) {
                            if (Math.hypot(x - C + 6.5, z - S - 4) < 5.5 - ring * 1.6) {
                                put(level, chunk, Blocks.BROWN_MUSHROOM_BLOCK, x, 17 + ring, z);
                            }
                        }
                    }
                }
            } else {
                Paint bark = logs(level, chunk, look.log);
                limb(chunk, bark, trunk);
                limb(chunk, bark, new double[] {C - 8, 13, S + 5, 0.7}, new double[] {C - 12, 16, S + 7, 0.5});
                // Its roots hold on to the plates.
                for (int[] to : new int[][] {{-11, 9}, {-3, 7}, {-8, 0}}) {
                    limb(chunk, bark, new double[] {C - 7, 12, S + 5, 0.7}, new double[] {C + to[0], 10, S + to[1], 0.5});
                }
                clump(level, chunk, look.leaves, C - 6, 18, S + 4, 5, 2.4);
                clump(level, chunk, look.leaves, C - 12, 17, S + 7, 3.4, 1.8);
            }
        }

        /** On what lies level of its head and feet. */
        private void moss(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = DOOR + 3; z <= LENGTH; z++) {
                    if (!isHere(chunk, x, z) || noise(x, z, 4, 63) < 0.6) {
                        continue;
                    }
                    for (int y = 12; y > 0; y--) {
                        if (getBlock(level, x, y - 1, z, chunk).is(Blocks.DYED_TERRACOTTA.green())) {
                            put(level, chunk, look.carpet, x, y, z);
                            break;
                        }
                    }
                }
            }
        }

        /** Bent posts with a lantern, on both sides of the trail. */
        private void posts(WorldGenLevel level, BoundingBox chunk) {
            for (int side : new int[] {-1, 1}) {
                int x = HEAD + side * 6;
                int z = 7;
                int y = top(x, z);
                if (y != ELSEWHERE) {
                    put(level, chunk, log(look.log, Direction.Axis.Y), x, y, z);
                    put(level, chunk, log(look.log, Direction.Axis.Y), x, y + 1, z);
                    put(level, chunk, look.fence, x, y + 2, z);
                    put(level, chunk, look.fence, x, y + 3, z);
                    put(level, chunk, Blocks.LANTERN, x, y + 4, z);
                }
            }
        }

        // Inside

        /** The shell from below: the same plates, between a backbone and ribs that have grown into it. */
        private void den(WorldGenLevel level, BoundingBox chunk) {
            DEN.hollow(this, level, chunk, FLOORING, null);
            for (int x = C - 13; x <= C + 13; x++) {
                for (int z = S - 14; z <= S + 14; z++) {
                    if (!isHere(chunk, x, z) || !DEN.isIn(x, z)) {
                        continue;
                    }
                    boolean isRib = Math.floorMod(z - S, 5) == 0 || x == C;
                    for (int y = DEN.ceiling(x, z); y <= DEN.ceiling(x, z) + 2; y++) {
                        put(level, chunk, isRib ? Blocks.SMOOTH_SANDSTONE : Blocks.DYED_TERRACOTTA.brown(), x, y, z);
                    }
                    if (DEN.out(x, z) > 0.55 && noise(x, z, 5, 61) > 0.5 && Math.abs(x - C) > 3) {
                        // It looks wet, and carries whoever walks on it.
                        put(level, chunk, DEN.out(x, z) > 0.75 ? Blocks.MANGROVE_ROOTS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true)
                                : look.moss.defaultBlockState(), x, FLOOR - 1, z);
                    }
                }
            }
            DEN.rim(this, level, chunk, (x, z, out) -> {
                for (int y = FLOOR; y < FLOOR + 5; y++) {
                    put(level, chunk, Math.floorMod(z - S, 5) == 0 ? Blocks.SMOOTH_SANDSTONE : y == FLOOR ? Blocks.MUD : y == FLOOR + 4 ? Blocks.DYED_TERRACOTTA.brown() : Blocks.PACKED_MUD, x, y, z);
                }
            });
            for (int side : new int[] {-1, 1}) {
                for (int z = S - 7; z <= S + 8; z += 5) {
                    berries(level, chunk, C + side * 6, z);
                }
                berries(level, chunk, C + side * 2, S + 11);
                put(level, chunk, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 11), C + side * 7, FLOOR, S - 5);
                put(level, chunk, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 11), C + side * 7, FLOOR, S + 5);
            }
            put(level, chunk, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 11), C, FLOOR, S);
            nest(level, chunk);
            hole(level, chunk);
        }

        /** Glow berries, high over everybody's heads. */
        private void berries(WorldGenLevel level, BoundingBox chunk, int x, int z) {
            int top = DEN.ceiling(x, z) - 1;
            for (int y = top; y > top - 3; y--) {
                put(level, chunk, (y == top - 2 ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState().setValue(BlockStateProperties.BERRIES, true), x, y, z);
            }
        }

        /** Its eggs, on a heap of mud and moss. The middle one has hatched. */
        private void nest(WorldGenLevel level, BoundingBox chunk) {
            DEN.sill(this, level, chunk, FLOORING, Blocks.SMOOTH_SANDSTONE.defaultBlockState(), Blocks.SMOOTH_SANDSTONE_STAIRS);
            int y = DEN.sill();
            Paint egg = stones(level, chunk, Mix.of(Blocks.CALCITE));
            for (int side : new int[] {-1, 1}) {
                limb(chunk, egg, new double[] {C + side * 4, y + 0.5, S + 13, 1.5}, new double[] {C + side * 4, y + 1.5, S + 13, 1.2});
            }
            limb(chunk, egg, new double[] {C, y + 1, S + 13, 2}, new double[] {C, y + 1, S + 13, 2});
            for (int side : new int[] {-1, 1}) {
                // The shell of the middle egg has a crack, and it glows.
                put(level, chunk, Blocks.OCHRE_FROGLIGHT, C + (side < 0 ? 0 : 1), y + (side < 0 ? 1 : 2), S + 11);
                put(level, chunk, Blocks.LANTERN, C + side * 7, y, S + 11);
            }
        }

        /** A plate has broken in. Light and roots come through. */
        private void hole(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C + 3; x <= C + 11; x++) {
                for (int z = S - 3; z <= S + 6; z++) {
                    double away = Math.hypot(x - C - 7, z - S - 1.5) + 0.8 * noise(x, z, 3, 62);
                    if (away > 3.2 || !isHere(chunk, x, z)) {
                        continue;
                    }
                    for (int y = DEN.ceiling(x, z); y < 20; y++) {
                        put(level, chunk, Blocks.AIR, x, y, z);
                    }
                    put(level, chunk, look.moss, x, FLOOR - 1, z);
                    put(level, chunk, look.carpet, x, FLOOR, z);
                }
            }
        }
    }
}

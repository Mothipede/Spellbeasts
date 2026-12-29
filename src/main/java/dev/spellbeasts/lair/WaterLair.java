package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * The stone head of a forgotten sea king looks out of a reef, up to its beard in the water. One swims or rows into its mouth. The
 * throat bends, and behind it lies a grotto whose roof has fallen in: a lagoon with dry ledges round it, a rock arch over it with
 * the anchor of the ship that broke on the reef. Under the open sky the Stormheron can call its lightning.
 *
 * <p>The door is at the height of the sea, whatever the depth: the reef goes down to the bed by itself.
 */
final class WaterLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_water", Piece::new);

    WaterLair() {
        super("water", BeastGroup.WATER);
    }

    @Override
    protected OptionalInt height(Site site) {
        int sea = site.seaLevel();
        // Water in front of the mouth, and behind it neither a trench nor a mountain.
        for (int in : new int[] {-3, -9}) {
            int bed = site.ground(0, in);
            if (bed >= sea || bed < sea - Piece.DEEPEST) {
                return OptionalInt.empty();
            }
        }
        for (int[] at : new int[][] {{0, 34}, {-20, 28}, {20, 28}, {0, 54}}) {
            int ground = site.ground(at[0], at[1]);
            if (ground < sea - Piece.DEEPEST || ground > sea + 9) {
                return OptionalInt.empty();
            }
        }
        return OptionalInt.of(sea);
    }

    @Override
    protected int tries() {
        return 8;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        return List.of(new Piece(door, ahead, biome.is(Biomes.WARM_OCEAN) || biome.is(Biomes.LUKEWARM_OCEAN) || biome.is(Biomes.DEEP_LUKEWARM_OCEAN)));
    }

    static final class Piece extends WildPiece {
        private static final LairPiece.Mix DEEP = LairPiece.Mix.of(Blocks.STONE, Blocks.ANDESITE, Blocks.TUFF, Blocks.COBBLESTONE);
        /** Where the waves wash over it. */
        private static final LairPiece.Mix WASHED = LairPiece.Mix.of(Blocks.TUFF, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.PRISMARINE);
        private static final LairPiece.Mix LOWER = LairPiece.Mix.of(Blocks.TUFF, Blocks.ANDESITE, Blocks.COBBLED_DEEPSLATE);
        private static final LairPiece.Mix UPPER = LairPiece.Mix.of(Blocks.ANDESITE, Blocks.STONE, Blocks.TUFF);
        private static final LairPiece.Mix FLOOR = LairPiece.Mix.of(Blocks.GRAVEL, Blocks.TUFF, Blocks.MOSSY_COBBLESTONE, Blocks.GRAVEL);
        private static final LairPiece.Mix REEF = LairPiece.Mix.of(Blocks.TUBE_CORAL_BLOCK, Blocks.BRAIN_CORAL_BLOCK, Blocks.FIRE_CORAL_BLOCK, Blocks.HORN_CORAL_BLOCK, Blocks.PRISMARINE);
        private static final LairPiece.Mix WORN = LairPiece.Mix.of(Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE, Blocks.DARK_PRISMARINE);
        // The head: light, so that it stands out from the reef.
        private static final LairPiece.Mix FACE = LairPiece.Mix.of(Blocks.SMOOTH_STONE, Blocks.POLISHED_ANDESITE, Blocks.STONE, Blocks.STONE_BRICKS);
        private static final LairPiece.Mix CHIN = LairPiece.Mix.of(Blocks.STONE, Blocks.POLISHED_ANDESITE, Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_STONE_BRICKS);
        private static final LairPiece.Mix PLANKS = LairPiece.Mix.of(Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.MUD);

        static final int DEEPEST = 44;
        /** The middle, across. */
        private static final int C = 28;
        /** Where the mouth is. */
        private static final int DOOR = 14;
        /** The middle of the grotto. */
        private static final int MID = 48;
        private static final int LENGTH = 74;
        /** From the lips to the grotto. */
        private static final double[][] THROAT = {{C, DOOR}, {C, DOOR + 14}, {C + 9, 33}, {C + 8, 39}};
        /** The middle of the lagoon. */
        private static final int POOL_X = C - 3;
        private static final int POOL_Z = MID + 1;
        /** The middle of the head, along the way in. */
        private static final int HEAD = DOOR + 7;
        private static final double[][] HALF_WIDTH = {{-10, 4}, {-5, 5.5}, {0, 7}, {6, 8.2}, {11, 8.2}, {15, 7.2}, {18, 5}, {19, 3.5}};
        private static final double[][] HALF_DEPTH = {{-10, 4}, {-4, 6}, {0, 7}, {11, 7.5}, {15, 7}, {18, 5}, {19, 3.5}};
        private static final int CROWN = 14;

        private final boolean isWarm;

        Piece(BlockPos door, Direction ahead, boolean isWarm) {
            super(PIECE, door, ahead, C, C, DEEPEST + 2, 28, DOOR, LENGTH - DOOR);
            this.isWarm = isWarm;
        }

        Piece(CompoundTag tag) {
            super(PIECE, tag);
            isWarm = tag.getBooleanOr("Warm", false);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putBoolean("Warm", isWarm);
        }

        @Override
        public BlockPos entrance() {
            return new BlockPos(C, 0, DOOR - 2);
        }

        /** In the lagoon. Those that don't swim come up by themselves. */
        @Override
        public BlockPos home() {
            return new BlockPos(POOL_X, -2, POOL_Z);
        }

        @Override
        public int homeRadius() {
            return 15;
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            rock(level, chunk);
            head(level, chunk);
            throat(level, chunk);
            grotto(level, chunk);
            shrine(level, chunk);
            arch(level, chunk);
            beach(level, chunk);
            wreck(level, chunk);
        }

        // The reef

        /** Distance from the middle of the grotto, with bays and spurs. */
        private double fromMiddle(int x, int z) {
            return Math.hypot(x - C, z - MID) + 3.2 * (noise(x, z, 6, 31) - 0.5);
        }

        /** The height of the reef in this column, wherever the land is. */
        private double top(int x, int z) {
            double out = Math.hypot(x - C, z - MID) - 17 + 5 * (noise(x, z, 6, 32) - 0.5);
            double crest = 7 + 7 * noise(x, z, 7, 33) + 4 * Math.clamp((z - MID) / 14.0, -1, 1);
            double top = out <= 0 ? crest : crest - out * (crest + 3) / 6;
            if (out > 6) {
                top = -3 - (out - 6) * 5;
            }
            // In slabs, like rock that the sea has split.
            if (top > 0) {
                double part = top / 3 - Math.floor(top / 3);
                top = 3 * (Math.floor(top / 3) + Math.max(0, (part - 0.65) / 0.35));
            }
            // A back of rock over the throat, the ground that the head stands on, a shoal under the wreck and single rocks.
            if (z >= DOOR + 8) {
                top = Math.max(top, 8 - 1.7 * Math.max(0, fromLine(THROAT, x, z) - 4));
            }
            top = Math.max(top, mound(x, z, C, HEAD + 1, 8, -1));
            top = Math.max(top, mound(x, z, 8, 20, 4, -3));
            top = Math.max(top, mound(x, z, 5, 38, 2.5, 5));
            top = Math.max(top, mound(x, z, 50, 24, 2.2, 8));
            top = Math.max(top, mound(x, z, 47, 20, 1.6, 3));
            top = Math.max(top, mound(x, z, 40, 9, 1.5, 1));
            return Math.max(top, mound(x, z, 17, 5, 1.4, 1));
        }

        private double mound(int x, int z, int middleX, int middleZ, double radius, double top) {
            double out = Math.hypot(x - middleX, z - middleZ) - radius + 1.5 * (noise(x, z, 3, 34) - 0.5);
            return top - (out > 0 ? 3.5 * out : -0.4 * out);
        }

        private void rock(WorldGenLevel level, BoundingBox chunk) {
            for (int x = 0; x <= 2 * C; x++) {
                for (int z = 0; z <= LENGTH; z++) {
                    int ground = ground(x, z);
                    if (ground == ELSEWHERE) {
                        continue;
                    }
                    int top = (int) Math.round(top(x, z));
                    for (int y = Math.max(ground - 2, -DEEPEST); y < top; y++) {
                        // The layers are a little tilted.
                        int layer = Math.floorDiv(y + Math.floorDiv(x, 9) + Math.floorDiv(z, 14), 3);
                        mix(level, chunk, y < -3 ? DEEP : y < 2 ? WASHED : Math.floorMod(layer, 2) == 0 ? LOWER : UPPER, x, y, z);
                    }
                    if (top <= ground) {
                        continue;
                    }
                    double growth = noise(x, z, 4, 35);
                    boolean isLevel = Math.min(Math.min(top(x - 1, z), top(x + 1, z)), Math.min(top(x, z - 1), top(x, z + 1))) > top - 1.6;
                    if (top > 2 && growth > 0.6 && isLevel) {
                        put(level, chunk, growth > 0.78 ? Blocks.GRASS_BLOCK : Blocks.MOSS_BLOCK, x, top - 1, z);
                        if (chance(x, 36, z, 4) == 0) {
                            put(level, chunk, growth > 0.78 ? Blocks.SHORT_GRASS : Blocks.MOSS_CARPET, x, top, z);
                        }
                    } else if (top < -1 && top > -16 && growth > (isWarm ? 0.45 : 0.75)) {
                        mix(level, chunk, isWarm ? REEF : WORN, x, top - 1, z);
                        if (chance(x, 37, z, 7) == 0) {
                            put(level, chunk, pickles(1 + chance(x, 38, z, 4)), x, top, z);
                        }
                    }
                }
            }
        }

        private static BlockState pickles(int count) {
            return Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, count);
        }

        // The head

        /** It leans to one side, more and more towards the top. */
        private static int lean(int y) {
            return y <= 5 ? 0 : (y - 5) / 5;
        }

        /** Where the face begins at this place of it, or a large number beside it. */
        private static int front(int across, int y) {
            double side = Math.abs(across) / curve(HALF_WIDTH, y);
            return side > 1 ? 99 : (int) Math.round(HEAD - curve(HALF_DEPTH, y) * Math.pow(1 - Math.pow(side, 2.6), 1 / 2.6));
        }

        /** A piece of the skull has broken off on the right. */
        private static boolean isBroken(int across, int y) {
            return y > 9 && y + 1.35 * across > 19.5;
        }

        private void head(WorldGenLevel level, BoundingBox chunk) {
            for (int y = -10; y <= 18; y++) {
                double halfWidth = curve(HALF_WIDTH, y);
                double halfDepth = curve(HALF_DEPTH, y);
                for (int across = -9; across <= 9; across++) {
                    int x = C + across - lean(y);
                    if (isBroken(across, y)) {
                        continue;
                    }
                    int front = front(across, y);
                    for (int z = HEAD - 8; z <= HEAD + 8; z++) {
                        double back = Math.pow(Math.abs(across) / halfWidth, 2.6) + Math.pow(Math.max(0, z - HEAD) / halfDepth, 2.6);
                        if (z >= front && back <= 1) {
                            mix(level, chunk, y < 4 ? CHIN : FACE, x, y, z);
                        }
                    }
                    if (front < 99) {
                        feature(level, chunk, x, y, across, front);
                    }
                }
            }
            hair(level, chunk);
            crown(level, chunk);
            // What broke off lies in the water before it.
            ball(level, chunk, FACE, C + 13, -1, DOOR + 1, 2.3);
            ball(level, chunk, FACE, C + 15, 0, DOOR + 5, 1.6);
        }

        /** Nose, brows, eyes, cheeks and beard: how far each stands out of the face or goes into it. */
        private void feature(WorldGenLevel level, BoundingBox chunk, int x, int y, int across, int front) {
            int side = Math.abs(across);
            int brow = (int) Math.round(9.6 + side * 0.45);
            int out = 0;
            if (side <= 1 && y >= 5 && y <= 11) {
                out = new int[] {2, 3, 3, 2, 2, 1, 1}[y - 5];
            } else if (side == 2 && (y == 5 || y == 6)) {
                out = 1;
            } else if (side >= 1 && side <= 7 && (y == brow || y == brow + 1)) {
                out = y == brow ? 2 : 1;
            } else if (side >= 4 && side <= 6 && y >= 6 && y <= 7) {
                out = 1;
            }
            for (int i = 1; i <= out; i++) {
                mix(level, chunk, FACE, x, y, front - i);
            }
            // The eyes lie deep, and one of them still shines.
            if (side >= 3 && side <= 5 && y >= brow - 2 && y < brow) {
                put(level, chunk, Blocks.AIR, x, y, front);
                put(level, chunk, side == 4 && across < 0 && y == brow - 1 ? Blocks.SEA_LANTERN : Blocks.CONCRETE.black(), x, y, front + 1);
            }
            // The moustache hangs down beside the mouth, and the beard into the water.
            int lip = side <= 3 ? 4 : side <= 5 ? 3 : 2;
            if (side >= 1 && side <= 7 && (y == lip || y == lip - 1 && side > 3)) {
                for (int i = 1; i <= 2; i++) {
                    put(level, chunk, i == 2 ? Blocks.PRISMARINE_BRICKS : Blocks.DARK_PRISMARINE, x, y, front - i);
                }
            }
            if (side >= 3 && y < lip && y >= -9 + (side * 5 + (across < 0 ? 2 : 0)) % 4) {
                int strand = Math.floorMod(across, 3);
                Block color = strand == 0 ? Blocks.DARK_PRISMARINE : strand == 1 ? Blocks.PRISMARINE_BRICKS : Blocks.PRISMARINE;
                for (int i = 0; i <= (strand == 0 ? 2 : 1); i++) {
                    put(level, chunk, color, x, y, front - i);
                }
            }
            if (side <= 2 && y < 0) {
                // Between the two halves of the beard one gets up to the mouth.
                for (int z = DOOR - 3 + Math.max(0, -y - 2) / 2; z <= front; z++) {
                    mix(level, chunk, WORN, x, y, z);
                }
            }
        }

        private void hair(WorldGenLevel level, BoundingBox chunk) {
            for (int side : new int[] {-1, 1}) {
                for (int z = HEAD - 3; z <= HEAD + 6; z++) {
                    int strand = z - HEAD + 3;
                    int end = -6 + strand * 5 % 4 + (side > 0 ? 1 : 0);
                    for (int y = end; y < CROWN; y++) {
                        if (isBroken(side * 8, y)) {
                            continue;
                        }
                        double part = Math.max(0, 1 - Math.pow(Math.abs(z - HEAD) / curve(HALF_DEPTH, y), 2.6));
                        int across = (int) Math.round(curve(HALF_WIDTH, y) * Math.pow(part, 1 / 2.6));
                        Block color = strand % 3 == 0 ? Blocks.DARK_PRISMARINE : strand % 3 == 1 ? Blocks.PRISMARINE : Blocks.PRISMARINE_BRICKS;
                        for (int i = 0; i <= (strand % 3 == 0 ? 2 : 1); i++) {
                            put(level, chunk, color, C + side * (across + i) - lean(y), y, z);
                        }
                    }
                }
            }
        }

        private void crown(WorldGenLevel level, BoundingBox chunk) {
            for (int step = 0; step < 72; step++) {
                double angle = Math.toRadians(step * 5);
                double sin = Math.sin(angle);
                double cos = Math.cos(angle);
                int across = (int) Math.round(Math.signum(sin) * Math.pow(Math.abs(sin), 0.77) * 8.6);
                int z = HEAD - (int) Math.round(Math.signum(cos) * Math.pow(Math.abs(cos), 0.77) * 8.2);
                int height = step % 6 == 0 ? 3 + step / 6 % 3 : 1;
                for (int y = CROWN; y <= CROWN + height; y++) {
                    if (!isBroken(across, y - 1)) {
                        boolean isGem = step % 6 == 3 && y == CROWN;
                        put(level, chunk, isGem ? Blocks.CHISELED_COPPER.waxed().oxidized() : Blocks.CUT_COPPER.waxed().oxidized(), C + across - lean(CROWN), y, z);
                    }
                }
                if (height > 1 && !isBroken(across, CROWN + height)) {
                    put(level, chunk, Blocks.CUT_COPPER_SLAB.waxed().oxidized(), C + across - lean(CROWN), CROWN + height + 1, z);
                }
            }
        }

        // The way in

        private void throat(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 7; x <= C + 15; x++) {
                for (int z = HEAD + 6; z <= 41; z++) {
                    if (fromLine(THROAT, x, z) < 5 && fromMiddle(x, z) > reach(5)) {
                        mix(level, chunk, LOWER, x, 0, z, x, Math.min(6, ground(x, z) - 1), z);
                    }
                }
            }
            for (int x = C - 4; x <= C + 13; x++) {
                for (int z = DOOR - 3; z <= 41; z++) {
                    if (!isHere(chunk, x, z)) {
                        continue;
                    }
                    double off = fromLine(THROAT, x, z);
                    boolean isHead = z < HEAD + 6;
                    if (isHead ? Math.abs(x - C) > 2 : off > 2.8 + 0.6 * (noise(x, z, 3, 39) - 0.5)) {
                        continue;
                    }
                    for (int y = 0; y <= (z < DOOR + 1 ? 2 : isHead ? 3 : off < 1.3 ? 5 : off < 2.2 ? 4 : 2); y++) {
                        put(level, chunk, Blocks.AIR, x, y, z);
                    }
                    mix(level, chunk, isHead ? WORN : FLOOR, x, -1, z);
                    if (!isHead && noise(x, z, 3, 40) > 0.6 && off < 2) {
                        put(level, chunk, Blocks.WATER, x, -1, z);
                        mix(level, chunk, WASHED, x, -2, z);
                    }
                }
            }
            // Teeth, worn round.
            for (int across = -2; across <= 2; across++) {
                if (across != 1) {
                    put(level, chunk, upperSlab(Blocks.POLISHED_DIORITE_SLAB), C + across, 3, DOOR + 1);
                }
            }
            for (int side : new int[] {-1, 1}) {
                put(level, chunk, Blocks.PRISMARINE_WALL, C + side * 2, 0, DOOR - 2);
                put(level, chunk, Blocks.PRISMARINE_BRICK_SLAB, C + side * 2, 0, DOOR - 3);
            }
            put(level, chunk, Blocks.LANTERN, C - 2, 1, DOOR - 2);
            hang(level, chunk, Blocks.LANTERN, C + 5, 4, 31);
            put(level, chunk, Blocks.IRON_CHAIN, C + 5, 5, 31);
        }

        // The grotto

        /** Half its width at this height. The ledges run back under the rock, and further up it opens towards the sky. */
        private static double reach(int y) {
            return y <= 5 ? 14 - 0.45 * y : 11.75 + 0.3 * (y - 5);
        }

        /** The height of the ground in there: 0 is dry, and below that there is water. */
        private int bed(int x, int z) {
            if (Math.hypot(x - C + 9, z - MID - 6) < 1.9 || Math.hypot(x - C - 1.5, z - MID + 5) < 2.1 || Math.hypot(x - C - 4, z - MID - 5) < 1.7) {
                return 0;
            }
            double part = Math.hypot((x - POOL_X) / 9.8, (z - POOL_Z) / 9.2) + 0.3 * (noise(x, z, 4, 41) - 0.5);
            // Shallow for a good way in, so that one can wade.
            return part >= 1 ? 0 : part > 0.55 ? -1 : part > 0.38 ? -2 : -3;
        }

        private void grotto(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 17; x <= C + 17; x++) {
                for (int z = MID - 17; z <= MID + 17; z++) {
                    int ground = ground(x, z);
                    if (ground == ELSEWHERE) {
                        continue;
                    }
                    double off = fromMiddle(x, z);
                    int top = Math.max(ground, (int) Math.round(top(x, z)) + 1);
                    int ceiling = -1;
                    for (int y = 0; y <= top; y++) {
                        if (off < reach(y)) {
                            put(level, chunk, Blocks.AIR, x, y, z);
                            ceiling = y + 1;
                        } else if (off < reach(y) + 2.5 && y < ground) {
                            // In a river bank it is dug into the earth.
                            mix(level, chunk, LOWER, x, y, z);
                        }
                    }
                    if (off >= reach(0)) {
                        continue;
                    }
                    int bed = bed(x, z);
                    for (int y = -7; y < bed; y++) {
                        mix(level, chunk, y == bed - 1 ? FLOOR : WASHED, x, y, z);
                    }
                    for (int y = bed; y < 0; y++) {
                        put(level, chunk, Blocks.WATER, x, y, z);
                    }
                    if (bed < -1 && chance(x, 42, z, 9) == 0) {
                        put(level, chunk, chance(x, 43, z, 2) == 0 ? pickles(1 + chance(x, 44, z, 4)) : Blocks.SEAGRASS.defaultBlockState(), x, bed, z);
                    } else if (bed < -2 && chance(x, 45, z, 14) == 0) {
                        put(level, chunk, Blocks.SEA_LANTERN, x, bed - 1, z);
                    }
                    if (off > 11.5 && ceiling > 1 && ceiling <= 5 && chance(x, 46, z, 6) == 0 && isHere(chunk, x, z)
                            && getBlock(level, x, ceiling, z, chunk).isSolid()) {
                        put(level, chunk, Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.UP), true), x, ceiling - 1, z);
                    }
                }
            }
        }

        /** What the ones who built the head prayed to. The sea has taken it back, all but the offerings. */
        private void shrine(WorldGenLevel level, BoundingBox chunk) {
            mix(level, chunk, WORN, C - 4, -2, MID + 8, C + 4, -1, MID + 14);
            mix(level, chunk, WASHED, C - 5, 0, MID + 12, C + 5, 7, MID + 15);
            generateAirBox(level, chunk, C - 4, 0, MID + 8, C + 4, 5, MID + 12);
            mix(level, chunk, WORN, C - 2, 0, MID + 10, C + 2, 0, MID + 12);
            for (int x = C - 2; x <= C + 2; x++) {
                stair(level, chunk, Blocks.PRISMARINE_BRICK_STAIRS, AHEAD, Half.BOTTOM, x, 0, MID + 9);
            }
            // Three niches in the wall behind it.
            for (int across = -3; across <= 3; across++) {
                boolean isRib = across % 2 != 0;
                for (int y = 1; y <= 4; y++) {
                    put(level, chunk, isRib ? Blocks.DARK_PRISMARINE : y == 4 ? Blocks.SEA_LANTERN : Blocks.PRISMARINE_BRICKS, C + across, y, MID + 13);
                    if (isRib && y < 4) {
                        put(level, chunk, Blocks.PRISMARINE_WALL, C + across, y, MID + 12);
                    }
                }
                stair(level, chunk, Blocks.DARK_PRISMARINE_STAIRS, AHEAD, Half.TOP, C + across, 5, MID + 12);
            }
            loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), Lairs.LOOT, C, 1, MID + 11);
            // One pillar carries its lightning rod still, the other has fallen over. The rod sends the heron's bolt back.
            fill(level, chunk, Blocks.PRISMARINE_BRICKS, C - 5, 0, MID + 8, C - 5, 2, MID + 8);
            ledge(level, chunk, Blocks.PRISMARINE_BRICK_STAIRS, Half.BOTTOM, false, 0, C - 6, MID + 7, C - 4, MID + 9);
            put(level, chunk, Blocks.CUT_COPPER.waxed().oxidized(), C - 5, 3, MID + 8);
            put(level, chunk, Blocks.LIGHTNING_ROD.waxed().oxidized(), C - 5, 4, MID + 8);
            fill(level, chunk, Blocks.PRISMARINE_BRICKS, C + 5, 0, MID + 9, C + 5, 0, MID + 9);
            for (int i = 0; i < 4; i++) {
                put(level, chunk, i == 3 ? Blocks.CUT_COPPER.waxed().oxidized() : Blocks.PRISMARINE_BRICKS, C + 7 + i / 2, 0, MID + 7 - i);
            }
            skull(level, chunk, C + 3, 0, MID + 10, 6);
        }

        /** Rock that spans the whole grotto. From far away one sees the head before it. */
        private void arch(WorldGenLevel level, BoundingBox chunk) {
            for (int i = -40; i <= 40; i++) {
                double part = i / 40.0;
                double y = 4 + 18 * Math.pow(1 - part * part, 0.62) + 1.5 * part;
                ball(level, chunk, y > 14 ? UPPER : LOWER, C + 18.5 * part, y, MID - 1 + 5 * part, 1.6 + 1.6 * part * part);
            }
            for (int i = -7; i <= 7; i++) {
                double part = i / 10.0;
                int x = C + (int) Math.round(18.5 * part);
                int z = MID - 1 + (int) Math.round(5 * part);
                int under = (int) Math.floor(4 + 18 * Math.pow(1 - part * part, 0.62) + 1.5 * part - 1.6 - 1.6 * part * part);
                if (i != -3 && chance(i, 47, 0, 3) > 0) {
                    int length = 1 + chance(i, 48, 0, 4);
                    for (int y = under + 1; y > under + 1 - length - 1; y--) {
                        put(level, chunk, y == under + 1 ? Blocks.MOSS_BLOCK : Blocks.PALE_HANGING_MOSS, x, y, z);
                    }
                }
            }
            anchor(level, chunk, C - 6, 20, MID - 3);
        }

        /** Hangs from the arch by its chain. */
        private void anchor(WorldGenLevel level, BoundingBox chunk, int x, int top, int z) {
            fill(level, chunk, Blocks.IRON_CHAIN, x, top - 6, z, x, top, z);
            fill(level, chunk, Blocks.POLISHED_BLACKSTONE_WALL, x, top - 11, z, x, top - 7, z);
            for (int side : new int[] {-1, 1}) {
                put(level, chunk, Blocks.POLISHED_BLACKSTONE_SLAB, x + side, top - 7, z);
                stair(level, chunk, Blocks.POLISHED_BLACKSTONE_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, Half.TOP, x + side, top - 12, z);
                put(level, chunk, Blocks.POLISHED_BLACKSTONE, x + side * 2, top - 11, z);
                put(level, chunk, Blocks.POLISHED_BLACKSTONE_WALL, x + side * 3, top - 10, z);
                put(level, chunk, Blocks.POLISHED_BLACKSTONE_WALL, x + side * 2, top - 10, z);
            }
            put(level, chunk, Blocks.POLISHED_BLACKSTONE, x, top - 12, z);
        }

        /** Where one comes out of the throat: somebody has lived here for a while. */
        private void beach(WorldGenLevel level, BoundingBox chunk) {
            put(level, chunk, Blocks.CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false), C + 11, 0, MID - 2);
            put(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z), C + 12, 0, MID + 1);
            put(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z), C + 12, 0, MID);
            put(level, chunk, Blocks.BARREL, C + 12, 0, MID - 4);
            skull(level, chunk, C + 11, 0, MID + 1, 11);
            put(level, chunk, Blocks.LANTERN, C + 12, 1, MID - 4);
            // Half a boat, keel up.
            for (int i = 0; i < 4; i++) {
                stair(level, chunk, Blocks.SPRUCE_STAIRS, Direction.EAST, Half.BOTTOM, C - 12, 0, MID - 3 + i);
                if (i > 0) {
                    stair(level, chunk, Blocks.SPRUCE_STAIRS, Direction.WEST, Half.BOTTOM, C - 11, 0, MID - 3 + i);
                }
            }
        }

        // The ship

        /** Its bow points up out of the water, the stern is gone, and between the ribs one looks inside. */
        private void wreck(WorldGenLevel level, BoundingBox chunk) {
            int middle = 8;
            for (int along = 0; along <= 19; along++) {
                int z = 7 + along;
                int keel = (int) Math.round(-2.6 + Math.max(0, 7 - along) * 0.75 + (8 - along) * 0.12);
                double half = 3.9 * Math.min(1, Math.sqrt((along + 0.3) / 7));
                double cut = along < 11 ? 6 : 6 - (along - 10) * 0.7;
                for (int up = 0; up <= 6; up++) {
                    int lean = (int) Math.round(up * 0.35);
                    double here = half * Math.sqrt(Math.min(1, (up + 0.5) / 3.2));
                    boolean isRib = along % 3 == 0;
                    if (up > cut && !(isRib && up <= 5)) {
                        continue;
                    }
                    int side = (int) Math.round(here);
                    for (int across = -side; across <= side; across++) {
                        boolean isShell = Math.abs(across) == side || up == 0;
                        // The next layer lies further out, so that nothing hangs by a corner alone.
                        boolean isDeck = up == 4 && along > 1 && along < 10 && !(across > 0 && along > 5 && along < 9);
                        if (isShell) {
                            if (isRib) {
                                put(level, chunk, log(Blocks.STRIPPED_DARK_OAK_LOG, up == 0 ? Direction.Axis.X : Direction.Axis.Y), middle + across - lean, keel + up, z);
                            } else if (!(across > 0 && along >= 7 && along <= 8 && up >= 2 && up <= 3)) {
                                mix(level, chunk, PLANKS, middle + across - lean, keel + up, z);
                            }
                        } else if (isDeck) {
                            put(level, chunk, Blocks.SPRUCE_PLANKS, middle + across - lean, keel + up, z);
                        }
                    }
                    if (up == 6 && along % 2 == 0) {
                        // The ends of the ribs stand up over the side.
                        put(level, chunk, log(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Y), middle - side - lean, keel + 7, z);
                    }
                }
            }
            // The bowsprit and the mast, which leans on nothing any more.
            beam(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z), middle - 2, 8, 8, middle - 3, 10, 3);
            beam(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y), middle, -1, 16, middle - 4, 16, 19);
            beam(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X), middle - 7, 12, 18, middle + 3, 10, 18);
            // Rags of the sail.
            int[] rags = {5, 6, 4, 5, 3, 0, 2, 4, 3, 1};
            for (int i = 0; i < rags.length; i++) {
                int x = middle - 6 + i;
                int yard = (int) Math.round(12 - 2 * (i + 1) / 10.0);
                for (int down = 1; down <= rags[i]; down++) {
                    put(level, chunk, chance(x, down / 2, 49, 3) == 0 ? Blocks.WOOL.lightGray() : Blocks.WOOL.white(), x, yard - down, down > 1 && down < 5 ? 17 : 18);
                }
            }
        }
    }
}

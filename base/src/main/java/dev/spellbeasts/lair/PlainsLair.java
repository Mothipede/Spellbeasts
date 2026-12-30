package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * The long barrow of a king. Somebody has driven a sword as high as a tower through its roof, down into the tomb. One comes past
 * standing stones to a front of huge slabs. The way in bends round a carved stone and leads down to a round hall under a dome with
 * ribs of cut stone. The dead lie in shelves in its wall, and the light falls in along the blade.
 */
final class PlainsLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_plains", Piece::new);

    PlainsLair() {
        super("plains", BeastGroup.PLAINS);
    }

    @Override
    protected OptionalInt height(Site site) {
        return site.level(-14, -12, 14, 52, 7);
    }

    @Override
    protected int tries() {
        return 10;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        return List.of(new Piece(door, ahead, biome.is(BiomeTags.IS_SAVANNA)));
    }

    /**
     * @param slab the huge stones, which nobody has cut
     * @param wall smaller stones between them
     */
    private record Stone(LairPiece.Mix slab, LairPiece.Mix wall, LairPiece.Mix trodden, LairPiece.Mix floor, Block cut, Block carved, Block stairs, Block half,
            Block edge, Block cap) {
        static final Stone GREY = new Stone(
                LairPiece.Mix.of(Blocks.STONE),
                LairPiece.Mix.of(Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE),
                LairPiece.Mix.of(Blocks.DIRT_PATH, Blocks.GRAVEL, Blocks.PACKED_MUD, Blocks.DIRT_PATH),
                LairPiece.Mix.of(Blocks.STONE_BRICKS, Blocks.GRAVEL, Blocks.CRACKED_STONE_BRICKS, Blocks.PACKED_MUD, Blocks.MOSSY_STONE_BRICKS),
                Blocks.POLISHED_ANDESITE, Blocks.CHISELED_STONE_BRICKS, Blocks.COBBLESTONE_STAIRS, Blocks.COBBLESTONE_SLAB,
                Blocks.STONE_STAIRS, Blocks.STONE_SLAB);
        static final Stone BROWN = new Stone(
                LairPiece.Mix.of(Blocks.POLISHED_GRANITE),
                LairPiece.Mix.of(Blocks.PACKED_MUD, Blocks.GRANITE, Blocks.MUD_BRICKS, Blocks.GRANITE),
                LairPiece.Mix.of(Blocks.DIRT_PATH, Blocks.PACKED_MUD, Blocks.GRAVEL, Blocks.DIRT_PATH),
                LairPiece.Mix.of(Blocks.MUD_BRICKS, Blocks.PACKED_MUD, Blocks.POLISHED_GRANITE, Blocks.GRAVEL),
                Blocks.POLISHED_GRANITE, Blocks.PACKED_MUD, Blocks.GRANITE_STAIRS, Blocks.GRANITE_SLAB,
                Blocks.POLISHED_GRANITE_STAIRS, Blocks.POLISHED_GRANITE_SLAB);
    }

    static final class Piece extends LandPiece {
        private static final int C = 26;
        /** The front of the barrow. */
        private static final int D = 20;
        private static final int LENGTH = 87;
        /** Where the barrow has the height of the land again. */
        private static final int END = 78;
        private static final int FLOOR = -7;
        /** From here on the floor lies too high to climb: there is the tomb. */
        private static final int TOMB = D + 46;
        private static final Arena HALL = new Arena(C, FLOOR, D + 35, 13, 15, 5, 10, TOMB);
        private static final int SWORD = TOMB + 1;
        private static final int GUARD = 19;
        private static final Way PASSAGE = new Way(2.5, 4, new double[][] {{C, 0, D - 1}, {C, 0, D + 7}, {C - 9, -3.5, D + 10}, {C - 10, FLOOR, D + 17},
                {C - 6, FLOOR, D + 25}});
        private static final Way TRAIL = new Way(1.8, 0, new double[][] {{C - 9, 0, 0}, {C - 6, 0, 8}, {C, 0, 15}, {C, 0, D}});

        private static final Layout LAYOUT = new Layout(C, C, -FLOOR + 4, 30, D, LENGTH - D,
                new BlockPos(C, 0, D - 4), new BlockPos(C, FLOOR, D + 33), 15);

        private final boolean isSavanna;
        private final Stone stone;

        Piece(BlockPos door, Direction ahead, boolean isSavanna) {
            super(PIECE, LAYOUT, door, ahead);
            this.isSavanna = isSavanna;
            stone = isSavanna ? Stone.BROWN : Stone.GREY;
        }

        Piece(CompoundTag tag) {
            super(PIECE, LAYOUT, tag);
            isSavanna = tag.getBooleanOr("Savanna", false);
            stone = isSavanna ? Stone.BROWN : Stone.GREY;
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putBoolean("Savanna", isSavanna);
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
            trail(level, chunk, stone.trodden, TRAIL);
            avenue(level, chunk);
            shells(level, chunk);
            front(level, chunk);
            wayHollow(level, chunk, stone.floor, stone.half, PASSAGE, stone.cut.defaultBlockState());
            passage(level, chunk);
            hall(level, chunk);
            graves(level, chunk);
            tomb(level, chunk);
            crack(level, chunk);
            sword(level, chunk);
            camp(level, chunk);
        }

        // The land

        /** Where the barrow begins: its front is bent like the horns of a bull. */
        private static int frontAt(int x) {
            return D + 1 - (int) (6 * Mth.square(Math.max(0, Math.abs(x - C) - 3) / 11.0));
        }

        @Override
        protected int top(int x, int z) {
            int ground = ground(x, z);
            if (ground == ELSEWHERE) {
                return ELSEWHERE;
            }
            // Level in front of the door, and more and more like the land was further away from it.
            double away = z <= D + 2 ? away(x, z, C - 7, 9, C + 7, D + 8) : Integer.MAX_VALUE;
            int top = (int) Math.clamp(ground, -away * 0.6, away * 0.6);
            int front = frontAt(x);
            if (z > front) {
                double along = Math.min(1, (z - front) / 40.0);
                double wide = Mth.lerp(along, 15.5, 18);
                double end = Math.max(0, z - END + 14) / 14.0;
                double fromMiddle = Math.hypot((x - C) / wide, end);
                if (fromMiddle < 1) {
                    top = Math.max(top, (int) Math.round(Mth.lerp(along, 9.4, 7.4) * Math.pow(1 - fromMiddle * fromMiddle, 0.55) + 1.4 * noise(x, z, 4, 1) - 0.7));
                } else {
                    // Where the land is lower, the barrow runs out gently.
                    top = Math.max(top, (int) Math.round(-0.75 * (fromMiddle - 1) * wide + 0.8 * noise(x, z, 4, 1) - 0.7));
                }
            }
            return top;
        }

        /** Stones along the way, two by two and higher towards the door. One has fallen. */
        private void avenue(WorldGenLevel level, BoundingBox chunk) {
            for (int pair = 0; pair < 3; pair++) {
                menhir(level, chunk, C - 12 + pair, 1 + 6 * pair, 3 + pair);
                menhir(level, chunk, C + 11 - pair, 1 + 6 * pair, pair == 1 ? 0 : 3 + pair);
            }
            limb(chunk, stones(level, chunk, stone.slab), new double[] {C + 9, 0, 9, 0.9}, new double[] {C + 6, 0, 13, 0.7});
        }

        /** It stands on a wider foot, and goes deep down, whatever the land is like. */
        private void menhir(WorldGenLevel level, BoundingBox chunk, int x, int z, int height) {
            for (int side = 0; side <= 1; side++) {
                fill(level, chunk, stone.slab.main(), x + side, -4, z, x + side, height, z + 1);
                Direction in = side == 0 ? Direction.EAST : Direction.WEST;
                for (int atZ = z; atZ <= z + 1; atZ++) {
                    stair(level, chunk, stone.edge, in, Half.BOTTOM, x + side, height + 1, atZ);
                    if (height > 0) {
                        put(level, chunk, stone.carved, x + side, height - 1, atZ);
                        stair(level, chunk, stone.edge, in, Half.BOTTOM, x - 1 + 3 * side, 0, atZ);
                    }
                }
            }
        }

        // The front

        /** All the rock and masonry, which the rooms are then cut out of. */
        private void shells(WorldGenLevel level, BoundingBox chunk) {
            wayShell(level, chunk, stone.wall, PASSAGE, 2);
            HALL.shell(this, level, chunk, stone.wall, 3, (x, z) -> top(x, z) - 1);
        }

        /** A door of huge stones, with the crown of the king above it. On both sides a wall holds the earth back, bent like the horns of a bull. */
        private void front(WorldGenLevel level, BoundingBox chunk) {
            for (int across = -14; across <= 14; across++) {
                int side = Math.abs(across);
                int x = C + across;
                int z = frontAt(x);
                int high = Math.max(1, (int) Math.round(10.4 * Math.pow(1 - Mth.square(side / 15.5), 0.55)));
                boolean isPost = side % 3 == 2;
                fill(level, chunk, stone.wall.main(), x, -4, z, x, high - 1, z + 1);
                if (isPost) {
                    fill(level, chunk, stone.slab.main(), x, -4, z - 1, x, high - 1, z - 1);
                    put(level, chunk, stone.carved, x, high - 2, z - 1);
                }
                for (int atZ = isPost ? z - 1 : z; atZ <= z + 1; atZ++) {
                    put(level, chunk, stone.cap, x, high, atZ);
                }
            }
            Relief.Stone rock = new Relief.Stone(stone.slab.main(), stone.edge);
            new Relief(Map.of('a', rock, 'k', Relief.Stone.of(stone.carved), 's', Relief.Stone.of(stone.slab.main()), 'r', Relief.Stone.of(isSavanna ? Blocks.CALCITE : Blocks.DYED_TERRACOTTA.red())), new String[] {
                "aaa", "sssaa", "rsrssaa", "rrrsssa", "aaaaaaa", "sssssss", "   ssk", "   ssk", "   ssk", "   ssk", "   aaa",
            }, new String[] {
                "444", "33344", "3333344", "3333334", "5555555", "4444444", "   443", "   443", "   443", "   443", "   554",
            }).build(this, level, chunk, C, 0, D + 2);
            for (int z = D - 2; z <= D + 2; z++) {
                generateAirBox(level, chunk, C - 2, 0, z, C + 2, 4, z);
                mix(level, chunk, stone.floor, C - 2, -1, z, C + 2, -1, z);
            }
            for (int side : new int[] {-1, 1}) {
                stake(level, chunk, C + side * 6, D - 5, 2, side < 0 ? 1 : 15);
            }
        }

        /** A warning. */
        private void stake(WorldGenLevel level, BoundingBox chunk, int x, int z, int height, int turn) {
            int y = top(x, z);
            if (y != ELSEWHERE) {
                fill(level, chunk, Blocks.SPRUCE_FENCE, x, y, z, x, y + height - 1, z);
                put(level, chunk, skull(turn), x, y + height, z);
            }
        }

        /** One comes straight to a stone with a picture, and has to go round it. */
        private void passage(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 1; x <= C + 1; x++) {
                for (int y = 0; y <= 2; y++) {
                    put(level, chunk, x == C || y == 1 ? stone.carved : stone.cut, x, y, D + 9);
                }
            }
            put(level, chunk, Blocks.DYED_TERRACOTTA.red(), C, 1, D + 9);
            hang(level, chunk, C - 1, 3, D + 6);
            put(level, chunk, Blocks.COBWEB, C + 2, 3, D + 6);
            put(level, chunk, Blocks.DECORATED_POT, C + 2, 0, D + 7);
            put(level, chunk, skull(3), C - 11, FLOOR, D + 18);
            wayLight(level, chunk, PASSAGE, C - 9, D + 14);
        }

        // The hall

        private void hall(WorldGenLevel level, BoundingBox chunk) {
            HALL.hollow(this, level, chunk, stone.floor, stone.half);
            HALL.ribs(this, level, chunk, stone.cut.defaultBlockState(), stone.stairs, 12, 0.5, 5);
            // A ring of finer stone in the floor, and a worn strip from the way in to the tomb.
            for (int x = C - 13; x <= C + 13; x++) {
                for (int z = HALL.z() - 15; z < TOMB; z++) {
                    double away = Math.hypot(x - C, z - D - 33);
                    boolean isRing = Math.abs(away - 7) < 0.6;
                    if (HALL.isIn(x, z) && (isRing || away > 7 && z > D + 33 && Math.abs(x - C) <= 2) && chance(x, 35, z, 5) > 0) {
                        put(level, chunk, isRing || Math.abs(x - C) == 2 ? stone.carved : stone.cut, x, FLOOR - 1, z);
                    }
                }
            }
            for (int[] at : new int[][] {{-6, -5}, {6, -5}, {-6, 5}, {6, 5}, {0, 2}}) {
                int x = C + at[0];
                int z = D + 33 + at[1];
                hang(level, chunk, x, FLOOR + 6, z, HALL.ceiling(x, z) - FLOOR - 7);
            }
        }

        /** Between the ribs lie those who served him. Nobody gets up to their shelves without something to stand on. */
        private void graves(WorldGenLevel level, BoundingBox chunk) {
            for (int side : new int[] {-1, 1}) {
                for (int middle = HALL.z() - 7; middle <= HALL.z() + 7; middle += 7) {
                    int kind = chance(C + side, 38, middle, 3);
                    for (int z = middle - 1; z <= middle + 1; z++) {
                        int x = HALL.side(z, side);
                        int deep = x + side;
                        generateAirBox(level, chunk, Math.min(x, deep), FLOOR + 2, z, Math.max(x, deep), FLOOR + 3, z);
                        fill(level, chunk, stone.cut, Math.min(x, deep), FLOOR + 1, z, Math.max(x, deep), FLOOR + 1, z);
                        fill(level, chunk, stone.cut, Math.min(x, deep), FLOOR + 4, z, Math.max(x, deep), FLOOR + 4, z);
                        if (z < middle) {
                            put(level, chunk, skull(side < 0 ? 12 : 4), x, FLOOR + 2, z);
                            if (kind == 0) {
                                candles(level, chunk, Blocks.CANDLE, deep, FLOOR + 2, z, 2);
                            }
                        } else if (kind == 0) {
                            // Still closed.
                            fill(level, chunk, Blocks.SPRUCE_SLAB, Math.min(x, deep), FLOOR + 2, z, Math.max(x, deep), FLOOR + 2, z);
                        } else if (z == middle) {
                            put(level, chunk, kind == 1 ? Blocks.WOOL_SLAB.white() : Blocks.WOOL_SLAB.red(), deep, FLOOR + 2, z);
                        } else {
                            put(level, chunk, kind == 1 ? Blocks.COBWEB : Blocks.DECORATED_POT, kind == 1 ? deep : x, FLOOR + 2, z);
                        }
                    }
                }
            }
        }

        /** The sword has split the tomb. It stands in the wall at the back, on a sill as high as a man. */
        private void tomb(WorldGenLevel level, BoundingBox chunk) {
            int top = HALL.sill();
            HALL.sill(this, level, chunk, stone.wall, stone.cut.defaultBlockState(), stone.stairs);
            put(level, chunk, Blocks.DYED_TERRACOTTA.red(), C - 3, FLOOR + 1, TOMB);
            put(level, chunk, Blocks.DYED_TERRACOTTA.red(), C + 3, FLOOR + 1, TOMB);
            for (int side : new int[] {-1, 1}) {
                // The lid, broken in two, with the king's things around it.
                for (int x = 1; x <= 3; x++) {
                    for (int z = TOMB + 1; z <= TOMB + 3; z++) {
                        put(level, chunk, x == 3 || z == TOMB + 1 ? stone.cut : stone.carved, C + side * x, top, z);
                        if (x > 1 || side < 0) {
                            put(level, chunk, stone.half, C + side * x, top + 1, z);
                        }
                    }
                }
                candles(level, chunk, Blocks.DYED_CANDLE.red(), C + side * 4, top, TOMB, 3);
                candles(level, chunk, Blocks.DYED_CANDLE.red(), C + side * 5, top, TOMB + 1, 2);
                put(level, chunk, Blocks.DECORATED_POT, C + side * 6, top, TOMB + 1);
            }
            put(level, chunk, Blocks.WOOL.red(), C + 1, top + 1, SWORD);
            put(level, chunk, skull(1), C + 2, top + 2, SWORD);
        }

        /** The hole that the sword has made. The light falls through it on the tomb. */
        private void crack(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 5; x <= C + 7; x++) {
                for (int z = SWORD - 4; z <= SWORD + 4; z++) {
                    int top = top(x, z);
                    if (top == ELSEWHERE) {
                        continue;
                    }
                    double away = Mth.square((x - C - 1) / 4.6) + Mth.square((z - SWORD - 0.5) / 3.2) + 0.5 * noise(x, z, 2, 3);
                    if (away < 1) {
                        for (int y = HALL.ceiling(x, z) - 1; y <= top; y++) {
                            put(level, chunk, Blocks.AIR, x, y, z);
                        }
                    } else if (away < 1.5) {
                        mix(level, chunk, stone.wall, x, HALL.ceiling(x, z), z, x, top - 1, z);
                    }
                }
            }
            // What came down with it has grown into the floor.
            for (int[] at : new int[][] {{-8, -4}, {-7, -4}, {-7, -5}, {6, -3}, {7, -4}, {7, -3}, {5, -5}, {-4, -3}}) {
                put(level, chunk, chance(at[0], 39, at[1], 2) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.MOSS_BLOCK, C + at[0], FLOOR - 1, SWORD + at[1]);
            }
        }

        private void sword(WorldGenLevel level, BoundingBox chunk) {
            Block copper = Blocks.CUT_COPPER.waxed().exposed();
            for (int half = 2; half >= 0; half--) {
                fill(level, chunk, half == 2 ? Blocks.POLISHED_ANDESITE : half == 1 ? Blocks.POLISHED_TUFF : Blocks.POLISHED_DEEPSLATE,
                        C - half, FLOOR + 3 + half, SWORD, C + half, GUARD - 1, SWORD + 1);
            }
            // Bent down at both ends.
            fill(level, chunk, copper, C - 6, GUARD, SWORD, C + 6, GUARD, SWORD + 1);
            fill(level, chunk, copper, C - 4, GUARD + 1, SWORD, C + 4, GUARD + 1, SWORD + 1);
            fill(level, chunk, copper, C - 1, GUARD, SWORD - 1, C + 1, GUARD + 1, SWORD + 2);
            for (int z : new int[] {SWORD - 1, SWORD + 2}) {
                fill(level, chunk, Blocks.DYED_TERRACOTTA.red(), C, GUARD, z, C, GUARD + 1, z);
            }
            for (int side : new int[] {-1, 1}) {
                fill(level, chunk, copper, C + side * 6, GUARD - 1, SWORD, C + side * 6, GUARD - 1, SWORD + 1);
            }
            for (int y = GUARD + 2; y <= GUARD + 6; y++) {
                fill(level, chunk, y % 2 == 0 ? Blocks.STRIPPED_DARK_OAK_WOOD : Blocks.DARK_OAK_WOOD, C - 1, y, SWORD, C + 1, y, SWORD + 1);
            }
            fill(level, chunk, copper, C - 2, GUARD + 7, SWORD, C + 2, GUARD + 8, SWORD + 1);
            fill(level, chunk, copper, C - 1, GUARD + 7, SWORD - 1, C + 1, GUARD + 9, SWORD + 2);
            // The rags of a banner.
            int x = C;
            int[][] rags = {{-5, 6}, {-4, 4}, {-3, 2}, {4, 3}, {5, 1}};
            for (int[] rag : rags) {
                fill(level, chunk, Blocks.WOOL.red(), x + rag[0], GUARD - 1 - rag[1], SWORD, x + rag[0], GUARD - 1, SWORD);
            }
        }

        // Those who came before

        /** A cart that got no further, and the fire of those who pulled it. */
        private void camp(WorldGenLevel level, BoundingBox chunk) {
            BlockState fire = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false);
            lie(level, chunk, fire, C + 5, 11);
            lie(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X), C + 5, 9);
            lie(level, chunk, Blocks.HAY_BLOCK, C + 3, 12);
            // The land here is level.
            int x = C - 7;
            int z = 11;
            for (int atX = x; atX <= x + 1; atX++) {
                for (int atZ = z; atZ <= z + 2; atZ++) {
                    put(level, chunk, atZ == z + 2 ? Blocks.SPRUCE_PLANKS : Blocks.SPRUCE_SLAB, atX, 0, atZ);
                }
            }
            put(level, chunk, Blocks.BARREL, x, 1, z + 2);
            board(level, chunk, Blocks.DARK_OAK_TRAPDOOR, Direction.WEST, x - 1, 0, z + 2);
            board(level, chunk, Blocks.DARK_OAK_TRAPDOOR, Direction.EAST, x + 2, 0, z + 2);
            board(level, chunk, Blocks.DARK_OAK_TRAPDOOR, Direction.EAST, x + 2, 0, z);
            put(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z), x + 1, 0, z - 1);
            put(level, chunk, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z), x + 1, 0, z - 2);
            // One wheel has come off.
            put(level, chunk, Blocks.DARK_OAK_TRAPDOOR, x - 2, 0, z);
        }
    }
}

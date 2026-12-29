package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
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
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A round gate in a cracked wall of tiles, with the stone that closed it rolled aside. Behind a hooded figure one steps out onto
 * a balcony, high in a black shaft with a gallery around it. A stair follows its wall down to where the light doesn't quite reach.
 */
final class DeepCavesLair extends LairDesign {
    private static final StructurePieceType PIECE = Lairs.piece("lair_deep_caves", Piece::new);

    DeepCavesLair() {
        super("deep_caves", BeastGroup.DEEP_CAVES);
    }

    @Override
    protected OptionalInt height(Site site) {
        OptionalInt floor = site.caveFloor(0, 0, site.bottom() + 4 + Piece.BELOW, -1 - Piece.ABOVE, 5);
        // Where the Warden is, nobody should have to fight something else as well.
        return floor.isPresent() && site.leadsIntoRock(floor.getAsInt(), Piece.GATE - Piece.DOOR, 14, Piece.LENGTH - Piece.DOOR)
                && !site.biome(0, floor.getAsInt(), Piece.MIDDLE - Piece.DOOR).is(Biomes.DEEP_DARK) && !site.biome(0, floor.getAsInt(), 0).is(Biomes.DEEP_DARK)
                ? floor : OptionalInt.empty();
    }

    /** Most of them end after one column. */
    @Override
    protected int tries() {
        return 64;
    }

    @Override
    public List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome) {
        return List.of(new Piece(door, ahead));
    }

    static final class Piece extends UndergroundPiece {
        static final int BELOW = 12;
        static final int ABOVE = 14;
        /** The middle, across. */
        private static final int C = 21;
        static final int DOOR = 11;
        static final int GATE = 23;
        static final int LENGTH = 74;
        /** The middle of the shaft, ahead. */
        static final int MIDDLE = 51;
        /** The height of one's feet at the bottom of the shaft. */
        private static final int FLOOR = -9;
        private static final int GATE_HEIGHT = 3;
        /** From the middle to the wall of the shaft, to the back of the pillars, and to the back of the gallery. */
        private static final double SHAFT = 12.5;
        private static final double PILLARS = 13.6;
        private static final double GALLERY = 16.5;
        /** Degrees from one pillar to the next. The way in lies between two of them. */
        private static final double BAY = 22.5;
        /** The balcony reaches this far to both sides, in degrees, and the stairs need so many to get down. */
        private static final double BALCONY = 17;
        private static final double STAIRS = 105;
        private static final double INNER_EDGE = 9.8;

        private static final Hollow FRONT = new Hollow(C, 17, 15, 12, 12, GATE);

        private static final Mix ROCK = Mix.of(Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF);
        private static final Mix FOOT = Mix.of(Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.TUFF);
        private static final Mix BRICKS = Mix.of(Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.COBBLED_DEEPSLATE);
        private static final Mix TILES = Mix.of(Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES, Blocks.DEEPSLATE_BRICKS);
        private static final Mix TRODDEN = Mix.of(Blocks.DEEPSLATE_TILES, Blocks.COBBLED_DEEPSLATE, Blocks.CRACKED_DEEPSLATE_TILES, Blocks.TUFF);
        private static final Mix RUBBLE = Mix.of(Blocks.COBBLED_DEEPSLATE, Blocks.CRACKED_DEEPSLATE_TILES, Blocks.DEEPSLATE_BRICKS);
        private static final Block SMOOTH = Blocks.POLISHED_DEEPSLATE;
        private static final Block CHISELED = Blocks.CHISELED_DEEPSLATE;
        private static final Block STAIR = Blocks.DEEPSLATE_TILE_STAIRS;
        /** Paler than the rest, so that one sees the shapes in the dark. */
        private static final Block PALE = Blocks.POLISHED_TUFF;
        private static final Block PALE_CHISELED = Blocks.CHISELED_TUFF_BRICKS;

        Piece(BlockPos door, Direction ahead) {
            super(PIECE, door, ahead, C, C, BELOW, ABOVE, DOOR, LENGTH - DOOR);
        }

        Piece(CompoundTag tag) {
            super(PIECE, tag);
        }

        @Override
        public BlockPos entrance() {
            return new BlockPos(C, 0, DOOR);
        }

        @Override
        public BlockPos home() {
            return new BlockPos(C, FLOOR, MIDDLE + 3);
        }

        @Override
        public int homeRadius() {
            return 13;
        }

        @Override
        protected void build(WorldGenLevel level, BoundingBox chunk) {
            hollow(level, chunk, ROCK, FRONT, BELOW);
            lump(level, chunk, ROCK, C - 6, -1, GATE + 3, C + 6, 6, MIDDLE - 17);
            lump(level, chunk, ROCK, C - 4, FLOOR - 1, MIDDLE + 14, C + 4, FLOOR + 7, LENGTH - 4);
            way(level, chunk, FRONT, TRODDEN, C + 1, 4, C, GATE - 1, 5);
            wall(level, chunk);
            gate(level, chunk);
            wheel(level, chunk);
            graves(level, chunk);
            vestibule(level, chunk);
            shaft(level, chunk);
            apse(level, chunk);
            rubble(level, chunk);
            light(level, chunk);
            traces(level, chunk);
        }

        // Outside

        /** Highest over the gate, and broken down to the left. */
        private static int top(int x) {
            int side = x - C;
            return side < -8 ? 3 : side < -6 ? 5 : side < -4 ? 8 : side <= 5 ? 10 : side <= 8 ? 9 : 7;
        }

        private void wall(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 11; x <= C + 11; x++) {
                int top = top(x) - chance(x, 1, GATE, 2);
                mix(level, chunk, FOOT, x, -2, GATE - 1, x, 1, GATE + 2);
                mix(level, chunk, TILES, x, 2, GATE - 1, x, top, GATE + 2);
                boolean isPilaster = Math.abs(x - C) == 7 || Math.abs(x - C) == 10;
                if (isPilaster) {
                    mix(level, chunk, BRICKS, x, -1, GATE - 2, x, top - 1, GATE - 2);
                    put(level, chunk, CHISELED, x, 2, GATE - 2);
                    stair(level, chunk, STAIR, AHEAD, Half.BOTTOM, x, top, GATE - 2);
                    stair(level, chunk, STAIR, AHEAD, Half.BOTTOM, x, 0, GATE - 3);
                } else if (x - C > -7 && x - C < 11) {
                    // A cornice under the edge.
                    stair(level, chunk, STAIR, AHEAD, Half.TOP, x, top - 1, GATE - 2);
                }
                if (chance(x, 3, GATE, 3) > 0) {
                    put(level, chunk, Blocks.DEEPSLATE_TILE_SLAB, x, top + 1, GATE - 1);
                }
            }
            // A crack that runs from the gate up to the left, and another one low on the right.
            int[][] crack = {{-5, 5}, {-5, 6}, {-6, 6}, {-6, 7}, {6, 1}, {6, 2}, {8, 3}, {8, 4}, {9, 4}, {9, 5}};
            for (int[] at : crack) {
                put(level, chunk, Blocks.AIR, C + at[0], at[1], GATE - 1);
                put(level, chunk, Blocks.CONCRETE.black(), C + at[0], at[1], GATE);
            }
            // What fell out of it.
            for (int x = C - 12; x <= C - 6; x++) {
                for (int z = GATE - 5; z < GATE - 1; z++) {
                    double height = 3.2 - 0.8 * Math.abs(x - C + 9) - 0.75 * (GATE - 2 - z) + 0.35 * chance(x, 5, z, 3);
                    pile(level, chunk, x, 0, z, height);
                }
            }
        }

        /** Rubble of this height, with a slab on top if it is about half a block more. */
        private void pile(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, double height) {
            for (int up = 0; up < Math.floor(height); up++) {
                mix(level, chunk, RUBBLE, x, y + up, z);
            }
            if (height > 0 && height - Math.floor(height) >= 0.45) {
                put(level, chunk, Blocks.COBBLED_DEEPSLATE_SLAB, x, y + (int) Math.floor(height), z);
            }
        }

        private void gate(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 6; x <= C + 6; x++) {
                for (int y = 0; y <= GATE_HEIGHT + 6; y++) {
                    double away = Math.hypot(x - C, y - GATE_HEIGHT);
                    if (away <= 4.2) {
                        generateAirBox(level, chunk, x, y, GATE - 2, x, y, GATE + 2);
                    } else if (away <= 5.4) {
                        // A ring in front of the wall, with a pale stone every so often.
                        boolean isKey = x == C || Math.abs(Math.abs(x - C) - Math.abs(y - GATE_HEIGHT)) < 1 || y == GATE_HEIGHT;
                        // Four of them glow.
                        put(level, chunk, isKey && x != C && y >= GATE_HEIGHT ? Blocks.SEA_LANTERN : isKey ? PALE_CHISELED : PALE, x, y, GATE - 2);
                        put(level, chunk, SMOOTH, x, y, GATE - 1);
                    }
                }
            }
            mix(level, chunk, TRODDEN, C - 3, -1, GATE - 2, C + 3, -1, GATE + 2);
            put(level, chunk, Blocks.AMETHYST_BLOCK, C, GATE_HEIGHT + 5, GATE - 2);
            // Rounds off its lower corners.
            for (int side : new int[] {-1, 1}) {
                stair(level, chunk, STAIR, side < 0 ? Direction.WEST : Direction.EAST, Half.BOTTOM, C + side * 3, 0, GATE - 1);
                stair(level, chunk, STAIR, side < 0 ? Direction.WEST : Direction.EAST, Half.BOTTOM, C + side * 3, 0, GATE + 1);
            }
        }

        /** The stone that closed the gate stands against the wall beside it. A piece has broken off. */
        private void wheel(WorldGenLevel level, BoundingBox chunk) {
            int middle = C + 9;
            for (int x = middle - 4; x <= middle + 4; x++) {
                for (int y = 0; y <= 8; y++) {
                    double away = Math.hypot(x - middle, y - 4);
                    boolean isGone = x > middle && y > 5 && x - middle + y - 4 > 3;
                    if (away > 4.4 || isGone) {
                        continue;
                    }
                    boolean isSpoke = x == middle || y == 4;
                    Block stone = away <= 1.2 ? PALE_CHISELED : away > 3.4 ? PALE : isSpoke ? Blocks.TUFF_BRICKS : Blocks.DEEPSLATE_TILES;
                    put(level, chunk, stone, x, y, GATE - 3);
                    if (away > 3.4 || away <= 1.2) {
                        put(level, chunk, stone, x, y, GATE - 4);
                    }
                }
            }
            put(level, chunk, Blocks.AMETHYST_BLOCK, middle, 4, GATE - 4);
            put(level, chunk, SMOOTH, C + 13, 0, GATE - 5);
            put(level, chunk, Blocks.POLISHED_DEEPSLATE_SLAB, C + 12, 0, GATE - 6);
            // The groove that it ran in.
            for (int x = C - 4; x <= C + 13; x++) {
                put(level, chunk, chance(x, 1, 1, 4) == 0 ? Blocks.COBBLED_DEEPSLATE : SMOOTH, x, -1, GATE - 3);
            }
        }

        private void graves(WorldGenLevel level, BoundingBox chunk) {
            // Two posts with lanterns at the path. One has fallen over.
            fill(level, chunk, Blocks.POLISHED_DEEPSLATE_WALL, C - 5, 0, 13, C - 5, 2, 13);
            put(level, chunk, SMOOTH, C - 5, 0, 13);
            put(level, chunk, Blocks.SOUL_LANTERN, C - 5, 3, 13);
            fill(level, chunk, Blocks.POLISHED_DEEPSLATE_WALL, C - 4, 0, 19, C - 4, 1, 19);
            put(level, chunk, Blocks.SOUL_LANTERN, C - 4, 2, 19);
            fire(level, chunk, PALE, true, C + 4, 0, 18);
            fire(level, chunk, PALE, true, C - 8, 0, 17);
            put(level, chunk, SMOOTH, C + 5, 0, 14);
            put(level, chunk, Blocks.POLISHED_DEEPSLATE_SLAB, C + 6, 0, 14);
            put(level, chunk, Blocks.POLISHED_DEEPSLATE_SLAB, C + 7, 0, 13);
            // Graves of those who built it.
            for (int[] at : new int[][] {{-8, 11}, {-10, 14}, {9, 11}}) {
                for (int along = 0; along < 3; along++) {
                    lie(level, chunk, FRONT, (along == 2 ? Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState() : Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState()), C + at[0], at[1] + along);
                }
            }
            lie(level, chunk, FRONT, skull(Blocks.SKELETON_SKULL, 2), C + 3, 10);
        }

        // The way in

        /** The figure hides the shaft from the gate. One passes it on either side. */
        private void vestibule(WorldGenLevel level, BoundingBox chunk) {
            int near = GATE + 3;
            int far = GATE + 9;
            mix(level, chunk, BRICKS, C - 6, -1, near, C + 6, 6, far);
            generateAirBox(level, chunk, C - 5, 0, near, C + 5, 5, far - 1);
            mix(level, chunk, TRODDEN, C - 5, -1, near, C + 5, -1, far - 1);
            ledge(level, chunk, STAIR, Half.TOP, true, 5, C - 5, near, C + 5, far - 1);
            // The screen, with pillars at its ends.
            mix(level, chunk, TILES, C - 2, 0, near + 3, C + 2, 5, near + 3);
            for (int side : new int[] {-2, 2}) {
                fill(level, chunk, SMOOTH, C + side, 0, near + 3, C + side, 4, near + 3);
                put(level, chunk, CHISELED, C + side, 2, near + 3);
                candles(level, chunk, Blocks.CANDLE, C + side, 0, near + 2, 3);
                hang(level, chunk, Blocks.SOUL_LANTERN, C + side * 2, 4, near + 1);
                put(level, chunk, SMOOTH, C + side * 2, 5, near + 1);
            }
            figure(level, chunk, C, 0, near + 2);
            // Through to the balcony.
            generateAirBox(level, chunk, C - 2, 0, far, C + 2, 3, MIDDLE - 13);
            mix(level, chunk, TRODDEN, C - 2, -1, far, C + 2, -1, MIDDLE - 13);
            put(level, chunk, Blocks.COBWEB, C - 5, 4, near);
            put(level, chunk, Blocks.DECORATED_POT, C + 5, 0, far - 1);
            put(level, chunk, Blocks.DECORATED_POT, C + 5, 0, far - 2);
        }

        /** Somebody in a long robe, with nothing under the hood. Looks back to whoever comes in. */
        private void figure(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
            for (int side : new int[] {-1, 1}) {
                stair(level, chunk, Blocks.POLISHED_DIORITE_STAIRS, side < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM, x + side, y, z);
                stair(level, chunk, Blocks.POLISHED_DIORITE_STAIRS, side < 0 ? Direction.EAST : Direction.WEST, Half.TOP, x + side, y + 1, z);
                stair(level, chunk, Blocks.POLISHED_DIORITE_STAIRS, side < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM, x + side, y + 2, z);
            }
            fill(level, chunk, Blocks.POLISHED_DIORITE, x, y, z, x, y + 2, z);
            put(level, chunk, Blocks.AMETHYST_BLOCK, x, y + 1, z);
            put(level, chunk, Blocks.CONCRETE.black(), x, y + 3, z);
            stair(level, chunk, Blocks.POLISHED_DIORITE_STAIRS, AHEAD, Half.BOTTOM, x, y + 4, z);
        }

        // The shaft

        /** Degrees from the way in, to the right. */
        private static double angle(int x, int z) {
            return Math.toDegrees(Math.atan2(x - C, MIDDLE - z));
        }

        /** How far this place is from the middle of the nearest pillar, along the wall and in blocks. */
        private static double besidePillar(double angle, double out) {
            return Math.abs(((angle % BAY) + BAY) % BAY - BAY / 2) * Math.PI / 180 * out;
        }

        /** Where the gallery has come down. */
        private static boolean isFallen(double angle) {
            return angle > 88 && angle < 138;
        }

        private static int dome(double out) {
            return 5 + (int) Math.round(4 * Math.sqrt(Math.max(0, 1 - out * out / 169)));
        }

        /**
         * How high the stairs are above the floor, in blocks and halves, or 0 where there are none. Those to the right have broken
         * off after a few steps.
         */
        private double stairs(double angle, double out) {
            if (out < INNER_EDGE || out > SHAFT) {
                return 0;
            }
            double along = Math.abs(angle) - BALCONY;
            if (along <= 0) {
                return -FLOOR;
            }
            if (along > (angle < 0 ? STAIRS : 26 + 3 * Math.floor(out - INNER_EDGE))) {
                return 0;
            }
            return Math.ceil(-FLOOR * 2 * (1 - along / STAIRS)) / 2;
        }

        private void shaft(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C - 19; x <= C + 19; x++) {
                for (int z = MIDDLE - 19; z <= MIDDLE + 19; z++) {
                    double out = Math.hypot(x - C, z - MIDDLE);
                    if (out > GALLERY + 2 || !isHere(chunk, x, z)) {
                        continue;
                    }
                    double angle = angle(x, z);
                    double beside = besidePillar(angle, out);
                    boolean isWayIn = Math.abs(x - C) <= 2 && z < MIDDLE;
                    if (out <= SHAFT) {
                        middle(level, chunk, x, z, out, angle, beside);
                    } else {
                        lower(level, chunk, x, z, out, beside);
                        if (out <= PILLARS) {
                            arcade(level, chunk, x, z, angle, beside, isWayIn);
                        } else if (out <= GALLERY) {
                            gallery(level, chunk, x, z, out, angle);
                        } else if (!isWayIn) {
                            mix(level, chunk, TILES, x, -1, z, x, 6, z);
                        }
                    }
                }
            }
        }

        private void middle(WorldGenLevel level, BoundingBox chunk, int x, int z, double out, double angle, double beside) {
            int dome = dome(out);
            generateAirBox(level, chunk, x, FLOOR, z, x, dome, z);
            mix(level, chunk, TILES, x, dome + 1, z, x, dome + 3, z);
            // Rings and spokes. The way round is worn.
            mix(level, chunk, ROCK, x, FLOOR - 3, z, x, FLOOR - 2, z);
            if (out <= 1.5) {
                put(level, chunk, CHISELED, x, FLOOR - 1, z);
            } else if (out > 2.4 && out <= 3.4) {
                boolean isLight = Math.abs(x - C) == Math.abs(z - MIDDLE);
                put(level, chunk, isLight ? Blocks.SEA_LANTERN : chance(x, 1, z, 4) == 0 ? Blocks.CALCITE : Blocks.AMETHYST_BLOCK, x, FLOOR - 1, z);
            } else if (out > 7.5 && out <= 8.5 || beside < 0.5 && out > 3.4) {
                put(level, chunk, chance(x, 2, z, 5) == 0 ? Blocks.CRACKED_DEEPSLATE_TILES : SMOOTH, x, FLOOR - 1, z);
            } else {
                mix(level, chunk, out > 8.5 ? TRODDEN : TILES, x, FLOOR - 1, z);
            }
            double stairs = stairs(angle, out);
            if (stairs > 0) {
                int full = (int) stairs;
                if (Math.abs(angle) <= BALCONY || angle < 0) {
                    mix(level, chunk, BRICKS, x, FLOOR, z, x, FLOOR + full - 1, z);
                } else {
                    // The broken one hangs on the wall, thinner towards its end.
                    mix(level, chunk, BRICKS, x, FLOOR + Math.min(full - 1, (int) (Math.abs(angle) - BALCONY) / 4), z, x, FLOOR + full - 1, z);
                }
                if (stairs > full) {
                    put(level, chunk, Blocks.DEEPSLATE_BRICK_SLAB, x, FLOOR + full, z);
                } else {
                    put(level, chunk, chance(x, 3, z, 4) == 0 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE_TILES, x, FLOOR + full - 1, z);
                }
                // The edge of the balcony.
                if (Math.abs(angle) <= BALCONY && out < INNER_EDGE + 1) {
                    put(level, chunk, SMOOTH, x, -1, z);
                    if (chance(x, 4, z, 4) > 0) {
                        put(level, chunk, Blocks.POLISHED_DEEPSLATE_SLAB, x, 0, z);
                    }
                }
            } else if (out > 11.6 && beside < 0.9) {
                // Pilasters, up to the foot of the pillars.
                mix(level, chunk, BRICKS, x, FLOOR, z, x, -2, z);
                put(level, chunk, PALE_CHISELED, x, FLOOR + 3, z);
                put(level, chunk, PALE, x, FLOOR, z);
                put(level, chunk, PALE, x, -2, z);
            }
        }

        /** The wall below the gallery, with a niche between every two pillars. */
        private void lower(WorldGenLevel level, BoundingBox chunk, int x, int z, double out, double beside) {
            mix(level, chunk, FOOT, x, FLOOR - 2, z, x, FLOOR + 1, z);
            mix(level, chunk, BRICKS, x, FLOOR + 2, z, x, -2, z);
            boolean isApse = Math.abs(x - C) <= 3 && z > MIDDLE;
            if (out <= 14.6 && !isApse) {
                if (beside > 1.4) {
                    generateAirBox(level, chunk, x, FLOOR, z, x, FLOOR + (beside > 2 ? 4 : 3), z);
                }
            } else if (out <= 15.7 && beside > 1.4) {
                put(level, chunk, SMOOTH, x, FLOOR + 1, z);
                // A light in the back of every other niche.
                boolean isLit = Math.floorMod(Math.round(angle(x, z) / BAY), 2) == 0;
                put(level, chunk, beside > 2.2 ? isLit ? Blocks.SEA_LANTERN : CHISELED : SMOOTH, x, FLOOR + 2, z);
            }
            if (out <= PILLARS && beside > 1.4) {
                put(level, chunk, SMOOTH, x, -2, z);
            }
        }

        private void arcade(WorldGenLevel level, BoundingBox chunk, int x, int z, double angle, double beside, boolean isWayIn) {
            put(level, chunk, SMOOTH, x, -1, z);
            generateAirBox(level, chunk, x, 0, z, x, 3, z);
            mix(level, chunk, TILES, x, 4, z, x, 8, z);
            if (isWayIn || Math.abs(angle) < 9) {
                return;
            }
            if (isFallen(angle)) {
                // Half of the arches went with it.
                put(level, chunk, Blocks.AIR, x, -1, z);
                if (chance(Math.floorDiv(x, 2), 6, Math.floorDiv(z, 2), 2) == 0) {
                    put(level, chunk, Blocks.AIR, x, -2, z);
                }
                if (beside < 0.8 && angle < 105) {
                    put(level, chunk, SMOOTH, x, -1, z);
                    put(level, chunk, SMOOTH, x, 0, z);
                    put(level, chunk, Blocks.POLISHED_DEEPSLATE_SLAB, x, 1, z);
                }
                return;
            }
            if (beside < 0.8) {
                fill(level, chunk, PALE, x, 0, z, x, 3, z);
                put(level, chunk, PALE_CHISELED, x, 1, z);
            } else {
                if (beside < 1.8) {
                    put(level, chunk, Blocks.TUFF_BRICKS, x, 3, z);
                }
                if (chance(x, 7, z, 6) > 0) {
                    mix(level, chunk, BRICKS, x, 0, z);
                } else {
                    put(level, chunk, Blocks.DEEPSLATE_BRICK_SLAB, x, 0, z);
                }
            }
        }

        private void gallery(WorldGenLevel level, BoundingBox chunk, int x, int z, double out, double angle) {
            mix(level, chunk, TRODDEN, x, -1, z);
            generateAirBox(level, chunk, x, 0, z, x, 3, z);
            mix(level, chunk, TILES, x, 4, z, x, 6, z);
            if (isFallen(angle) && out < 14.6 && chance(x, 8, z, 3) > 0) {
                put(level, chunk, Blocks.AIR, x, -1, z);
                put(level, chunk, Blocks.AIR, x, -2, z);
            }
        }

        /** Opposite the way in, down in the wall: the one that all this was built for, and what was given to it. */
        private void apse(WorldGenLevel level, BoundingBox chunk) {
            int near = MIDDLE + 12;
            int far = MIDDLE + 18;
            mix(level, chunk, TILES, C - 4, FLOOR - 1, MIDDLE + 14, C + 4, FLOOR + 7, far + 2);
            generateAirBox(level, chunk, C - 2, FLOOR, near, C + 2, FLOOR + 5, far);
            for (int y : new int[] {FLOOR + 5}) {
                for (int z = near + 1; z <= far; z++) {
                    stair(level, chunk, STAIR, Direction.WEST, Half.TOP, C - 2, y, z);
                    stair(level, chunk, STAIR, Direction.EAST, Half.TOP, C + 2, y, z);
                }
            }
            // The front of it stands out of the wall.
            for (int side : new int[] {-3, 3}) {
                fill(level, chunk, PALE, C + side, FLOOR, near - 1, C + side, FLOOR + 5, near + 2);
                put(level, chunk, PALE_CHISELED, C + side, FLOOR + 2, near - 1);
                put(level, chunk, Blocks.SOUL_LANTERN, C + side, FLOOR + 6, near - 1);
            }
            fill(level, chunk, PALE, C - 3, FLOOR + 6, near, C + 3, FLOOR + 6, near + 2);
            put(level, chunk, Blocks.AMETHYST_BLOCK, C, FLOOR + 6, near);
            mix(level, chunk, TRODDEN, C - 2, FLOOR - 1, near, C + 2, FLOOR - 1, far);
            fill(level, chunk, SMOOTH, C - 2, FLOOR, near + 3, C + 2, FLOOR, far);
            for (int x = C - 2; x <= C + 2; x++) {
                stair(level, chunk, STAIR, AHEAD, Half.BOTTOM, x, FLOOR, near + 2);
            }
            fill(level, chunk, CHISELED, C - 1, FLOOR + 1, far, C + 1, FLOOR + 1, far);
            figure(level, chunk, C, FLOOR + 1, far);
            loot(level, chunk, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, BACK), Lairs.LOOT, C, FLOOR + 1, far - 1);
            for (int side : new int[] {-2, 2}) {
                candles(level, chunk, Blocks.CANDLE, C + side, FLOOR + 1, far - 1, 4);
                candles(level, chunk, Blocks.CANDLE, C + side, FLOOR + 1, far - 3, 2);
                put(level, chunk, Blocks.DECORATED_POT, C + side, FLOOR + 1, far);
            }
        }

        /** What came down with the gallery. */
        private void rubble(WorldGenLevel level, BoundingBox chunk) {
            for (int x = C + 5; x <= C + 15; x++) {
                for (int z = MIDDLE - 4; z <= MIDDLE + 12; z++) {
                    double out = Math.hypot(x - C, z - MIDDLE);
                    double angle = angle(x, z);
                    if (out <= 14.6) {
                        double height = 6.4 - 0.85 * (14.6 - out) - Math.abs(angle - 113) * 0.13 + 0.4 * chance(x, 9, z, 3);
                        pile(level, chunk, x, FLOOR, z, height);
                    }
                }
            }
            // Drums of a pillar.
            beam(level, chunk, Blocks.POLISHED_BASALT, Direction.Axis.X, C + 4, FLOOR, MIDDLE + 5, C + 6, FLOOR, MIDDLE + 5);
            put(level, chunk, SMOOTH, C + 5, FLOOR, MIDDLE + 8);
            put(level, chunk, Blocks.POLISHED_DEEPSLATE_SLAB, C + 3, FLOOR, MIDDLE + 7);
        }

        /** One cold light, in a cage on four chains. */
        private void light(WorldGenLevel level, BoundingBox chunk) {
            int y = -2;
            for (int[] at : new int[][] {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) {
                chain(level, chunk, C + at[0], dome(Math.hypot(2, 2)), y + 1, MIDDLE + at[1]);
                put(level, chunk, SMOOTH, C + at[0], y, MIDDLE + at[1]);
                hang(level, chunk, Blocks.SOUL_LANTERN, C + at[0], y - 1, MIDDLE + at[1]);
            }
            // Lamps on the pilasters, where the balcony, the stairs and the rubble leave room, and in some of the arches.
            for (int pillar = 0; pillar < 16; pillar++) {
                double angle = Math.toRadians((pillar + 0.5) * BAY);
                double degrees = pillar < 8 ? (pillar + 0.5) * BAY : (pillar + 0.5) * BAY - 360;
                int x = C + (int) Math.round(11 * Math.sin(angle));
                int z = MIDDLE - (int) Math.round(11 * Math.cos(angle));
                if (pillar % 2 == 0 && stairs(degrees, 11) == 0 && !isFallen(degrees)) {
                    put(level, chunk, PALE, x, FLOOR + 5, z);
                    put(level, chunk, PALE, C + (int) Math.round(12 * Math.sin(angle)), FLOOR + 5, MIDDLE - (int) Math.round(12 * Math.cos(angle)));
                    hang(level, chunk, Blocks.SOUL_LANTERN, x, FLOOR + 4, z);
                }
                if (pillar % 2 == 0) {
                    // And in the ring on the floor.
                    put(level, chunk, Blocks.SEA_LANTERN, C + (int) Math.round(8 * Math.sin(angle)), FLOOR - 1, MIDDLE - (int) Math.round(8 * Math.cos(angle)));
                }
                double middle = Math.toRadians(pillar * BAY);
                if (pillar % 3 == 2 && !isFallen(pillar * BAY)) {
                    hang(level, chunk, Blocks.SOUL_LANTERN, C + (int) Math.round(13 * Math.sin(middle)), 3, MIDDLE - (int) Math.round(13 * Math.cos(middle)));
                }
            }
            BlockState slab = Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP);
            for (int i = -1; i <= 1; i++) {
                put(level, chunk, slab, C + i, y, MIDDLE - 2);
                put(level, chunk, slab, C + i, y, MIDDLE + 2);
                put(level, chunk, slab, C - 2, y, MIDDLE + i);
                put(level, chunk, slab, C + 2, y, MIDDLE + i);
            }
            chain(level, chunk, C, dome(0), y + 2, MIDDLE);
            put(level, chunk, CHISELED, C, y + 1, MIDDLE);
            put(level, chunk, Blocks.SEA_LANTERN, C, y, MIDDLE);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                put(level, chunk, Blocks.IRON_BARS, C + side.getStepX(), y, MIDDLE + side.getStepZ());
                stair(level, chunk, STAIR, side.getAxis() == Direction.Axis.Z ? side : side.getOpposite(), Half.BOTTOM, C + side.getStepX(), y + 1, MIDDLE + side.getStepZ());
            }
            put(level, chunk, Blocks.SEA_LANTERN, C, y - 1, MIDDLE);
        }

        /** Of those who came before, and of what lives here. */
        private void traces(WorldGenLevel level, BoundingBox chunk) {
            for (int bay = -7; bay <= 7; bay++) {
                double angle = Math.toRadians(bay * BAY);
                int x = C + (int) Math.round(14 * Math.sin(angle));
                int z = MIDDLE - (int) Math.round(14 * Math.cos(angle));
                // Those in the stairs and under the rubble are full.
                if (bay == 0 || bay < 0 && bay > -6 || bay == 5 || bay == 4) {
                    continue;
                }
                if (bay % 3 == 0) {
                    candles(level, chunk, Blocks.CANDLE, x, FLOOR, z, 3);
                } else if (bay % 3 == 1 || bay % 3 == -2) {
                    put(level, chunk, skull(Blocks.SKELETON_SKULL, chance(x, 1, z, 16)), x, FLOOR, z);
                    put(level, chunk, Blocks.COBWEB, x, FLOOR + 3, z);
                } else {
                    put(level, chunk, Blocks.DECORATED_POT, x, FLOOR, z);
                }
            }
            for (int[] at : new int[][] {{-15, 0}, {11, -11}, {-10, 11}, {4, 15}, {15, -4}}) {
                put(level, chunk, Blocks.COBWEB, C + at[0], 3, MIDDLE + at[1]);
            }
            for (int[] at : new int[][] {{-15, -3}, {10, 11}}) {
                put(level, chunk, Blocks.SOUL_LANTERN, C + at[0], 0, MIDDLE + at[1]);
            }
            put(level, chunk, along(Blocks.BONE_BLOCK, Direction.Axis.Z), C - 6, FLOOR, MIDDLE + 7);
            put(level, chunk, skull(Blocks.SKELETON_SKULL, 11), C - 5, FLOOR, MIDDLE + 6);
        }
    }
}

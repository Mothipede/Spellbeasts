package dev.spellbeasts.bookwild;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;

/** What makes each biome its own kind of land: pools, cracks, bones and dead wood. Made of the game's own blocks wherever those fit. */
public record LandmarkFeature(Kind kind, int spacing) implements Feature {
    /** {@code spacing}: at most one in every square of this many chunks, and never two close together. 0 to leave that to the placement. */
    public static final MapCodec<LandmarkFeature> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Kind.CODEC.fieldOf("kind").forGetter(LandmarkFeature::kind),
        Codec.INT.optionalFieldOf("spacing", 0).forGetter(LandmarkFeature::spacing)).apply(instance, LandmarkFeature::new));
    /** How many chunks at the edge of such a square always stay empty. */
    private static final int GAP = 3;
    /** How far down the red earth is torn open. */
    private static final int DEEPEST = 7;

    @Override
    public MapCodec<LandmarkFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        if (spacing > 0 && !isTurn(level.getSeed(), origin) || SmallFindFeature.isAtBigPlace(level, origin)) {
            return false;
        }
        Land land = new Land(level, random, origin);
        return switch (kind) {
            case CRACKED_EARTH -> {
                // The first level spot in this chunk, as few places are flat enough.
                for (int i = 0; i < 12; i++) {
                    if (land.crackedEarth()) {
                        yield true;
                    }
                    BlockPos other = new BlockPos((origin.getX() >> 4 << 4) + random.nextInt(16), origin.getY(), (origin.getZ() >> 4 << 4) + random.nextInt(16));
                    land = new Land(level, random, other);
                }
                yield false;
            }
            case RIBS -> land.ribs();
            case THORN_TREE -> land.thornTree();
            case DEAD_TREE -> land.deadTree();
            case FROZEN_POOL -> land.pool(2.6 + 2 * random.nextDouble(), BookwildBlocks.WHITE_ICE.defaultBlockState(), Blocks.SNOW_BLOCK.defaultBlockState());
            case ICE_CLUMP -> land.iceClump();
            case SNOW -> land.snow();
            case LAVA_POOL -> land.pool(1.7 + 1.5 * random.nextDouble(), Blocks.LAVA.defaultBlockState(), BookwildBlocks.PRESSED_PAPER.defaultBlockState());
            case LAVA_CRACK -> land.lavaCrack();
            case MAGMA_CRACK -> land.magmaCrack();
        };
    }

    /** Every square of chunks has one chunk whose turn it is. */
    private boolean isTurn(long seed, BlockPos pos) {
        int x = pos.getX() >> 4, z = pos.getZ() >> 4, squareX = Math.floorDiv(x, spacing), squareZ = Math.floorDiv(z, spacing);
        RandomSource turn = RandomSource.create(seed + squareX * 341873128712L + squareZ * 132897987541L + kind.ordinal());
        return x == squareX * spacing + turn.nextInt(spacing - GAP) && z == squareZ * spacing + turn.nextInt(spacing - GAP);
    }

    /** What to build. The names are used in {@code worldgen/feature}. */
    public enum Kind implements StringRepresentable {
        CRACKED_EARTH("cracked_earth"), RIBS("ribs"), THORN_TREE("thorn_tree"), DEAD_TREE("dead_tree"), FROZEN_POOL("frozen_pool"),
        ICE_CLUMP("ice_clump"), SNOW("snow"), LAVA_POOL("lava_pool"), LAVA_CRACK("lava_crack"), MAGMA_CRACK("magma_crack");

        static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        private final String name;

        Kind(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private record Land(WorldGenLevel level, RandomSource random, BlockPos origin) {
        /** The y of the highest block of land at this distance from the middle, below plants and trees, or below any fluid. */
        private int ground(int x, int z) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(origin.getX() + x, 0, origin.getZ() + z);
            pos.setY(level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, pos.getX(), pos.getZ()) - 1);
            while (pos.getY() > 1 && level.getBlockState(pos).isAir()) {
                pos.move(Direction.DOWN);
            }
            return pos.getY();
        }

        private BlockPos at(int x, int y, int z) {
            return new BlockPos(origin.getX() + x, y, origin.getZ() + z);
        }

        private void set(BlockPos pos, BlockState state) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }

        /** Nothing here may cut into buildings, other landmarks or a lake. */
        private boolean isLand(BlockPos pos) {
            BlockState state = level.getBlockState(pos);
            return (state.is(BookwildBlocks.PAPER_TURF) || state.is(BookwildBlocks.CRIMSON_MOSS) || state.is(BookwildBlocks.PRESSED_PAPER) || state.is(BookwildBlocks.PAPER_SOIL) || state.is(Blocks.MUD))
                && level.getFluidState(pos.above()).isEmpty();
        }

        private void clear(BlockPos ground, int height) {
            for (int up = 1; up <= height; up++) {
                if (!level.getBlockState(ground.above(up)).isAir()) {
                    set(ground.above(up), Blocks.AIR.defaultBlockState());
                }
            }
        }

        /** Uneven edges for something round: 0 in the middle, 1 at the edge. */
        private double far(int x, int z, double size, double turn) {
            double angle = Math.atan2(z, x);
            return Math.hypot(x, z) / (size * (1 + 0.2 * Math.sin(2 * angle + turn) + 0.12 * Math.sin(3 * angle - 2 * turn)));
        }

        /** A level field of dry red earth, torn open by a crooked ravine with side cracks. It gets wider below the surface. No soil or grass shows in it. */
        boolean crackedEarth() {
            int reach = 14, wide = 2 * reach + 1, y = ground(0, 0);
            double size = 9.5 + random.nextDouble() * 2, turn = random.nextDouble() * Mth.TWO_PI;
            boolean[][] field = new boolean[wide][wide];
            int wanted = 0, found = 0;
            for (int x = 1 - reach; x < reach; x++) {
                for (int z = 1 - reach; z < reach; z++) {
                    if (far(x, z, size, turn) + random.nextDouble() * 0.08 <= 1) {
                        wanted++;
                        if (level.getBlockState(at(x, y + 1, z)).is(BookwildBlocks.PRESSED_PAPER)) {
                            // No boulders in the middle of it.
                            return false;
                        }
                        if (isLevelTurf(x, y, z)) {
                            field[x + reach][z + reach] = true;
                            found++;
                        }
                    }
                }
            }
            if (found < wanted * 0.8) {
                return false;
            }
            boolean[][][] hollow = new boolean[wide][wide][DEEPEST + 1];
            double heading = random.nextDouble() * Mth.TWO_PI;
            // Starts off the middle, so that both arms are of different lengths.
            double startX = random.nextDouble() * 4 - 2, startZ = random.nextDouble() * 4 - 2;
            ravine(field, hollow, startX, startZ, heading, 1.9, DEEPEST, true);
            ravine(field, hollow, startX, startZ, heading + Math.PI + random.nextDouble() - 0.5, 1.8, DEEPEST, true);
            // No single blocks left standing between two cracks.
            for (int i = 1; i < wide - 1; i++) {
                for (int j = 1; j < wide - 1; j++) {
                    for (int down = 0; down <= DEEPEST; down++) {
                        int open = (hollow[i - 1][j][down] ? 1 : 0) + (hollow[i + 1][j][down] ? 1 : 0) + (hollow[i][j - 1][down] ? 1 : 0) + (hollow[i][j + 1][down] ? 1 : 0);
                        hollow[i][j][down] |= open >= 3 && isInside(field, i, j);
                    }
                }
            }
            for (int x = 1 - reach; x < reach; x++) {
                for (int z = 1 - reach; z < reach; z++) {
                    if (!field[x + reach][z + reach]) {
                        continue;
                    }
                    BlockPos top = at(x, y, z);
                    clear(top, 2);
                    set(top, earth(x, 0, z, turn));
                    if (random.nextInt(50) == 0 && !hollow[x + reach][z + reach][0]) {
                        set(top.above(), Blocks.DEAD_BUSH.defaultBlockState());
                    }
                }
            }
            // First all walls and floors, then the air between them.
            for (int pass = 0; pass < 2; pass++) {
                for (int x = 1 - reach; x < reach; x++) {
                    for (int z = 1 - reach; z < reach; z++) {
                        for (int down = 0; down <= DEEPEST; down++) {
                            if (!hollow[x + reach][z + reach][down]) {
                                continue;
                            }
                            BlockPos pos = at(x, y - down, z);
                            if (pass == 1) {
                                set(pos, Blocks.AIR.defaultBlockState());
                                continue;
                            }
                            for (Direction side : Direction.values()) {
                                BlockPos wall = pos.relative(side);
                                if (wall.getY() < y && level.getBlockState(wall).canOcclude()) {
                                    set(wall, earth(x + side.getStepX(), y - wall.getY(), z + side.getStepZ(), turn));
                                }
                            }
                        }
                    }
                }
            }
            return true;
        }

        /** Walks a crooked line from here and hollows the ground out along it, until it leaves the field. Side cracks branch off. */
        private void ravine(boolean[][] field, boolean[][][] hollow, double x, double z, double heading, double width, double depth, boolean isMain) {
            int reach = field.length / 2, length = isMain ? 13 + random.nextInt(4) : 6 + random.nextInt(5);
            double angle = heading, swell = random.nextDouble() * Mth.TWO_PI;
            for (int step = 0; step < length; step++) {
                // Shallower towards the end, in steps one can climb, and now wider, now narrower.
                double left = 1 - (double) step / length, here = Math.max(0.7, width * (0.45 + 0.55 * left) * (0.8 + 0.45 * Math.sin(step * 0.9 + swell)));
                int deep = (int) Math.round(Math.min(depth, 1 + left * length * 0.55) - random.nextDouble() * 0.8);
                for (int down = 0; down <= deep; down++) {
                    double low = deep < 3 ? 0 : (double) down / deep;
                    // A narrow mouth, a wide belly and a rounded floor.
                    double radius = here * (0.75 + 1.1 * Math.sin(Math.min(1, low) * 2.4)) * (down == deep ? 0.8 : 1);
                    for (int i = Mth.floor(x - radius); i <= Mth.floor(x + radius); i++) {
                        for (int j = Mth.floor(z - radius); j <= Mth.floor(z + radius); j++) {
                            boolean isHere = i == Mth.floor(x) && j == Mth.floor(z) || Math.hypot(i + 0.5 - x, j + 0.5 - z) < radius - random.nextDouble() * 0.15;
                            if (isHere && isInside(field, i + reach, j + reach) && isLand(at(i, ground(0, 0) - down - 1, j))) {
                                hollow[i + reach][j + reach][down] = true;
                            }
                        }
                    }
                }
                if (isMain && step % 4 == 3) {
                    ravine(field, hollow, x, z, angle + (random.nextBoolean() ? 1 : -1) * (0.9 + random.nextDouble() * 0.7), 0.8, Math.max(1, deep - 1), false);
                }
                angle += (random.nextDouble() - 0.5) * 1.7 + (heading - angle) * 0.2;
                x += Math.cos(angle) * 0.9;
                z += Math.sin(angle) * 0.9;
                if (!isInside(field, Mth.floor(x) + reach, Mth.floor(z) + reach)) {
                    return;
                }
            }
        }

        private static boolean isInside(boolean[][] field, int i, int j) {
            return i > 0 && j > 0 && i < field.length - 1 && j < field.length - 1 && field[i][j] && field[i - 1][j] && field[i + 1][j] && field[i][j - 1] && field[i][j + 1];
        }

        /** Mottled on top, and in layers below, like in the dry hills of the Overworld. */
        private BlockState earth(int x, int down, int z, double turn) {
            if (down == 0) {
                double tone = Math.sin(x * 0.7 + turn) + Math.sin(z * 0.6 - turn) + random.nextDouble();
                return tone > 0.3 ? Blocks.DYED_TERRACOTTA.pick(DyeColor.RED).defaultBlockState() : Blocks.TERRACOTTA.defaultBlockState();
            }
            int layer = down + (int) Math.round(0.6 * Math.sin(x * 0.35 + turn) + 0.6 * Math.sin(z * 0.3));
            return layer <= 2 ? Blocks.DYED_TERRACOTTA.pick(DyeColor.RED).defaultBlockState() : layer == 3 ? Blocks.TERRACOTTA.defaultBlockState() : Blocks.DYED_TERRACOTTA.pick(DyeColor.BROWN).defaultBlockState();
        }

        /** Grass at this height with nothing solid on it, and no step beside it whose soil would show. */
        private boolean isLevelTurf(int x, int y, int z) {
            BlockPos pos = at(x, y, z);
            return level.getBlockState(pos).is(BookwildBlocks.PAPER_TURF) && !level.getBlockState(pos.above()).canOcclude()
                && Direction.Plane.HORIZONTAL.stream().allMatch(side -> level.getBlockState(pos.relative(side)).canOcclude() && !level.getBlockState(pos.relative(side).above()).canOcclude());
        }

        /** The ribs of something huge, half sunk into the ground. Some have broken off. */
        boolean ribs() {
            boolean alongX = random.nextBoolean();
            int pairs = random.nextBoolean() ? 6 : 9;
            int middle = ground(0, 0);
            for (int i = -1; i <= 1; i++) {
                int end = i * pairs;
                if (Math.abs(ground(alongX ? end : 0, alongX ? 0 : end) - middle) > 2) {
                    return false;
                }
            }
            Direction.Axis spine = alongX ? Direction.Axis.X : Direction.Axis.Z, across = alongX ? Direction.Axis.Z : Direction.Axis.X;
            for (int i = -pairs; i <= pairs; i++) {
                int ground = ground(alongX ? i : 0, alongX ? 0 : i);
                if (isLand(at(alongX ? i : 0, ground, alongX ? 0 : i)) && random.nextInt(5) != 0) {
                    bone(alongX ? i : 0, ground, alongX ? 0 : i, spine);
                }
                if ((i + pairs) % 3 != 0) {
                    continue;
                }
                // Biggest at the chest, smaller towards both ends.
                double size = Math.cos(i / (pairs + 1.0) * 1.15);
                double wide = 1.5 + 3.5 * size, high = 2 + 6.5 * size;
                for (int side = -1; side <= 1; side += 2) {
                    double end = random.nextInt(4) == 0 ? 0.35 + random.nextDouble() * 0.25 : 0.86;
                    int lastOut = -1, lastUp = -1;
                    // Up in a bow: out from the spine, then in again above it, but the two sides never meet.
                    for (double along = 0.12; along <= end; along += 0.02) {
                        int out = (int) Math.round(Math.sin(along * Math.PI) * wide), up = (int) Math.round((1 - Math.cos(along * Math.PI)) / 2 * high);
                        if (out != lastOut || up != lastUp) {
                            if (lastOut >= 0 && out != lastOut && up != lastUp) {
                                bone(alongX ? i : side * lastOut, middle + up, alongX ? side * lastOut : i, Direction.Axis.Y);
                            }
                            bone(alongX ? i : side * out, middle + up, alongX ? side * out : i, out == lastOut || lastOut < 0 ? Direction.Axis.Y : across);
                            lastOut = out;
                            lastUp = up;
                        }
                    }
                }
            }
            return true;
        }

        private void bone(int x, int y, int z, Direction.Axis axis) {
            set(at(x, y, z), Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis));
        }

        private boolean isTreeGround() {
            BlockPos under = at(0, ground(0, 0), 0);
            return isLand(under) && BlockPos.betweenClosedStream(under.offset(-1, 1, -1), under.offset(1, 8, 1)).noneMatch(pos -> level.getBlockState(pos).canOcclude());
        }

        /** A black tree with thorny bark, long thorns only out of the cut ends of its limbs, a thin golden crown and brambles at its foot. */
        boolean thornTree() {
            if (!isTreeGround()) {
                return false;
            }
            int height = 5 + random.nextInt(3);
            BlockPos end = trunk(BookwildBlocks.THORNY_BLACK_LOG, height);
            List<BlockPos> wood = new ArrayList<>();
            for (int down = 0; down < height - 1; down++) {
                wood.add(end.below(down));
            }
            Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            crown(end, 2);
            for (int i = 0; i < 4; i++, side = side.getClockWise()) {
                if (i < 2 || random.nextInt(3) != 0) {
                    crown(limb(BookwildBlocks.THORNY_BLACK_LOG, end.below(1 + i % 3), side, 2 + random.nextInt(2), 1, wood), 1);
                }
            }
            for (BlockPos log : wood) {
                Direction.Axis grain = level.getBlockState(log).getValue(RotatedPillarBlock.AXIS);
                for (Direction out : Direction.values()) {
                    BlockPos pos = log.relative(out);
                    if (out != Direction.UP && out.getAxis() == grain && random.nextInt(4) != 0 && level.isEmptyBlock(pos)) {
                        set(pos, BookwildBlocks.BRAMBLE.defaultBlockState().setValue(BrambleBlock.FACING, out));
                    }
                }
            }
            for (int i = 0; i < 6; i++) {
                int x = random.nextInt(9) - 4, z = random.nextInt(9) - 4;
                BlockPos foot = at(x, ground(x, z) + 1, z);
                // No two side by side or corner to corner: a group, never a row.
                boolean isAlone = BlockPos.betweenClosedStream(foot.offset(-1, -1, -1), foot.offset(1, 1, 1)).noneMatch(pos -> level.getBlockState(pos).is(BookwildBlocks.BRAMBLE));
                if (isAlone && isLand(foot.below()) && level.isEmptyBlock(foot) && level.getBlockState(foot.below()).is(BlockTags.SUPPORTS_VEGETATION)) {
                    set(foot, BookwildBlocks.BRAMBLE.defaultBlockState());
                }
            }
            return true;
        }

        private void crown(BlockPos middle, int size) {
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-size, 1, -size), middle.offset(size, 1, size))) {
                int across = Math.abs(pos.getX() - middle.getX()) + Math.abs(pos.getZ() - middle.getZ());
                if (across < 2 * size && random.nextInt(8) != 0 && level.isEmptyBlock(pos)) {
                    set(pos.immutable(), BookwildBlocks.GOLDEN_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                }
            }
        }

        /** A pale trunk with a few broken branches and no leaves. On the beach, or in the oil right beside it. */
        boolean deadTree() {
            BlockPos under = at(0, ground(0, 0), 0);
            int deep = 0;
            while (!level.getFluidState(under.above(deep + 1)).isEmpty()) {
                deep++;
            }
            if (deep > 2 || deep == 0 && !isTreeGround() || !isAtShore(deep > 0)) {
                return false;
            }
            int height = 6 + random.nextInt(4);
            BlockPos end = trunk(BookwildBlocks.PAPER_LOG, deep + height);
            Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            // The limbs start at different heights, so that it doesn't look like a candlestick.
            for (int down = 1; down < height - 1; down += 2) {
                int length = 1 + random.nextInt(2);
                BlockPos tip = limb(BookwildBlocks.PAPER_LOG, end.below(down), side, length, length, new ArrayList<>());
                set(tip.above(), BookwildBlocks.PAPER_LOG.defaultBlockState());
                side = random.nextInt(3) == 0 ? side.getClockWise() : side.getOpposite();
            }
            return true;
        }

        /** From the oil, land right beside it; from the land, oil at most four blocks away. */
        private boolean isAtShore(boolean isInOil) {
            int near = isInOil ? 1 : 4;
            for (int x = -near; x <= near; x++) {
                for (int z = -near; z <= near; z++) {
                    BlockPos ground = at(x, ground(x, z), z);
                    if (level.getFluidState(ground.above()).isEmpty() == isInOil && (!isInOil || isLand(ground))) {
                        return true;
                    }
                }
            }
            return false;
        }

        /** Returns the highest log. */
        private BlockPos trunk(Block log, int height) {
            BlockPos foot = at(0, ground(0, 0), 0);
            for (int up = 1; up <= height; up++) {
                set(foot.above(up), log.defaultBlockState());
            }
            return foot.above(height);
        }

        /** Goes out, and up at a slant after the first {@code flat} logs. Returns its tip, and adds its logs to {@code wood}. */
        private BlockPos limb(Block log, BlockPos from, Direction side, int length, int flat, List<BlockPos> wood) {
            BlockPos pos = from;
            for (int i = 0; i < length; i++) {
                pos = pos.relative(side);
                if (i >= flat) {
                    // Every log touches the one before it with a whole side.
                    set(pos, log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, side.getAxis()));
                    wood.add(pos);
                    pos = pos.above();
                }
                set(pos, i < flat ? log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, side.getAxis()) : log.defaultBlockState());
                wood.add(pos);
            }
            return pos;
        }

        /** A small pool level with the ground, with an uneven rim. Only where the land is flat enough to hold it. */
        boolean pool(double size, BlockState filling, BlockState rim) {
            double turn = random.nextDouble() * Mth.TWO_PI, edge = 1 + 1.3 / size;
            int lowest = 999, highest = 0;
            for (int x = -8; x <= 8; x++) {
                for (int z = -8; z <= 8; z++) {
                    if (far(x, z, size, turn) <= edge + 0.3) {
                        int y = ground(x, z);
                        lowest = Math.min(lowest, y);
                        highest = Math.max(highest, y);
                        if (!isLand(at(x, y, z))) {
                            return false;
                        }
                    }
                }
            }
            if (highest - lowest > 1) {
                return false;
            }
            for (int x = -8; x <= 8; x++) {
                for (int z = -8; z <= 8; z++) {
                    double far = far(x, z, size, turn);
                    BlockPos top = at(x, lowest, z);
                    if (far <= 1) {
                        clear(top, 3);
                        set(top, filling);
                        set(top.below(), far < 0.6 ? filling : BookwildBlocks.PRESSED_PAPER.defaultBlockState());
                        set(top.below(2), BookwildBlocks.PRESSED_PAPER.defaultBlockState());
                    } else if (far <= edge && random.nextInt(5) != 0) {
                        set(at(x, ground(x, z), z), rim);
                    }
                }
            }
            return true;
        }

        /** A few small points of ice around one or two lumps. */
        boolean iceClump() {
            BlockState ice = BookwildBlocks.WHITE_ICE.defaultBlockState();
            int lumps = 1 + random.nextInt(3);
            for (int i = 0; i < lumps + 6; i++) {
                int x = i == 0 ? 0 : random.nextInt(i < lumps ? 3 : 5) - (i < lumps ? 1 : 2), z = i == 0 ? 0 : random.nextInt(i < lumps ? 3 : 5) - (i < lumps ? 1 : 2);
                BlockPos under = at(x, ground(x, z), z);
                if (!isLand(under) && !level.getBlockState(under).is(BookwildBlocks.WHITE_ICE) || !level.isEmptyBlock(under.above())) {
                    continue;
                }
                BlockPos pos = under.above();
                if (i < lumps) {
                    set(pos, ice);
                    pos = pos.above();
                }
                int points = random.nextInt(i < lumps ? 3 : 2) + (i < lumps ? 0 : 1);
                for (int up = 0; up < points; up++) {
                    set(pos.above(up), BookwildBlocks.WHITE_ICE_SPIKE.defaultBlockState().setValue(SpikeBlock.HANGING, false).setValue(SpikeBlock.THICK, points - 1 - up));
                }
            }
            return true;
        }

        /** Thin snow that thins out towards its edges. Comes last, so it lies around the plants. */
        boolean snow() {
            double size = 4 + random.nextDouble() * 4, turn = random.nextDouble() * Mth.TWO_PI;
            for (int x = -11; x <= 11; x++) {
                for (int z = -11; z <= 11; z++) {
                    double far = far(x, z, size, turn);
                    BlockPos pos = at(x, ground(x, z) + 1, z);
                    if (far + random.nextDouble() * 0.45 < 1.1 && isLand(pos.below()) && level.isEmptyBlock(pos)) {
                        set(pos, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, far < 0.45 && random.nextInt(3) != 0 ? 2 : 1));
                    }
                }
            }
            return true;
        }

        /** A split in level ground with lava at the bottom: two or three blocks wide, and narrow only at its ends. */
        boolean lavaCrack() {
            int reach = 13, y = ground(0, 0);
            boolean[][] split = new boolean[2 * reach + 1][2 * reach + 1];
            double turn = random.nextDouble() * Mth.TWO_PI;
            int steps = 12 + random.nextInt(5);
            for (int half = 0; half < 2; half++) {
                double main = turn + half * Math.PI, angle = main, x = 0.5, z = 0.5;
                for (int step = 0; step < steps; step++) {
                    double radius = 1.55 - 1.1 * step / steps;
                    for (int i = Mth.floor(x - radius); i <= Mth.floor(x + radius); i++) {
                        for (int j = Mth.floor(z - radius); j <= Mth.floor(z + radius); j++) {
                            boolean isHere = i == Mth.floor(x) && j == Mth.floor(z) || Math.hypot(i + 0.5 - x, j + 0.5 - z) < radius;
                            if (isHere && Math.max(Math.abs(i), Math.abs(j)) < reach && holdsLava(i, y, j)) {
                                split[i + reach][j + reach] = true;
                            }
                        }
                    }
                    angle += (random.nextDouble() - 0.5) * 1.2 + (main - angle) * 0.25;
                    x += Math.cos(angle) * 0.8;
                    z += Math.sin(angle) * 0.8;
                }
            }
            List<BlockPos> cells = new ArrayList<>();
            if (split[reach][reach]) {
                // Only what hangs together with the middle, so that a step in the ground doesn't leave loose holes behind it.
                split[reach][reach] = false;
                cells.add(at(0, y, 0));
                for (int next = 0; next < cells.size(); next++) {
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        BlockPos beside = cells.get(next).relative(side);
                        int i = beside.getX() - origin.getX() + reach, j = beside.getZ() - origin.getZ() + reach;
                        if (split[i][j]) {
                            split[i][j] = false;
                            cells.add(beside);
                        }
                    }
                }
            }
            if (cells.size() < 28) {
                return false;
            }
            for (BlockPos top : cells) {
                for (BlockPos rim : BlockPos.betweenClosed(top.offset(-1, 0, -1), top.offset(1, 0, 1))) {
                    if (isLand(rim)) {
                        set(rim.immutable(), BookwildBlocks.PRESSED_PAPER.defaultBlockState());
                    }
                }
            }
            for (BlockPos top : cells) {
                clear(top, 2);
                set(top, Blocks.AIR.defaultBlockState());
                set(top.below(), Blocks.LAVA.defaultBlockState());
                set(top.below(2), BookwildBlocks.PRESSED_PAPER.defaultBlockState());
            }
            return true;
        }

        /** Land at this height, with solid ground on all sides, so that nothing can flow out. */
        private boolean holdsLava(int x, int y, int z) {
            BlockPos pos = at(x, y, z);
            return isLand(pos) && !level.getBlockState(pos.above()).canOcclude()
                && BlockPos.betweenClosedStream(pos.offset(-1, -1, -1), pos.offset(1, 0, 1)).allMatch(this::isLand);
        }

        /** A jagged split in the side of a mountain, one or two blocks deep, with magma glowing at the back of it. */
        boolean magmaCrack() {
            for (Direction inward : Direction.Plane.HORIZONTAL.shuffledCopy(random)) {
                for (int distance = 0; distance < 8; distance++) {
                    int foot = ground(inward.getStepX() * distance, inward.getStepZ() * distance);
                    int behind = ground(inward.getStepX() * (distance + 3), inward.getStepZ() * (distance + 3));
                    BlockPos start = at(inward.getStepX() * distance, foot, inward.getStepZ() * distance);
                    if (behind - foot >= 10 && isEvenWall(start, inward)) {
                        return cutInto(start, inward, Math.min(behind - foot, 26));
                    }
                }
            }
            return false;
        }

        /** Not a corner or a gully, where a split would come out at the side. */
        private boolean isEvenWall(BlockPos foot, Direction inward) {
            for (int up = 2; up <= 8; up += 3) {
                int nearest = 99, farthest = -99;
                for (int side = -2; side <= 3; side++) {
                    int face = face(foot.above(up).relative(inward.getClockWise(), side), inward, -2);
                    nearest = Math.min(nearest, face);
                    farthest = Math.max(farthest, face);
                }
                if (farthest - nearest > 2 || nearest == -2) {
                    return false;
                }
            }
            return true;
        }

        /** Plans the whole split first and only cuts it if it is long enough, with rock around every bit of magma. */
        private boolean cutInto(BlockPos foot, Direction inward, int height) {
            Direction aside = inward.getClockWise();
            int from = 0, start = 1 + random.nextInt(2), end = height - 1 - random.nextInt(2), drift = random.nextBoolean() ? 1 : -1, back = 0;
            List<BlockPos> glow = new ArrayList<>();
            int rows = 0;
            for (int up = start; up <= end; up++) {
                // Narrow at both ends and widest in the middle.
                double belly = Math.sin(Math.PI * (up - start + 0.5) / (end - start + 1));
                int wide = belly > 0.6 ? 2 : 1, before = from;
                if (random.nextInt(9) < 2) {
                    from += random.nextInt(4) == 0 ? -drift : drift;
                }
                // Overlaps the row below it, so the split never breaks off.
                int left = Math.min(from, before), right = Math.max(from, before) + wide - 1, deepest = -99;
                // Also the rock on both sides of it.
                for (int side = left - 1; side <= right + 1; side++) {
                    deepest = Math.max(deepest, face(foot.above(up).relative(aside, side), inward, rows == 0 ? -2 : back - 6));
                }
                if (deepest == 99) {
                    // Nothing to cut into any more: a ledge, or the top.
                    break;
                }
                // The glow stays straight above the row below it, and only steps back where the mountain does.
                if (rows == 0 || back < deepest + 1) {
                    back = deepest + 2;
                }
                List<BlockPos> row = new ArrayList<>();
                for (int side = left; side <= right; side++) {
                    row.add(foot.above(up).relative(aside, side).relative(inward, back));
                }
                if (!row.stream().allMatch(pos -> isDeepInRock(pos, inward))) {
                    break;
                }
                glow.addAll(row);
                rows++;
            }
            boolean isFree = BlockPos.betweenClosedStream(foot.offset(-8, 0, -8), foot.offset(8, height, 8)).noneMatch(pos -> isNear(pos) && level.getBlockState(pos).is(Blocks.MAGMA_BLOCK));
            if (rows < 8 || !isFree) {
                return false;
            }
            glow.forEach(pos -> cutOne(pos, inward));
            return true;
        }

        /** Rock behind it, above and below it and on both sides, so that the glow shows only through the split. */
        private boolean isDeepInRock(BlockPos pos, Direction inward) {
            for (Direction side : Direction.values()) {
                if (side != inward.getOpposite() && !isRock(pos.relative(side))) {
                    return false;
                }
            }
            // The walls of the split reach at least one block in front of the glow.
            BlockPos front = pos.relative(inward.getOpposite());
            return isRock(pos) && isRock(front) && isRock(front.relative(inward.getClockWise())) && isRock(front.relative(inward.getCounterClockWise())) && isRock(pos.relative(inward, 2));
        }

        private boolean isRock(BlockPos pos) {
            return isNear(pos) && isLand(pos);
        }

        /** How far inward the rock begins, or 99. */
        private int face(BlockPos from, Direction inward, int start) {
            for (int i = start; i < start + 12; i++) {
                BlockPos in = from.relative(inward, i);
                if (isNear(in) && isLand(in)) {
                    return i;
                }
            }
            return 99;
        }

        /** Worldgen may only touch the chunks around this one. */
        private boolean isNear(BlockPos pos) {
            return Math.abs((pos.getX() >> 4) - (origin.getX() >> 4)) <= 1 && Math.abs((pos.getZ() >> 4) - (origin.getZ() >> 4)) <= 1;
        }

        /** Leaves magma here, and takes all rock in front of it away. */
        private void cutOne(BlockPos glow, Direction inward) {
            for (int i = 1; i < 9 && isNear(glow.relative(inward, -i)); i++) {
                if (isLand(glow.relative(inward, -i))) {
                    set(glow.relative(inward, -i), Blocks.AIR.defaultBlockState());
                }
            }
            set(glow, Blocks.MAGMA_BLOCK.defaultBlockState());
        }
    }
}

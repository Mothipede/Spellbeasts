package dev.spellbeasts.bookwild;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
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
import net.minecraft.world.phys.Vec3;

/** What makes each biome its own kind of land: pools, cracks, bones and dead wood. Made of the game's own blocks wherever those fit. */
public record LandmarkFeature(Kind kind) implements Feature {
    public static final MapCodec<LandmarkFeature> CODEC = Kind.CODEC.fieldOf("kind").xmap(LandmarkFeature::new, LandmarkFeature::kind);

    @Override
    public MapCodec<LandmarkFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        if (SmallFindFeature.isAtBigPlace(level, origin)) {
            return false;
        }
        Land land = new Land(level, random, origin);
        return switch (kind) {
            case CRACKED_EARTH -> land.crackedEarth();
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

        /** Plates of dry red earth, with the gaps between them one block deep. */
        boolean crackedEarth() {
            int reach = 11;
            double size = 6 + random.nextDouble() * 2.5, turn = random.nextDouble() * Mth.TWO_PI;
            List<Vec3> middles = new ArrayList<>();
            for (int x = -18; x <= 18; x += 6) {
                for (int z = -18; z <= 18; z += 6) {
                    middles.add(new Vec3(x + random.nextDouble() * 5 - 2.5, 0, z + random.nextDouble() * 5 - 2.5));
                }
            }
            for (int x = -reach; x <= reach; x++) {
                for (int z = -reach; z <= reach; z++) {
                    double far = far(x, z, size, turn);
                    BlockPos top = at(x, ground(x, z), z);
                    if (far + random.nextDouble() * 0.2 > 1.08 || !isLand(top)) {
                        continue;
                    }
                    double first = 99, second = 99;
                    for (Vec3 middle : middles) {
                        double distance = Math.hypot(x - middle.x, z - middle.z);
                        if (distance < first) {
                            second = first;
                            first = distance;
                        } else {
                            second = Math.min(second, distance);
                        }
                    }
                    if (second - first < 0.95 + 0.35 * Math.sin(x * 1.3 + z * 0.9 + turn) && far < 0.95) {
                        clear(top.below(), 1);
                        set(top.below(), Blocks.DYED_TERRACOTTA.pick(DyeColor.BROWN).defaultBlockState());
                    } else {
                        double tone = Math.sin(x * 0.7 + turn) + Math.sin(z * 0.6 - turn) + random.nextDouble();
                        set(top, tone > 0.3 ? Blocks.DYED_TERRACOTTA.pick(DyeColor.RED).defaultBlockState() : Blocks.TERRACOTTA.defaultBlockState());
                        if (random.nextInt(28) == 0) {
                            set(top.above(), Blocks.DEAD_BUSH.defaultBlockState());
                        }
                    }
                }
            }
            return true;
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

        /** Black limbs that spread under flat golden crowns, with black points on them and brambles at the foot. */
        boolean thornTree() {
            if (!isTreeGround()) {
                return false;
            }
            int height = 5 + random.nextInt(3);
            BlockPos end = trunk(BookwildBlocks.BLACK_LOG, height);
            List<BlockPos> wood = new ArrayList<>();
            Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            for (int i = 0; i < 4; i++, side = side.getClockWise()) {
                if (i < 2 || random.nextBoolean()) {
                    crown(limb(BookwildBlocks.BLACK_LOG, end.below(i % 2), side, 3 + random.nextInt(2), 2, wood), 1 + random.nextInt(2));
                }
            }
            for (BlockPos log : wood) {
                point(log.above(), false);
                point(log.below(), true);
            }
            for (int i = 0; i < 7; i++) {
                int x = random.nextInt(7) - 3, z = random.nextInt(7) - 3;
                BlockPos foot = at(x, ground(x, z) + 1, z);
                if (isLand(foot.below()) && level.isEmptyBlock(foot) && level.getBlockState(foot.below()).is(BlockTags.SUPPORTS_VEGETATION)) {
                    set(foot, BookwildBlocks.BRAMBLE.defaultBlockState());
                }
            }
            return true;
        }

        private void point(BlockPos pos, boolean hanging) {
            if (random.nextInt(6) != 0 && level.isEmptyBlock(pos)) {
                set(pos, CaveBlocks.BLACK_SPIKE.defaultBlockState().setValue(SpikeBlock.HANGING, hanging));
            }
        }

        private void crown(BlockPos middle, int size) {
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-size, 1, -size), middle.offset(size, 1, size))) {
                int across = Math.abs(pos.getX() - middle.getX()) + Math.abs(pos.getZ() - middle.getZ());
                if (across < 2 * size && random.nextInt(8) != 0 && level.isEmptyBlock(pos)) {
                    set(pos.immutable(), BookwildBlocks.GOLDEN_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                }
            }
        }

        /** A pale trunk with a few broken branches and no leaves. It also stands in shallow oil. */
        boolean deadTree() {
            BlockPos under = at(0, ground(0, 0), 0);
            int deep = 0;
            while (!level.getFluidState(under.above(deep + 1)).isEmpty()) {
                deep++;
            }
            if (deep > 3 || deep == 0 && !isTreeGround()) {
                return false;
            }
            int height = 6 + random.nextInt(4);
            BlockPos end = trunk(BookwildBlocks.PAPER_LOG, deep + height);
            Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            // The limbs start at different heights, so that it doesn't look like a candlestick.
            for (int down = 1; down < height - 1; down += 1 + random.nextInt(2)) {
                limb(BookwildBlocks.PAPER_LOG, end.below(down), side, 2 + random.nextInt(2), 1, new ArrayList<>());
                side = random.nextInt(3) == 0 ? side.getOpposite() : side.getClockWise();
            }
            return true;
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

        /** A split in the ground with lava at the bottom. */
        boolean lavaCrack() {
            double turn = random.nextDouble() * Mth.TWO_PI;
            for (int half = 0; half < 2; half++) {
                double angle = turn + half * Math.PI, x = 0.5, z = 0.5;
                for (int step = 0; step < 14 + random.nextInt(8); step++) {
                    split((int) Math.floor(x), (int) Math.floor(z));
                    angle += (random.nextDouble() - 0.5) * 1.1 + (turn + half * Math.PI - angle) * 0.25;
                    x += Math.cos(angle) * 0.7;
                    z += Math.sin(angle) * 0.7;
                }
            }
            return true;
        }

        private void split(int x, int z) {
            BlockPos top = at(x, ground(x, z), z);
            if (!isLand(top)) {
                return;
            }
            boolean isFlat = true;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                int near = ground(x + side.getStepX(), z + side.getStepZ());
                BlockPos beside = at(x + side.getStepX(), near, z + side.getStepZ());
                isFlat &= near >= top.getY() || level.getFluidState(beside).is(FluidTags.LAVA);
                if (isLand(beside)) {
                    set(beside, random.nextInt(9) == 0 ? Blocks.MAGMA_BLOCK.defaultBlockState() : BookwildBlocks.PRESSED_PAPER.defaultBlockState());
                }
            }
            if (isFlat) {
                clear(top, 1);
                set(top, Blocks.AIR.defaultBlockState());
                set(top.below(), Blocks.LAVA.defaultBlockState());
                set(top.below(2), BookwildBlocks.PRESSED_PAPER.defaultBlockState());
            } else {
                set(top, BookwildBlocks.PRESSED_PAPER.defaultBlockState());
            }
        }

        /** A thin vein that climbs over the bare rock and up its walls. */
        boolean magmaCrack() {
            for (int arm = 0; arm < 2; arm++) {
                BlockPos pos = at(0, ground(0, 0), 0);
                Vec3 way = new Vec3(random.nextGaussian(), arm == 0 ? 1.2 : random.nextGaussian() * 0.8, random.nextGaussian()).normalize();
                for (int step = 0; step < 26; step++) {
                    if (level.getBlockState(pos).is(BookwildBlocks.PRESSED_PAPER)) {
                        set(pos, Blocks.MAGMA_BLOCK.defaultBlockState());
                    }
                    BlockPos best = null;
                    double most = -9;
                    for (BlockPos next : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
                        BlockState state = level.getBlockState(next);
                        if (Math.max(Math.abs(next.getX() - origin.getX()), Math.abs(next.getZ() - origin.getZ())) > 14
                            || !state.is(BookwildBlocks.PRESSED_PAPER) || !isOpen(next) || next.distManhattan(pos) > 2 || step > 2 && BlockPos.betweenClosedStream(next.offset(-1, -1, -1), next.offset(1, 1, 1)).filter(p -> level.getBlockState(p).is(Blocks.MAGMA_BLOCK)).count() > 3) {
                            continue;
                        }
                        Vec3 to = Vec3.atLowerCornerOf(next.subtract(pos)).normalize();
                        double fit = to.dot(way) + random.nextDouble() * 0.7 + (next.distManhattan(pos) == 1 ? 0.5 : 0);
                        if (fit > most) {
                            most = fit;
                            best = next.immutable();
                        }
                    }
                    if (best == null || most < -0.2) {
                        break;
                    }
                    // Fills the corner of a slanting step, so that the vein has no gaps.
                    for (BlockPos corner : List.of(new BlockPos(pos.getX(), best.getY(), pos.getZ()), new BlockPos(best.getX(), pos.getY(), best.getZ()), new BlockPos(best.getX(), pos.getY(), pos.getZ()))) {
                        if (best.distManhattan(pos) == 2 && corner.distManhattan(pos) == 1 && corner.distManhattan(best) == 1 && level.getBlockState(corner).is(BookwildBlocks.PRESSED_PAPER)) {
                            set(corner, Blocks.MAGMA_BLOCK.defaultBlockState());
                            break;
                        }
                    }
                    pos = best;
                }
            }
            return true;
        }

        private boolean isOpen(BlockPos pos) {
            for (Direction side : Direction.values()) {
                if (side != Direction.DOWN && level.isEmptyBlock(pos.relative(side))) {
                    return true;
                }
            }
            return false;
        }
    }
}

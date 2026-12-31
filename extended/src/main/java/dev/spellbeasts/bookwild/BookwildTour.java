package dev.spellbeasts.bookwild;

import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The places {@code /spellbeasts bookwild <place>} can take you to, for looking around without a long walk. */
public enum BookwildTour {
    RED_FOREST(BookwildModule.PAPER_FOREST),
    WHITE_GROVE(BookwildModule.BLANK_PAGE),
    BLACK_SPIRES(BookwildModule.BLACK_SPIRES),
    BLACK_LAKES(BookwildModule.INK_FEN),
    GOLDEN_PLAINS(BookwildModule.GOLDEN_PLAINS),
    CAVES(null);

    private final @Nullable ResourceKey<Biome> biome;

    BookwildTour(@Nullable ResourceKey<Biome> biome) {
        this.biome = biome;
    }

    /** Only for players who are in the Bookwild. */
    void visit(ServerPlayer player) {
        ServerLevel wild = player.level();
        BlockPos spot;
        float turn;
        if (biome == null) {
            Vec3[] hall = CaveFeature.nearestHall(wild.getSeed(), player.getX(), player.getZ());
            spot = floorNear(wild, BlockPos.containing(hall[0]));
            turn = (float) Math.toDegrees(Math.atan2(-hall[1].x, hall[1].z));
        } else {
            spot = landNear(wild, middleOf(wild, biome));
            turn = longestView(wild, spot);
        }
        player.teleportTo(wild, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), turn, 0, true);
    }

    /** On the ground of the nearest place that has this biome all around it. Asks the biome source, so it makes only a few chunks. */
    public static BlockPos middleOf(ServerLevel wild, ResourceKey<Biome> biome) {
        var exact = wild.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(wild.getChunkSource().randomState());
        BlockPos best = BlockPos.ZERO;
        int most = -1;
        for (BlockPos pos : BlockPos.spiralAround(BlockPos.ZERO, 40, Direction.EAST, Direction.SOUTH)) {
            int same = 0;
            for (int i = 0; i < 24; i++) {
                double angle = i * Math.PI / 4, far = 16 * (1 + i / 8);
                int x = pos.getX() * 16 + (int) (Math.cos(angle) * far), z = pos.getZ() * 16 + (int) (Math.sin(angle) * far);
                same += exact.getNoiseBiome(QuartPos.fromBlock(x), 12, QuartPos.fromBlock(z)).is(biome) ? 1 : 0;
            }
            if (same > most && isOutside(ground(wild, pos.getX() * 16, pos.getZ() * 16))) {
                most = same;
                best = new BlockPos(pos.getX() * 16, 0, pos.getZ() * 16);
            }
        }
        return best.atY(top(wild, best.getX(), best.getZ()) + 1);
    }

    /** Not on a roof or in a room of a building, whose floors are none of these. */
    private static boolean isOutside(BlockState ground) {
        return isLand(ground) || ground.is(BookwildBlocks.INK);
    }

    private static boolean isLand(BlockState ground) {
        return ground.is(BookwildBlocks.PAPER_TURF) || ground.is(BookwildBlocks.CRIMSON_MOSS);
    }

    private static int top(ServerLevel wild, int x, int z) {
        return wild.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    private static BlockState ground(ServerLevel wild, int x, int z) {
        return wild.getBlockState(new BlockPos(x, top(wild, x, z), z));
    }

    /** Beside the oil and not in it, not in a plant that hurts, and not right against a tree or a rock. */
    private static BlockPos landNear(ServerLevel wild, BlockPos middle) {
        return search(middle, column -> isLand(ground(wild, column.getX(), column.getZ()))
            && isFree(wild, column.setY(top(wild, column.getX(), column.getZ()) + 1))
            && BlockPos.betweenClosedStream(column.offset(-2, 1, -2), column.offset(2, 1, 2)).noneMatch(pos -> wild.getBlockState(pos).canOcclude()));
    }

    private static BlockPos floorNear(ServerLevel wild, BlockPos middle) {
        return search(middle, column -> {
            for (int y = 6; y < 36; y++) {
                if (wild.getBlockState(column.setY(y)).is(Blocks.CAVE_AIR) && isFree(wild, column) && wild.getBlockState(column.above(4)).isAir()
                    && wild.getBlockState(column.below()).canOcclude()) {
                    return true;
                }
            }
            return false;
        });
    }

    private static boolean isFree(ServerLevel wild, BlockPos feet) {
        return wild.getBlockState(feet).isAir() && wild.getBlockState(feet.above()).isAir();
    }

    /** The direction in which you can see the farthest, so that nobody arrives with a rock before their eyes. */
    private static float longestView(ServerLevel wild, BlockPos feet) {
        Vec3 eye = Vec3.atBottomCenterOf(feet).add(0, 1.6, 0);
        float best = 0;
        int longest = -1;
        for (int turn = 0; turn < 360; turn += 30) {
            int free = 0;
            for (int aside = -30; aside <= 30; aside += 15) {
                Vec3 step = Vec3.directionFromRotation(-3, turn + aside);
                int far = 1;
                while (far < 40 && !wild.getBlockState(BlockPos.containing(eye.add(step.scale(far)))).canOcclude()) {
                    far++;
                }
                free += far;
            }
            if (free > longest) {
                longest = free;
                best = turn;
            }
        }
        return best;
    }

    /** The first column that fits, from the middle outward. The test sets the height. */
    private static BlockPos search(BlockPos middle, Predicate<BlockPos.MutableBlockPos> fits) {
        for (BlockPos.MutableBlockPos column : BlockPos.spiralAround(middle, 40, Direction.EAST, Direction.SOUTH)) {
            // A copy, because the spiral goes on from the one it gave.
            BlockPos.MutableBlockPos spot = column.mutable();
            if (fits.test(spot)) {
                return spot.immutable();
            }
        }
        return middle;
    }
}

package dev.spellbeasts.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.binder.WildSites;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The places {@code /spellbeasts rune_wilds <place>} can take you to, for looking around without a long walk. */
public enum BookwildTour {
    RED_FOREST(BookwildModule.PAPER_FOREST, null),
    WHITE_GROVE(BookwildModule.BLANK_PAGE, null),
    BLACK_SPIRES(BookwildModule.BLACK_SPIRES, null),
    BLACK_LAKES(BookwildModule.INK_FEN, null),
    GOLDEN_PLAINS(BookwildModule.GOLDEN_PLAINS, null),
    CAVES(null, null),
    RUIN(null, "archivist_ruin"),
    ARENA(null, "open_arena"),
    ARENA_IN_LAKES_OR_SPIRES(null, "arena_in_lakes_or_spires"),
    CAVE_ARENA(null, "cave_arena");

    /** In the game's own steps of chunks, as for {@code /locate}. */
    private static final int SITE_SEARCH = 100;

    private final @Nullable ResourceKey<Biome> biome;

    private final @Nullable String structure;

    BookwildTour(@Nullable ResourceKey<Biome> biome, @Nullable String structure) {
        this.biome = biome;
        this.structure = structure;
    }

    /** Only for players who are in the Bookwild. */
    void visit(ServerPlayer player) {
        ServerLevel wild = player.level();
        BlockPos spot;
        float turn;
        if (structure != null) {
            StructureStart site = nearest(wild, player.blockPosition(), structure);
            if (site == null) {
                player.sendSystemMessage(Component.translatable("commands.spellbeasts.bookwild.nothing_near"));
                return;
            }
            BlockPos entrance = WildSites.entrance(site);
            spot = this == CAVE_ARENA ? entrance : search(entrance, column -> {
                int feet = top(wild, column.getX(), column.getZ()) + 1;
                return Math.abs(feet - entrance.getY()) <= 2 && isFree(wild, column.setY(feet));
            });
            BlockPos middle = site.getBoundingBox().getCenter();
            turn = (float) Math.toDegrees(Math.atan2(spot.getX() - middle.getX(), middle.getZ() - spot.getZ()));
        } else if (biome == null) {
            CaveFeature.Cave cave = CaveFeature.nearest(wild.getSeed(), CaveFeature.Land.of(wild), player.getX(), player.getZ());
            if (cave == null) {
                player.sendSystemMessage(Component.translatable("commands.spellbeasts.bookwild.nothing_near"));
                return;
            }
            spot = floorNear(wild, cave.middles().getFirst());
            turn = cave.yawOut();
        } else {
            spot = landNear(wild, middleOf(wild, biome));
            turn = longestView(wild, spot);
        }
        player.teleportTo(wild, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), turn, 0, true);
    }

    private static @Nullable StructureStart nearest(ServerLevel wild, BlockPos from, String name) {
        var structure = wild.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, Spellbeasts.id(name)));
        BlockPos found = wild.findNearestMapStructure(HolderSet.direct(structure), from, SITE_SEARCH, false);
        return found == null ? null : wild.getChunk(found).getStartForStructure(structure.value());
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
        return ground.is(BookwildBlocks.PAPER_TURF) || ground.is(BookwildBlocks.CRIMSON_MOSS) || ground.is(Blocks.SNOW_BLOCK) || ground.is(Blocks.GRAVEL);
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
            for (int y = 6; y < 40; y++) {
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

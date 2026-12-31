package dev.spellbeasts.bookwild;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.spellbeasts.binder.WildSiteStructure;
import dev.spellbeasts.places.BuiltPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;

/** The small sights that make a walk worth it: a corner to read in, a chest at the bottom of a black lake, a page that leads home. */
public record SmallFindFeature(Find find) implements Feature {
    public static final MapCodec<SmallFindFeature> CODEC = Find.CODEC.fieldOf("find").xmap(SmallFindFeature::new, SmallFindFeature::find);

    /** How uneven the ground under a sight may be. */
    private static final int MAX_SLOPE = 2;

    @Override
    public MapCodec<SmallFindFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        Site site = new Site(level, origin, facing, random);
        if (find != Find.INK_CHEST && (!site.isLevelGround() || isAtBigPlace(level, origin))) {
            return false;
        }
        switch (find) {
            case READING_NOOK -> site.readingNook();
            case INK_CHEST -> {
                return site.inkChest();
            }
            case WAY_OUT -> Doorways.buildPermanentPage(level, origin, facing);
        }
        return true;
    }

    /** Ruins and arenas move the land around them, and a small sight would be left hanging in the air. */
    private static boolean isAtBigPlace(WorldGenLevel level, BlockPos pos) {
        return level instanceof WorldGenRegion region
            && level.getLevel().structureManager().forWorldGenRegion(region).getStructureWithPieceAt(pos, structure -> structure.value() instanceof WildSiteStructure) != null;
    }

    /** What to build. The names are used in {@code worldgen/feature}. */
    public enum Find implements StringRepresentable {
        READING_NOOK("reading_nook"), INK_CHEST("ink_chest"), WAY_OUT("way_out");

        static final Codec<Find> CODEC = StringRepresentable.fromEnum(Find::values);
        private final String name;

        Find(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /** Where a sight stands and which way it faces. Builders use {@link #at} so they don't care about compass directions. */
    private record Site(WorldGenLevel level, BlockPos origin, Direction facing, RandomSource random) {
        private BlockPos at(int right, int up, int forward) {
            return origin.relative(facing, forward).relative(facing.getClockWise(), right).above(up);
        }

        private void set(int right, int up, int forward, BlockState state) {
            level.setBlock(at(right, up, forward), state, Block.UPDATE_CLIENTS);
        }

        /** Checks the four corners: dry, and close enough in height that nothing floats or drowns in the hill. */
        boolean isLevelGround() {
            for (int right = -2; right <= 2; right += 4) {
                for (int forward = -2; forward <= 2; forward += 4) {
                    BlockPos corner = at(right, 0, forward);
                    int height = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, corner.getX(), corner.getZ());
                    if (Math.abs(height - origin.getY()) > MAX_SLOPE || !level.getFluidState(corner.atY(height - 1)).isEmpty()) {
                        return false;
                    }
                }
            }
            return true;
        }

        /** Two seats by a lectern, with a corner of ordinary bookshelves behind them and a barrel of what the reader left. */
        void readingNook() {
            for (int right = -2; right <= 2; right++) {
                for (int forward = -2; forward <= 1; forward++) {
                    set(right, -1, forward, BookwildBlocks.SHELF_PLANKS.defaultBlockState());
                    for (int up = 0; up < 3; up++) {
                        set(right, up, forward, Blocks.AIR.defaultBlockState());
                    }
                }
                set(right, 0, -2, Blocks.BOOKSHELF.defaultBlockState());
                if (right != 2) {
                    set(right, 1, -2, right == 1 ? BuiltPiece.candles(2) : Blocks.BOOKSHELF.defaultBlockState());
                }
            }
            set(-2, 0, -1, Blocks.BOOKSHELF.defaultBlockState());
            set(-2, 1, -1, Blocks.LANTERN.defaultBlockState());
            BlockState seat = BookwildBlocks.SHELF_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing.getOpposite());
            set(-1, 0, -1, seat);
            set(1, 0, -1, seat);
            Finds.container(level, at(2, 0, -1), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), Finds.SMALL_LOOT, random);
            Finds.lectern(level, at(0, 0, 1), facing.getOpposite(), random);
        }

        /** A chest on the lake bed beside a mooring post with a lantern: the light is all you can see of it from above. */
        boolean inkChest() {
            int depth = 0;
            while (depth < 12 && !level.getFluidState(at(0, depth, 0)).isEmpty()) {
                depth++;
            }
            if (depth < 3) {
                return false;
            }
            Finds.container(level, origin, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), Finds.INK_LOOT, random);
            for (int up = -1; up <= depth; up++) {
                set(1, up, 0, BookwildBlocks.PAPER_LOG.defaultBlockState());
            }
            set(1, depth + 1, 0, Blocks.LANTERN.defaultBlockState());
            return true;
        }
    }
}

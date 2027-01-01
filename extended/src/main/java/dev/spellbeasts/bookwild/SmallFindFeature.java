package dev.spellbeasts.bookwild;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.spellbeasts.binder.WildSiteStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/** The small sights that make a walk worth it: a chest at the bottom of a black lake. */
public record SmallFindFeature(Find find) implements Feature {
    public static final MapCodec<SmallFindFeature> CODEC = Find.CODEC.fieldOf("find").xmap(SmallFindFeature::new, SmallFindFeature::find);

    @Override
    public MapCodec<SmallFindFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        Site site = new Site(level, origin, facing, random);
        return switch (find) {
            case INK_CHEST -> site.inkChest();
        };
    }

    /** Ruins and arenas move the land around them, and a small sight would be left hanging in the air. */
    static boolean isAtBigPlace(WorldGenLevel level, BlockPos pos) {
        return level instanceof WorldGenRegion region
            && level.getLevel().structureManager().forWorldGenRegion(region).getStructureWithPieceAt(pos, structure -> structure.value() instanceof WildSiteStructure) != null;
    }

    /** What to build. The names are used in {@code worldgen/feature}. */
    public enum Find implements StringRepresentable {
        INK_CHEST("ink_chest");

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

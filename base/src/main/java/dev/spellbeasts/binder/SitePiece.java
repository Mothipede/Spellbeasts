package dev.spellbeasts.binder;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.lair.LandPiece;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A place of the Binders in the open land. It is square, one comes in at low z, and height 0 is the first block above the level
 * ground that it makes for itself. Towards its edge that runs out into the land as it was.
 */
abstract class SitePiece extends LandPiece {
    private static final int BELOW = 10;
    private static final int ABOVE = 28;
    private static final List<BeastGroup> LAND = List.of(BeastGroup.PLAINS, BeastGroup.FOREST, BeastGroup.SWAMP, BeastGroup.SNOW,
            BeastGroup.MOUNTAIN, BeastGroup.DESERT, BeastGroup.JUNGLE);

    /** Which layout it has, or 0 if there is only one. */
    protected final int look;
    private final int size;

    SitePiece(StructurePieceType type, BlockPos corner, int size, Direction ahead, int look) {
        super(type, layout(size), corner.offset(size / 2, 0, size / 2), ahead);
        this.size = size;
        this.look = look;
    }

    SitePiece(StructurePieceType type, int size, CompoundTag tag) {
        super(type, layout(size), tag);
        this.size = size;
        look = tag.getIntOr("Look", 0);
    }

    private static Layout layout(int size) {
        int half = size / 2;
        return new Layout(half, half, BELOW, ABOVE, half, half, new BlockPos(half, 0, 0), null, 0);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putInt("Look", look);
    }

    // The ground

    /** How far this column is from the part that has to be level. 0 and less is in it. */
    abstract double fromYard(int x, int z);

    @Override
    protected final int top(int x, int z) {
        int ground = ground(x, z);
        double away = Math.max(0, fromYard(x, z) + 1.5 * noise(x, z, 5, 1) - 1);
        return ground == ELSEWHERE ? ELSEWHERE : (int) Math.clamp(ground, -away, away) + rise(x, z);
    }

    /** How much higher than the rest it should be here. */
    int rise(int x, int z) {
        return 0;
    }

    /** Moves the land, with the same turf as before, and clears the yard of trees that came with a chunk made earlier. */
    final void land(WorldGenLevel level, BoundingBox chunk) {
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                int ground = ground(x, z);
                if (ground == ELSEWHERE) {
                    continue;
                }
                Block turf = getBlock(level, x, ground - 1, z, chunk).getBlock();
                boolean isSand = turf == Blocks.SAND || turf == Blocks.RED_SAND;
                shape(level, chunk, x, z, ground, top(x, z), turf, isSand ? Blocks.SANDSTONE : Blocks.DIRT);
                if (fromYard(x, z) <= 0) {
                    generateAirBox(level, chunk, x, top(x, z), z, x, ABOVE, z);
                }
            }
        }
    }

    /** Ground that many feet have trodden. No kind of dirt, because the trees come after this. Call it after what stands on it. */
    final void tread(WorldGenLevel level, BoundingBox chunk, int x, int z) {
        int y = top(x, z);
        if (y == ELSEWHERE) {
            return;
        }
        double patch = noise(x, z, 5, 2) + 0.03 * chance(x, 3, z, 5);
        // A path under a block would turn into dirt.
        put(level, chunk, patch < 0.2 ? Blocks.GRAVEL : patch > 0.72 || getBlock(level, x, y, z, chunk).isSolid() ? Blocks.PACKED_MUD : Blocks.DIRT_PATH, x, y - 1, z);
    }

    // The cage

    /**
     * A round cage on a step, with a dome of its own. Its room is as {@link dev.spellbeasts.beast.Cage} wants it.
     *
     * @param y  the height of the step
     * @param to the side of its door
     */
    final void cage(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, Direction to, Block step, Block stairs, Block post, BlockState door, boolean isLit) {
        ledge(level, chunk, stairs, Half.BOTTOM, false, y, x - 3, z - 3, x + 3, z + 3);
        fill(level, chunk, step, x - 2, y, z - 2, x + 2, y, z + 2);
        fill(level, chunk, Blocks.IRON_BARS, x - 2, y + 1, z - 2, x + 2, y + 3, z + 2);
        generateAirBox(level, chunk, x - 1, y + 1, z - 1, x + 1, y + 3, z + 1);
        for (int side : new int[] {-2, 2}) {
            for (int end : new int[] {-2, 2}) {
                fill(level, chunk, post, x + side, y + 1, z + end, x + side, y + 3, z + end);
            }
        }
        // The dome, in two rings of stairs.
        ledge(level, chunk, stairs, Half.BOTTOM, false, y + 4, x - 2, z - 2, x + 2, z + 2);
        fill(level, chunk, step, x - 1, y + 4, z - 1, x + 1, y + 4, z + 1);
        ledge(level, chunk, stairs, Half.BOTTOM, false, y + 5, x - 1, z - 1, x + 1, z + 1);
        fill(level, chunk, step, x, y + 5, z, x, y + 6, z);
        if (isLit) {
            hang(level, chunk, x, y + 3, z);
        }
        int doorX = x + 2 * to.getStepX();
        // In a piece north is ahead, where z grows.
        int doorZ = z - 2 * to.getStepZ();
        put(level, chunk, door.setValue(DoorBlock.FACING, to.getOpposite()), doorX, y + 1, doorZ);
        put(level, chunk, door.setValue(DoorBlock.FACING, to.getOpposite()).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), doorX, y + 2, doorZ);
    }

    /** Puts a rare beast from around here into a {@link #cage}. */
    final void captive(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, int beastLevel, BiConsumer<BeastEntity, BlockPos> shut) {
        BlockPos middle = world(x, y + 1, z);
        if (chunk.isInside(middle)) {
            settle(level, chunk, local(level.getBiome(middle), RandomSource.create(level.getSeed() ^ middle.asLong())).entity(), beastLevel, x, y + 1, z, captive -> {
                captive.setRare(true);
                shut.accept(captive, middle);
            });
        }
    }

    /** A beast whose lair could be around here, above the ground. None of the water, which would lie in its cage like a fish. */
    private static BeastType<?> local(Holder<Biome> biome, RandomSource random) {
        List<BeastType<?>> local = LAND.stream().filter(group -> biome.is(group.biomes()))
                .flatMap(group -> group.beastsIn(biome).stream()).toList();
        List<BeastType<?>> choice = local.isEmpty() ? BeastGroup.PLAINS.beasts() : local;
        return choice.get(random.nextInt(choice.size()));
    }

    /** A book that says where the Binders come from. @param facing towards the reader */
    final void book(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, Direction facing) {
        BlockPos pos = world(x, y, z);
        if (chunk.isInside(pos)) {
            // The piece knows how to turn it, and the book needs to be told.
            put(level, chunk, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, facing), x, y, z);
            lectern(level, pos, level.getBlockState(pos).getValue(LecternBlock.FACING),
                    Component.translatable("book.spellbeasts.binders_ledger.title"), Component.translatable("book.spellbeasts.binders_ledger.text"));
        }
    }
}

package dev.spellbeasts.binder;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.lair.LandPiece;
import dev.spellbeasts.lair.Rooms;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
    /** How many different books lie on their lecterns. */
    private static final int LORE_BOOKS = 4;
    private static final int BELOW = 10;
    private static final int ABOVE = 28;
    private static final List<BeastGroup> LAND = List.of(BeastGroup.PLAINS, BeastGroup.FOREST, BeastGroup.SWAMP, BeastGroup.SNOW,
            BeastGroup.MOUNTAIN, BeastGroup.DESERT, BeastGroup.JUNGLE);

    /** Which layout it has, or 0 if there is only one. */
    protected final int look;
    private final int size;
    private final int above;

    SitePiece(StructurePieceType type, BlockPos corner, int size, Direction ahead, int look) {
        this(type, corner, size, BELOW, ABOVE, ahead, look);
    }

    SitePiece(StructurePieceType type, int size, CompoundTag tag) {
        this(type, size, BELOW, ABOVE, tag);
    }

    /**
     * @param below how far it reaches down from the ground
     * @param above how far it reaches up from the ground
     */
    SitePiece(StructurePieceType type, BlockPos corner, int size, int below, int above, Direction ahead, int look) {
        super(type, layout(size, below, above), corner.offset(size / 2, 0, size / 2), ahead);
        this.size = size;
        this.above = above;
        this.look = look;
    }

    SitePiece(StructurePieceType type, int size, int below, int above, CompoundTag tag) {
        super(type, layout(size, below, above), tag);
        this.above = above;
        this.size = size;
        look = tag.getIntOr("Look", 0);
    }

    private static Layout layout(int size, int below, int above) {
        int half = size / 2;
        return new Layout(half, half, below, above, half, half, new BlockPos(half, 0, 0), null, 0);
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

    /** What lies under this turf. */
    Block soil(Block turf) {
        return turf == Blocks.SAND || turf == Blocks.RED_SAND ? Blocks.SANDSTONE : Blocks.DIRT;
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
                shape(level, chunk, x, z, ground, top(x, z), turf, soil(turf));
                if (fromYard(x, z) <= 0) {
                    generateAirBox(level, chunk, x, top(x, z), z, x, above, z);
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
        // A path under a block would turn into dirt.
        put(level, chunk, noise(x, z, 5, 2) > 0.62 || getBlock(level, x, y, z, chunk).isSolid() ? Blocks.PACKED_MUD : Blocks.DIRT_PATH, x, y - 1, z);
    }

    // Bent timbers and horns

    /** All places that these limbs fill, also those in other chunks. */
    static Rooms.Covered covered(BiConsumer<BoundingBox, Paint> limbs) {
        Set<BlockPos> places = new HashSet<>();
        limbs.accept(BoundingBox.infinite(), (x, y, z, along) -> places.add(new BlockPos(x, y, z)));
        return (x, y, z) -> places.contains(new BlockPos(x, y, z));
    }

    /** Rounds off the steps of such limbs, above and below. */
    final void smooth(WorldGenLevel level, BoundingBox chunk, int[] box, Rooms.Covered limbs, Block stairs) {
        Rooms.Room around = (x, y, z) -> limbs.at(x, y, z) ? 1 : 0;
        Rooms.soften(this, level, chunk, box, around, limbs, stairs, Half.BOTTOM);
        Rooms.soften(this, level, chunk, box, around, limbs, stairs, Half.TOP);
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
    final void captive(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, BiConsumer<BeastEntity, BlockPos> shut) {
        BlockPos middle = world(x, y + 1, z);
        if (chunk.isInside(middle)) {
            settle(level, chunk, local(level.getBiome(middle), RandomSource.create(level.getSeed() ^ middle.asLong())).entity(), Fighter.WILD_LEVEL, x, y + 1, z, captive -> {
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

    /**
     * A lectern, which has one of the {@link #LORE_BOOKS} in every second place. They say who the Archivists are and what they
     * want with the beasts. Call it once in each place.
     *
     * @param facing where whoever reads it stands, in the coordinates of the piece
     */
    final void loreBook(WorldGenLevel level, BoundingBox chunk, int x, int y, int z, Direction facing) {
        put(level, chunk, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, facing), x, y, z);
        BlockPos pos = world(x, y, z);
        int book = chance(x, y, z, LORE_BOOKS * 2) + 1;
        if (book <= LORE_BOOKS && chunk.isInside(pos)) {
            String key = "book.spellbeasts.archivists." + book;
            // The piece knows how to turn it, and the book needs to be told.
            lectern(level, pos, level.getBlockState(pos).getValue(LecternBlock.FACING), Component.translatable(key + ".title"),
                    Component.translatable(key + ".1"), Component.translatable(key + ".2"), Component.translatable(key + ".3"));
        }
    }
}

package dev.spellbeasts.lair;

import dev.spellbeasts.places.BuiltPiece;
import java.util.List;
import java.util.function.IntBinaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jspecify.annotations.Nullable;

/**
 * A part of a lair, of any size. It is built once for each chunk that it reaches into, and every change outside of that chunk is
 * dropped by itself. So {@link #build} must do the same each time: take what is left to chance from {@link #chance} and never
 * from a random source, and ask {@link #ground} only for the columns that you then build in.
 *
 * <p>Coordinates are those of {@link BuiltPiece}: x across to the right, z ahead, and y 0 is the lowest free block at the door.
 * Below that they are negative. While the beast lives, the walls can't be mined anywhere in the box of a piece.
 */
public abstract class LairPiece extends BuiltPiece {
    /** What {@link #ground} says about a column outside of the chunk that is being built. */
    protected static final int ELSEWHERE = Integer.MIN_VALUE;

    private final Layout layout;
    /** The height in the world that y 0 stands for. */
    private final int zero;
    /** The first free block above the land of each column of the chunk, as it was before this piece. */
    private int @Nullable [] ground;
    private @Nullable BoundingBox groundOf;

    /**
     * The size of a piece and the places in it, in the coordinates of the piece.
     *
     * @param left       how far the box reaches to the left of the door, and so the x of the door
     * @param right      how far it reaches to the right of the door
     * @param below      how far it reaches down from the door
     * @param above      how far it reaches up from the door
     * @param before     how far it reaches out in front of the door, and so the z of the door
     * @param behind     how far it reaches ahead from the door
     * @param entrance   where a map leads to: the ground in front of the way in. Only asked of the first piece of a lair, so
     *                   put the one with the way in first
     * @param home       where the beast waits, or null if it is in another piece. At the height of its feet
     * @param homeRadius how far from there the beast goes, in blocks. Its room should lie within
     */
    public record Layout(int left, int right, int below, int above, int before, int behind,
                            BlockPos entrance, @Nullable BlockPos home, int homeRadius) {
    }

    /** @param door the place of x {@code left}, y 0 and z {@code before} */
    protected LairPiece(StructurePieceType type, Layout layout, BlockPos door, Direction ahead) {
        super(type, BoundingBox.fromCorners(
                door.relative(right(ahead), -layout.left).relative(ahead, -layout.before).below(layout.below),
                door.relative(right(ahead), layout.right).relative(ahead, layout.behind).above(layout.above)), ahead);
        this.layout = layout;
        zero = door.getY();
    }

    protected LairPiece(StructurePieceType type, Layout layout, CompoundTag tag) {
        super(type, tag);
        this.layout = layout;
        zero = tag.getIntOr("Zero", 0);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putInt("Zero", zero);
    }

    /** The side on which x grows. The game turns pieces so that this is east or south, whichever way they look. */
    static Direction right(Direction ahead) {
        return ahead.getAxis() == Direction.Axis.Z ? Direction.EAST : Direction.SOUTH;
    }

    /** Heights count from the door and not from the bottom of the box. */
    @Override
    protected final int getWorldY(int y) {
        return zero + y;
    }

    /** Builds what of it lies in this chunk. */
    protected abstract void build(WorldGenLevel level, BoundingBox chunk);

    /** See {@link Layout}, like the next ones. */
    public final BlockPos entrance() {
        return layout.entrance;
    }

    public final @Nullable BlockPos home() {
        return layout.home;
    }

    public final int homeRadius() {
        return layout.homeRadius;
    }

    /** The room in which one fights the beast. Nothing in it may be in the way of its attacks. Null for places of others that are built in the same way. */
    Arena arena() {
        return null;
    }

    /** From the coordinates of the piece to those of the world. */
    final BlockPos inWorld(BlockPos pos) {
        return world(pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public final void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                  BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
        BoundingBox here = getBoundingBox();
        // Only the columns that belong to both. Tests build a whole lair at once and give a box without end.
        groundOf = new BoundingBox(Math.max(chunk.minX(), here.minX()), 0, Math.max(chunk.minZ(), here.minZ()),
                Math.min(chunk.maxX(), here.maxX()), 0, Math.min(chunk.maxZ(), here.maxZ()));
        ground = new int[groundOf.getXSpan() * groundOf.getZSpan()];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = groundOf.minX(); x <= groundOf.maxX(); x++) {
            for (int z = groundOf.minZ(); z <= groundOf.maxZ(); z++) {
                int y = here.maxY();
                while (y > here.minY() && !isGround(level.getBlockState(pos.set(x, y - 1, z)))) {
                    y--;
                }
                ground[(x - groundOf.minX()) * groundOf.getZSpan() + z - groundOf.minZ()] = y - zero;
            }
        }
        build(level, chunk);
        holdUp(level);
        ground = null;
        groundOf = null;
    }

    /** Leaves out trees, plants, snow and water. */
    private static boolean isGround(BlockState state) {
        return state.isSolid() && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)
                && !state.is(Blocks.CACTUS);
    }

    // For building

    /**
     * The first free block above the land in this column, as it was before this piece was begun, or {@link #ELSEWHERE} if
     * another chunk is being built. In a cave or the Nether it is only of use if the box of the piece ends in the open.
     */
    protected final int ground(int x, int z) {
        int worldX = getWorldX(x, z);
        int worldZ = getWorldZ(x, z);
        return ground == null || !groundOf.isInside(worldX, 0, worldZ) ? ELSEWHERE
                : ground[(worldX - groundOf.minX()) * groundOf.getZSpan() + worldZ - groundOf.minZ()];
    }

    /** Whether something at this place would be in the chunk that is being built. To skip work, never to choose what is built. */
    protected final boolean isHere(BoundingBox chunk, int x, int z) {
        return getWorldX(x, z) >= chunk.minX() && getWorldX(x, z) <= chunk.maxX() && getWorldZ(x, z) >= chunk.minZ() && getWorldZ(x, z) <= chunk.maxZ();
    }

    /** What walls are made of: mostly the first block, and the worn ones in patches. */
    /** What a wall is made of. With one block alone it is in good condition, which is the rule for rooms that somebody built. */
    public record Mix(Block main, List<Block> worn) {
        public static Mix of(Block main, Block... worn) {
            return new Mix(main, List.of(worn));
        }
    }

    protected final void mix(WorldGenLevel level, BoundingBox chunk, Mix mix, int x, int y, int z) {
        if (isHere(chunk, x, z)) {
            masonry(level, chunk, mix.main, mix.worn, x, y, z, x, y, z);
        }
    }

    /** A box of old masonry. */
    protected final void mix(WorldGenLevel level, BoundingBox chunk, Mix mix, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (isHere(chunk, x, z)) {
                    masonry(level, chunk, mix.main, mix.worn, x, y0, z, x, y1, z);
                }
            }
        }
    }

    /** A floor on which the worn blocks lie in large patches, the later ones of the mix in the middle of each. */
    protected final void ground(WorldGenLevel level, BoundingBox chunk, Mix mix, int x, int y, int z) {
        double worn = (noise(x, z, 5, 5, 97) - 0.6) / 0.4 * mix.worn.size();
        put(level, chunk, worn <= 0 ? mix.main : mix.worn.get(Math.min(mix.worn.size() - 1, (int) worn)), x, y, z);
    }

    protected final void put(WorldGenLevel level, BoundingBox chunk, BlockState state, int x, int y, int z) {
        placeBlock(level, state, x, y, z, chunk);
    }

    /** Plants and snow may have come with a chunk that was made earlier. They go with the ground they stand on. */
    @Override
    protected final void placeBlock(WorldGenLevel level, BlockState state, int x, int y, int z, BoundingBox chunk) {
        super.placeBlock(level, state, x, y, z, chunk);
        if (state.isAir()) {
            for (int up = y + 1; isRooted(getBlock(level, x, up, z, chunk)); up++) {
                super.placeBlock(level, state, x, up, z, chunk);
            }
        }
    }

    private static boolean isRooted(BlockState state) {
        return state.getBlock() instanceof VegetationBlock || state.is(Blocks.SNOW);
    }

    protected final boolean isFree(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
        return getBlock(level, x, y, z, chunk).isAir();
    }

    /** A chest or barrel with something in it. */
    protected final void loot(WorldGenLevel level, BoundingBox chunk, BlockState container, ResourceKey<LootTable> loot, int x, int y, int z) {
        loot(level, chunk, RandomSource.create(level.getSeed() ^ world(x, y, z).asLong()), container, loot, x, y, z);
    }

    /** From this block down to solid ground, so that nothing stands in the air on a slope. */
    protected final void foot(WorldGenLevel level, BoundingBox chunk, Block block, int x, int y, int z) {
        fillColumnDown(level, block.defaultBlockState(), x, y, z, chunk);
    }

    /**
     * Sand and gravel with nothing below them would come down as soon as somebody touches them. The land has such places over its caves,
     * too. The lowest block of them becomes rock, everywhere in the piece.
     */
    private void holdUp(WorldGenLevel level) {
        BoundingBox box = getBoundingBox();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = groundOf.minX(); x <= groundOf.maxX(); x++) {
            for (int z = groundOf.minZ(); z <= groundOf.maxZ(); z++) {
                boolean isLoose = FallingBlock.isFree(level.getBlockState(pos.set(x, box.minY() - 1, z)));
                for (int y = box.minY(); y <= box.maxY(); y++) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (isLoose && state.getBlock() instanceof FallingBlock) {
                        Block rock = state.is(Blocks.SAND) ? Blocks.SANDSTONE : state.is(Blocks.RED_SAND) ? Blocks.RED_SANDSTONE : Blocks.ANDESITE;
                        level.setBlock(pos, rock.defaultBlockState(), Block.UPDATE_CLIENTS);
                        isLoose = false;
                    } else {
                        isLoose = FallingBlock.isFree(state);
                    }
                }
            }
        }
    }

    /** The skin of a {@link #cavern}. Build those of all rooms that touch first, and hollow them out afterwards. */
    protected final void shell(WorldGenLevel level, BoundingBox chunk, Mix rock, int x, int floor, int z, double across, double up, double in, int skin) {
        for (int dx = -Mth.ceil(across) - skin; dx <= Mth.ceil(across) + skin; dx++) {
            for (int dz = -Mth.ceil(in) - skin; dz <= Mth.ceil(in) + skin; dz++) {
                if (isHere(chunk, x + dx, z + dz)) {
                    for (int dy = -skin; dy <= Mth.ceil(up) + skin; dy++) {
                        if (Mth.square(dx / (across + skin)) + Mth.square(dz / (in + skin)) + Mth.square(Math.max(dy, 0) / (up + skin)) <= 1) {
                            mix(level, chunk, rock, x + dx, floor + dy, z + dz);
                        }
                    }
                }
            }
        }
    }

    protected final void hollow(WorldGenLevel level, BoundingBox chunk, int x, int floor, int z, double across, double up, double in) {
        for (int dx = -Mth.ceil(across); dx <= Mth.ceil(across); dx++) {
            for (int dz = -Mth.ceil(in); dz <= Mth.ceil(in); dz++) {
                if (isHere(chunk, x + dx, z + dz)) {
                    // Bumps of three blocks or so. The skin is never thinner than it should be, because they only make the room smaller.
                    double bump = 1 + 0.03 * chance(Math.floorDiv(x + dx, 3), 0, Math.floorDiv(z + dz, 3), 5);
                    double flat = (Mth.square(dx / across) + Mth.square(dz / in)) * bump;
                    for (int dy = 0; dy <= up && flat + Mth.square(dy / up) <= 1; dy++) {
                        put(level, chunk, Blocks.AIR, x + dx, floor + dy, z + dz);
                    }
                }
            }
        }
    }

    /**
     * Rises and falls smoothly from 0 to 1, with hills of about this size. The same place always gives the same.
     *
     * @param step what the number of a hill is multiplied with before it is asked for its height by {@link #chance}. The two
     *             kinds of lairs that use this differ in it, and would look different otherwise
     */
    final double noise(int x, int z, int size, int step, int salt) {
        int hillX = Math.floorDiv(x, size);
        int hillZ = Math.floorDiv(z, size);
        double partX = smooth(Math.floorMod(x, size) / (double) size);
        double partZ = smooth(Math.floorMod(z, size) / (double) size);
        return Mth.lerp(partZ, Mth.lerp(partX, hill(hillX, hillZ, step, salt), hill(hillX + 1, hillZ, step, salt)),
                Mth.lerp(partX, hill(hillX, hillZ + 1, step, salt), hill(hillX + 1, hillZ + 1, step, salt)));
    }

    private double hill(int x, int z, int step, int salt) {
        return chance(x * step, salt, z * step, 1000) / 999.0;
    }

    private static double smooth(double part) {
        return part * part * (3 - 2 * part);
    }

    protected static BlockState upperSlab(Block slab) {
        return slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    }

    /** Steps from this place to the rectangle. */
    protected static double away(int x, int z, int x0, int z0, int x1, int z1) {
        return Math.hypot(Math.max(0, Math.max(x0 - x, x - x1)), Math.max(0, Math.max(z0 - z, z - z1)));
    }

    /**
     * A path that was walked on for a long time: it widens and narrows, and loses blocks at its edge. From one place to
     * another along the ground.
     *
     * @param width  of its middle part, in blocks
     * @param height the first free block above the ground in a column, or {@link #ELSEWHERE} to leave it out
     */
    final void path(WorldGenLevel level, BoundingBox chunk, Mix trodden, int x0, int z0, int x1, int z1, double width, IntBinaryOperator height) {
        double length = Math.max(1, Math.hypot(x1 - x0, z1 - z0));
        int reach = Mth.ceil(width) + 1;
        for (int x = Math.min(x0, x1) - reach; x <= Math.max(x0, x1) + reach; x++) {
            for (int z = Math.min(z0, z1) - reach; z <= Math.max(z0, z1) + reach; z++) {
                int y = height.applyAsInt(x, z);
                if (y == ELSEWHERE) {
                    continue;
                }
                double along = Math.clamp(((x - x0) * (x1 - x0) + (z - z0) * (z1 - z0)) / (length * length), 0, 1);
                double away = Math.hypot(x - x0 - along * (x1 - x0), z - z0 - along * (z1 - z0));
                double half = width / 2 + 0.6 * Math.sin(along * length * 0.7);
                if (away <= half - 0.7 || away <= half + 0.4 && chance(x, 7, z, 3) > 0) {
                    mix(level, chunk, trodden, x, y - 1, z);
                }
            }
        }
    }

    /** The same, on the land as it was before. */
    protected final void path(WorldGenLevel level, BoundingBox chunk, Mix trodden, int x0, int z0, int x1, int z1, double width) {
        path(level, chunk, trodden, x0, z0, x1, z1, width, this::ground);
    }
}

package dev.spellbeasts.lair;

import dev.spellbeasts.places.BuiltPiece;
import java.util.List;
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
import net.minecraft.world.level.block.state.BlockState;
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

    /** The height in the world that y 0 stands for. */
    private final int zero;
    /** The first free block above the land of each column of the chunk, as it was before this piece. */
    private int @Nullable [] ground;
    private @Nullable BoundingBox groundOf;

    /**
     * @param door  the place of x {@code left}, y 0 and z {@code before}
     * @param left  how far the box reaches to the left of the door, and so the x of the door
     * @param right how far it reaches to the right of the door
     * @param below how far it reaches down from the door
     * @param above how far it reaches up from the door
     * @param before how far it reaches out in front of the door, and so the z of the door
     * @param behind how far it reaches ahead from the door
     */
    protected LairPiece(StructurePieceType type, BlockPos door, Direction ahead, int left, int right, int below, int above, int before, int behind) {
        super(type, BoundingBox.fromCorners(
                door.relative(right(ahead), -left).relative(ahead, -before).below(below),
                door.relative(right(ahead), right).relative(ahead, behind).above(above)), ahead);
        zero = door.getY();
    }

    protected LairPiece(StructurePieceType type, CompoundTag tag) {
        super(type, tag);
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

    /**
     * Where a map leads to, in the coordinates of the piece: the ground in front of the way in. Only asked of the first piece of
     * a lair, so put the one with the way in first.
     */
    public BlockPos entrance() {
        return new BlockPos((getOrientation().getAxis() == Direction.Axis.Z ? getBoundingBox().getXSpan() : getBoundingBox().getZSpan()) / 2, 0, 0);
    }

    /** Where the beast waits, in the coordinates of the piece, or null if it is in another piece. At the height of its feet. */
    public @Nullable BlockPos home() {
        return null;
    }

    /** From the coordinates of the piece to those of the world. */
    final BlockPos inWorld(BlockPos pos) {
        return world(pos.getX(), pos.getY(), pos.getZ());
    }

    /** How far from there the beast goes, in blocks. Its room should lie within. */
    public int homeRadius() {
        return 12;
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
        ground = null;
        groundOf = null;
    }

    /** Leaves out trees, plants, snow and water. */
    private static boolean isGround(BlockState state) {
        return state.blocksMotion() && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)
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

    protected final void put(WorldGenLevel level, BoundingBox chunk, BlockState state, int x, int y, int z) {
        placeBlock(level, state, x, y, z, chunk);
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
     * A room as nature makes them: the inside of a bumpy ellipsoid, cut off level at its floor, with a skin of rock around it
     * that keeps out water, lava and caves.
     *
     * @param floor the height of the feet of whoever stands in it
     * @param up    from the floor to the highest place of the ceiling
     * @param skin  blocks of rock around it
     */
    protected final void cavern(WorldGenLevel level, BoundingBox chunk, Mix rock, int x, int floor, int z, double across, double up, double in, int skin) {
        shell(level, chunk, rock, x, floor, z, across, up, in, skin);
        hollow(level, chunk, x, floor, z, across, up, in);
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
     * A path that was walked on for a long time: it widens and narrows, and loses blocks at its edge. From one place to
     * another along the ground.
     *
     * @param width of its middle part, in blocks
     */
    protected final void path(WorldGenLevel level, BoundingBox chunk, Mix trodden, int x0, int z0, int x1, int z1, double width) {
        double length = Math.max(1, Math.hypot(x1 - x0, z1 - z0));
        int reach = Mth.ceil(width) + 1;
        for (int x = Math.min(x0, x1) - reach; x <= Math.max(x0, x1) + reach; x++) {
            for (int z = Math.min(z0, z1) - reach; z <= Math.max(z0, z1) + reach; z++) {
                int y = ground(x, z);
                if (y == ELSEWHERE) {
                    continue;
                }
                double along = Mth.clamp(((x - x0) * (x1 - x0) + (z - z0) * (z1 - z0)) / (length * length), 0, 1);
                double away = Math.hypot(x - x0 - along * (x1 - x0), z - z0 - along * (z1 - z0));
                double half = width / 2 + 0.6 * Math.sin(along * length * 0.7);
                if (away <= half - 0.7 || away <= half + 0.4 && chance(x, 7, z, 3) > 0) {
                    mix(level, chunk, trodden, x, y - 1, z);
                }
            }
        }
    }
}

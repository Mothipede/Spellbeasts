package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.RuinBlocks;
import dev.spellbeasts.lair.Rooms.Room;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.ToDoubleBiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * A place of the Archivists that something huge has torn open, and the dungeon below it where they hide now. All kinds have three
 * trapdoors in the floor that cover a ladder. The big buildings also have the keyhole gate at the front.
 */
abstract class ArchivistRuin extends SitePiece {
    static final int SIZE = 61;
    /** The middle, across. */
    static final int M = SIZE / 2;
    /** The kinds, each as likely as the others. */
    static final List<BiFunction<BlockPos, Direction, ArchivistRuin>> KINDS = List.of(ChapelRuin::new, ObservatoryRuin::new, KeepRuin::new, HamletRuin::new);

    static final Mix WALL = Mix.of(RuinBlocks.BLACK_BRICKS);
    static final Mix TORN = Mix.of(RuinBlocks.BLACK_BRICKS, RuinBlocks.CRACKED_BLACK_BRICKS);
    static final Mix SMOOTH = Mix.of(RuinBlocks.SMOOTH_BLACK_STONE);
    static final Block STEPS = RuinBlocks.BLACK_BRICK_STAIRS;
    static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/fortress"));
    private static final int BELOW = 26;
    private static final int ABOVE = 36;
    private static final int STAY_WITHIN = 22;

    ArchivistRuin(StructurePieceType type, BlockPos corner, Direction ahead) {
        super(type, corner, SIZE, BELOW, ABOVE, ahead, 0);
    }

    ArchivistRuin(StructurePieceType type, CompoundTag tag) {
        super(type, SIZE, BELOW, ABOVE, tag);
    }

    static ArchivistRuin any(BlockPos corner, Direction ahead, RandomSource random) {
        return KINDS.get(random.nextInt(KINDS.size())).apply(corner, ahead);
    }

    @Override
    final Block soil(Block turf) {
        return BookwildBlocks.PAPER_SOIL;
    }

    static Room box(double x0, double z0, double x1, double z1, int y0, int y1) {
        return (x, y, z) -> Math.max(Math.max(y0 - y, y - y1), Math.max(Math.max(x0 - x, x - x1), Math.max(z0 - z, z - z1)));
    }

    // Above the ground

    /**
     * What came down, in heaps.
     *
     * @param x0 how far this column is from the middle of the heap, across, in the measure of the heap
     * @param z0 the same, ahead
     */
    final void rubble(WorldGenLevel level, BoundingBox chunk, int x, int z, double x0, double z0) {
        double from = Math.hypot(x0, z0);
        double high = 3.4 * Math.exp(-from * from / 22) + 2.4 * (noise(x, z, 3, 12) - 0.62);
        int y = top(x, z);
        if (high < 0.35 || Math.abs(x - M) <= 2 || from > 8 || y == ELSEWHERE) {
            return;
        }
        int full = (int) high;
        for (int up = 0; up < full; up++) {
            if (isFree(level, chunk, x, y + up, z)) {
                mix(level, chunk, TORN, x, y + up, z);
            }
        }
        if (high - full > 0.5 && isFree(level, chunk, x, y + full, z)) {
            put(level, chunk, RuinBlocks.BLACK_BRICK_SLAB, x, y + full, z);
        }
    }

    /** A keyhole, as at the hold: round above, with a slot that gets wider towards the ground. */
    private static double fromKeyhole(int x, int y) {
        int across = Math.abs(x - M);
        return Math.min(Math.hypot(across, y - 7) - 2.7, Math.max(across - 1 - 0.3 * Math.max(0, 5 - y), y - 6));
    }

    /** @param left how high the wall still is in a column */
    final void gate(WorldGenLevel level, BoundingBox chunk, int front, ToDoubleBiFunction<Integer, Integer> left) {
        for (int x = M - 5; x <= M + 5; x++) {
            for (int y = 0; y <= 11; y++) {
                double away = fromKeyhole(x, y);
                if (away <= 0) {
                    put(level, chunk, Blocks.AIR, x, y, front);
                } else if (away <= 1 && y <= left.applyAsDouble(x, front)) {
                    put(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, x, y, front);
                }
            }
        }
    }

    final void wayToGate(WorldGenLevel level, BoundingBox chunk, int front) {
        // No soil, or a tree could grow in front of the gate.
        trail(level, chunk, Mix.of(BookwildBlocks.PRESSED_PAPER, RuinBlocks.BLACK_BRICKS),
                new Way(1.8, 3, new double[] {M - 5, 0, 0}, new double[] {M - 2, 0, 4}, new double[] {M, 0, front - 1}));
    }

    /** Paving in front of the gate, more and more broken the further out. */
    final void court(WorldGenLevel level, BoundingBox chunk, int x, int z, int front) {
        if (z >= 1 && z < front && Math.abs(x - M) <= 9 && (Math.abs(x - M) <= 3 || noise(x, z, 4, 14) + 0.06 * z > 0.5)) {
            put(level, chunk, RuinBlocks.BLACK_BRICKS, x, top(x, z) - 1, z);
        }
    }

    /** Trapdoors over a ladder that hangs on the wall behind. That wall has to be there already. */
    final void hatch(WorldGenLevel level, BoundingBox chunk, int z, int bottom) {
        fill(level, chunk, RuinBlocks.SMOOTH_BLACK_STONE, M - 2, -1, z - 1, M + 2, -1, z + 1);
        fill(level, chunk, Blocks.WOOL.red(), M - 1, -1, z - 1, M + 1, -1, z - 1);
        for (int x = M - 1; x <= M + 1; x++) {
            // One of them was left open.
            put(level, chunk, Blocks.DARK_OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, BACK).setValue(TrapDoorBlock.HALF, Half.TOP)
                    .setValue(TrapDoorBlock.OPEN, x == M), x, -1, z);
            for (int y = bottom; y <= -2; y++) {
                put(level, chunk, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, BACK), x, y, z);
            }
        }
        // Somebody lights it every day.
        put(level, chunk, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), M + 2, 0, z + 1);
    }

    // Below

    /** Light that comes from nowhere, for rooms that would be too dark to see. */
    final void light(WorldGenLevel level, BoundingBox chunk, int x, int y, int z) {
        if (isFree(level, chunk, x, y, z)) {
            put(level, chunk, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), x, y, z);
        }
    }

    /** @param head the side of the pillow */
    final void bed(WorldGenLevel level, BoundingBox chunk, Direction head, int x, int y, int z) {
        BlockState bed = Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, head);
        put(level, chunk, bed.setValue(BedBlock.PART, BedPart.FOOT), x, y, z);
        put(level, chunk, bed.setValue(BedBlock.PART, BedPart.HEAD), x + head.getStepX(), y, z - head.getStepZ());
    }

    /**
     * A stone of the people before them, 7 wide, 9 high and 3 thick, with a rune on both broad sides.
     *
     * @param y    its lower end
     * @param isBroken whether a corner at its lower end is missing
     */
    final void runeStone(WorldGenLevel level, BoundingBox chunk, int rune, int x, int y, int z, boolean isBroken) {
        for (int side = -3; side <= 3; side++) {
            for (int up = isBroken && side > 1 ? 1 : 0; up <= 8; up++) {
                for (int deep = -1; deep <= 1; deep++) {
                    put(level, chunk, deep != 0 && OldRunes.isCarved(rune, side, up - 1) ? RuinBlocks.OLD_RUNE : RuinBlocks.PALE_STONE, x + side, y + up, z + deep);
                }
            }
        }
    }

    /**
     * Somebody who lives in the dungeon.
     *
     * @param homeZ the room in the middle that they stay around, ahead
     */
    final void binder(WorldGenLevel level, BoundingBox chunk, EntityType<? extends Binder> type, int x, int y, int z, int homeZ) {
        settle(level, chunk, type, BeastEntity.wildLevel(level, world(x, y, z)), x, y, z, binder -> {
            binder.setHomeTo(world(M, y, homeZ), STAY_WITHIN);
            binder.standGuard();
        });
    }
}

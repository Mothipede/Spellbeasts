package dev.spellbeasts.bookwild;

import dev.spellbeasts.util.ModBlocks;
import java.util.List;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** What the ruins, dungeons and arenas of the Bookwild are built of. {@code art/bookwild/ruins.py} makes the files that belong to them. */
public final class RuinBlocks {
    // The Archivists cut these from the black rock of the land.
    public static final Block BLACK_BRICKS = ModBlocks.register("black_bricks", Block::new, black());
    public static final Block CRACKED_BLACK_BRICKS = ModBlocks.register("cracked_black_bricks", Block::new, black());
    public static final Block SMOOTH_BLACK_STONE = ModBlocks.register("smooth_black_stone", Block::new, black());
    public static final Block BLACK_BRICK_STAIRS = ModBlocks.register("black_brick_stairs", p -> new StairBlock(BLACK_BRICKS.defaultBlockState(), p), black());
    public static final Block BLACK_BRICK_SLAB = ModBlocks.register("black_brick_slab", SlabBlock::new, black());
    public static final Block BLACK_BRICK_WALL = ModBlocks.register("black_brick_wall", WallBlock::new, black().forceSolidOn());
    /** For the rings in the observatory, the only place where there is any. */
    public static final Block BRASS = ModBlocks.register("brass", Block::new, black().mapColor(MapColor.GOLD).sound(BlockSoundSets.COPPER));

    // The people before them used these. The runes they carved still glow.
    public static final Block PALE_STONE = ModBlocks.register("pale_stone", Block::new, pale());
    public static final Block PALE_STONE_STAIRS = ModBlocks.register("pale_stone_stairs", p -> new StairBlock(PALE_STONE.defaultBlockState(), p), pale());
    public static final Block PALE_STONE_SLAB = ModBlocks.register("pale_stone_slab", SlabBlock::new, pale());
    public static final Block PALE_STONE_WALL = ModBlocks.register("pale_stone_wall", WallBlock::new, pale().forceSolidOn());
    public static final Block PALE_STONE_BRICKS = ModBlocks.register("pale_stone_bricks", Block::new, pale());
    public static final Block CRACKED_PALE_STONE_BRICKS = ModBlocks.register("cracked_pale_stone_bricks", Block::new, pale());
    public static final Block PALE_STONE_BRICK_STAIRS = ModBlocks.register("pale_stone_brick_stairs", p -> new StairBlock(PALE_STONE_BRICKS.defaultBlockState(), p), pale());
    public static final Block PALE_STONE_BRICK_SLAB = ModBlocks.register("pale_stone_brick_slab", SlabBlock::new, pale());
    public static final Block PALE_STONE_BRICK_WALL = ModBlocks.register("pale_stone_brick_wall", WallBlock::new, pale().forceSolidOn());
    public static final Block SMOOTH_PALE_STONE = ModBlocks.register("smooth_pale_stone", Block::new, pale());
    public static final Block SMOOTH_PALE_STONE_STAIRS = ModBlocks.register("smooth_pale_stone_stairs", p -> new StairBlock(SMOOTH_PALE_STONE.defaultBlockState(), p), pale());
    public static final Block SMOOTH_PALE_STONE_SLAB = ModBlocks.register("smooth_pale_stone_slab", SlabBlock::new, pale());
    public static final Block SMOOTH_PALE_STONE_WALL = ModBlocks.register("smooth_pale_stone_wall", WallBlock::new, pale().forceSolidOn());
    public static final Block OLD_RUNE = ModBlocks.register("old_rune", Block::new, pale().mapColor(MapColor.COLOR_RED).lightLevel(state -> 9).emissiveRendering(state -> true));

    static final List<Block> WITH_ITEMS = List.of(BLACK_BRICKS, CRACKED_BLACK_BRICKS, SMOOTH_BLACK_STONE, BLACK_BRICK_STAIRS, BLACK_BRICK_SLAB, BLACK_BRICK_WALL,
        PALE_STONE, PALE_STONE_STAIRS, PALE_STONE_SLAB, PALE_STONE_WALL, PALE_STONE_BRICKS, CRACKED_PALE_STONE_BRICKS, PALE_STONE_BRICK_STAIRS, PALE_STONE_BRICK_SLAB, PALE_STONE_BRICK_WALL,
        SMOOTH_PALE_STONE, SMOOTH_PALE_STONE_STAIRS, SMOOTH_PALE_STONE_SLAB, SMOOTH_PALE_STONE_WALL, OLD_RUNE, BRASS);

    private RuinBlocks() {
    }

    /** Does nothing itself: calling it loads this class, and that registers the fields above. */
    static void register() {
    }

    private static BlockBehaviour.Properties black() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().strength(2.0F, 6.0F).sound(BlockSoundSets.DEEPSLATE_BRICKS);
    }

    private static BlockBehaviour.Properties pale() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).requiresCorrectToolForDrops().strength(2.0F, 6.0F).sound(BlockSoundSets.CALCITE);
    }
}

package dev.spellbeasts.bookwild;

import dev.spellbeasts.util.ModBlocks;
import java.util.List;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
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
    public static final Block SMOOTH_BLACK_STONE_STAIRS = ModBlocks.register("smooth_black_stone_stairs", p -> new StairBlock(SMOOTH_BLACK_STONE.defaultBlockState(), p), black());
    public static final Block SMOOTH_BLACK_STONE_SLAB = ModBlocks.register("smooth_black_stone_slab", SlabBlock::new, black());
    public static final Block SMOOTH_BLACK_STONE_WALL = ModBlocks.register("smooth_black_stone_wall", WallBlock::new, black().forceSolidOn());
    public static final Block SMOOTH_BLACK_STONE_BUTTON = button("smooth_black_stone", MapColor.COLOR_BLACK);
    public static final Block SMOOTH_BLACK_STONE_PRESSURE_PLATE = pressurePlate("smooth_black_stone", MapColor.COLOR_BLACK);
    // The rock itself is {@link BookwildBlocks#PRESSED_PAPER}.
    public static final Block WILD_ROCK_STAIRS = ModBlocks.register("wild_rock_stairs", p -> new StairBlock(BLACK_BRICKS.defaultBlockState(), p), rock());
    public static final Block WILD_ROCK_SLAB = ModBlocks.register("wild_rock_slab", SlabBlock::new, rock());
    public static final Block WILD_ROCK_WALL = ModBlocks.register("wild_rock_wall", WallBlock::new, rock().forceSolidOn());
    public static final Block WILD_ROCK_BUTTON = button("wild_rock", MapColor.COLOR_BLACK);
    public static final Block WILD_ROCK_PRESSURE_PLATE = pressurePlate("wild_rock", MapColor.COLOR_BLACK);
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
    public static final Block PALE_STONE_BUTTON = button("pale_stone", MapColor.TERRACOTTA_WHITE);
    public static final Block PALE_STONE_PRESSURE_PLATE = pressurePlate("pale_stone", MapColor.TERRACOTTA_WHITE);
    public static final Block SMOOTH_PALE_STONE_BUTTON = button("smooth_pale_stone", MapColor.TERRACOTTA_WHITE);
    public static final Block SMOOTH_PALE_STONE_PRESSURE_PLATE = pressurePlate("smooth_pale_stone", MapColor.TERRACOTTA_WHITE);
    public static final Block OLD_RUNE = ModBlocks.register("old_rune", Block::new, pale().mapColor(MapColor.COLOR_RED).lightLevel(state -> 9).emissiveRendering(state -> true));

    static final List<Block> WITH_ITEMS = List.of(WILD_ROCK_STAIRS, WILD_ROCK_SLAB, WILD_ROCK_WALL, WILD_ROCK_PRESSURE_PLATE, WILD_ROCK_BUTTON,
        BLACK_BRICKS, CRACKED_BLACK_BRICKS, BLACK_BRICK_STAIRS, BLACK_BRICK_SLAB, BLACK_BRICK_WALL,
        SMOOTH_BLACK_STONE, SMOOTH_BLACK_STONE_STAIRS, SMOOTH_BLACK_STONE_SLAB, SMOOTH_BLACK_STONE_WALL, SMOOTH_BLACK_STONE_PRESSURE_PLATE, SMOOTH_BLACK_STONE_BUTTON,
        PALE_STONE, PALE_STONE_STAIRS, PALE_STONE_SLAB, PALE_STONE_WALL, PALE_STONE_PRESSURE_PLATE, PALE_STONE_BUTTON, PALE_STONE_BRICKS, CRACKED_PALE_STONE_BRICKS, PALE_STONE_BRICK_STAIRS, PALE_STONE_BRICK_SLAB, PALE_STONE_BRICK_WALL,
        SMOOTH_PALE_STONE, SMOOTH_PALE_STONE_STAIRS, SMOOTH_PALE_STONE_SLAB, SMOOTH_PALE_STONE_WALL, SMOOTH_PALE_STONE_PRESSURE_PLATE, SMOOTH_PALE_STONE_BUTTON, OLD_RUNE, BRASS);

    private RuinBlocks() {
    }

    /** Does nothing itself: calling it loads this class, and that registers the fields above. */
    static void register() {
    }

    /** As hard as the game's own stone, and it needs a pickaxe like that. */
    static BlockBehaviour.Properties rock() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().strength(1.5F, 6.0F).sound(BlockSoundSets.DEEPSLATE);
    }

    private static Block button(String stone, MapColor colour) {
        return ModBlocks.register(stone + "_button", p -> new ButtonBlock(BlockSetType.STONE, 20, p), BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BUTTON).mapColor(colour));
    }

    private static Block pressurePlate(String stone, MapColor colour) {
        return ModBlocks.register(stone + "_pressure_plate", p -> new PressurePlateBlock(BlockSetType.STONE, p), BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_PRESSURE_PLATE).mapColor(colour));
    }

    private static BlockBehaviour.Properties black() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().strength(2.0F, 6.0F).sound(BlockSoundSets.DEEPSLATE_BRICKS);
    }

    private static BlockBehaviour.Properties pale() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).requiresCorrectToolForDrops().strength(2.0F, 6.0F).sound(BlockSoundSets.CALCITE);
    }
}

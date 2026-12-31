package dev.spellbeasts.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.util.ModBlocks;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.random.WeightedList;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.LeafLitterBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.UntintedParticleLeavesBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Every block of the Bookwild, and its one fluid. */
public final class BookwildBlocks {
    private static final ResourceKey<Feature> SMALL_TREE = tree("paper_tree_small");

    /** Paper trees from a sapling: mostly the broad one, else the small one, which also says how much room a sapling needs. */
    private static final TreeGrower PAPER_TREE = new TreeGrower(
        WeightedList.<ResourceKey<Feature>>builder().add(tree("paper_tree"), 2).add(SMALL_TREE, 1).build(), WeightedList.of(), WeightedList.of(), SMALL_TREE);

    // The fluid comes first, because its block needs it.
    public static final FlowingFluid INK_FLUID = Registry.register(BuiltInRegistries.FLUID, Spellbeasts.id("ink"), new InkFluid(
        Fluid.Properties.of()
            .bucketItem(ResourceKey.create(Registries.ITEM, Spellbeasts.id("ink_bucket")))
            .soundEvent(SoundEvents.BUCKET_FILL)
            .dripParticle(ParticleTypes.SQUID_INK)
            .explosionResistance(100.0F)
            .drag(0.8F)
            // Counting as water for fog lets the biome's own water_fog_* values turn the view black. No render code needed.
            .fogType(FogType.WATER)
            .useCameraPositionForFogDetection()
            .fallDistanceMultiplier(0.0F)
            .pathfindable()));

    public static final Block INK = ModBlocks.register("ink", p -> new LiquidBlock(INK_FLUID, p), BlockBehaviour.Properties.of()
        .mapColor(MapColor.COLOR_BLACK).replaceable().noCollision().strength(100.0F)
        .pushReaction(PushReaction.POPPED).noLootTable().liquid().noSound());

    public static final Block SHELF_PLANKS = ModBlocks.register("shelf_planks", Block::new, wood());
    public static final Block SHELF_STAIRS = ModBlocks.register("shelf_stairs", p -> new StairBlock(SHELF_PLANKS.defaultBlockState(), p), wood());

    // Giant books, one block per cover colour.
    public static final Block CRIMSON_BOOK = book("crimson", MapColor.CRIMSON_NYLIUM);
    public static final Block NAVY_BOOK = book("navy", MapColor.COLOR_BLUE);
    public static final Block MOSS_BOOK = book("moss", MapColor.COLOR_GREEN);
    public static final Block OCHRE_BOOK = book("ochre", MapColor.TERRACOTTA_YELLOW);
    public static final Block PLUM_BOOK = book("plum", MapColor.TERRACOTTA_PURPLE);
    public static final List<Block> BOOKS = List.of(CRIMSON_BOOK, NAVY_BOOK, MOSS_BOOK, OCHRE_BOOK, PLUM_BOOK);

    public static final Block PAGE_BLOCK = ModBlocks.register("page_block", RotatedPillarBlock::new, paper().strength(0.6F));
    public static final Block PRESSED_PAPER = ModBlocks.register("pressed_paper", Block::new, paper().strength(1.0F));
    public static final Block PAPER_SOIL = ModBlocks.register("paper_soil", Block::new, paper().strength(0.5F));
    public static final Block PAPER_TURF = ModBlocks.register("paper_turf", Block::new, paper().strength(0.5F));

    public static final Block PAPER_LOG = ModBlocks.register("paper_log", RotatedPillarBlock::new, paper().strength(1.5F).sound(BlockSoundSets.CHERRY_WOOD));
    public static final Block PAGE_LEAVES = ModBlocks.register("page_leaves",
        p -> new UntintedParticleLeavesBlock(0.03F, BookwildModule.PAGE_SCRAP, Optional.empty(), p),
        paper().strength(0.2F).randomTicks().sound(BlockSoundSets.CHERRY_LEAVES).noOcclusion()
            .isSuffocating((state, level, pos) -> false).isRedstoneConductor((state, level, pos) -> false)
            .pushReaction(PushReaction.POPPED));
    public static final Block PAPER_SAPLING = ModBlocks.register("paper_sapling", p -> new SaplingBlock(PAPER_TREE, p), plant().randomTicks());

    public static final Block PAGE_GRASS = ModBlocks.register("page_grass", PaperPlantBlock::new, plant().replaceable().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block WAX_BLOOM = ModBlocks.register("wax_bloom", PaperPlantBlock::new, plant().offsetType(BlockBehaviour.OffsetType.XZ));
    // Glows a little, so the fen has points of light over the black water.
    public static final Block INKCAP = ModBlocks.register("inkcap", PaperPlantBlock::new, plant().lightLevel(state -> 6));
    public static final Block QUILL_REED = ModBlocks.register("quill_reed", DoublePlantBlock::new, plant().offsetType(BlockBehaviour.OffsetType.XZ));

    // The colours of the land: trees with ink-black trunks, crimson and golden leaves, and what grows and lies under them.
    public static final Block INK_LOG = ModBlocks.register("ink_log", RotatedPillarBlock::new, paper().mapColor(MapColor.COLOR_BLACK).strength(1.5F).sound(BlockSoundSets.CHERRY_WOOD));
    public static final Block RUBRIC_LEAVES = leaves("rubric_leaves", MapColor.COLOR_RED);
    public static final Block GILT_LEAVES = leaves("gilt_leaves", MapColor.GOLD);
    public static final Block WORN_TURF = ModBlocks.register("worn_turf", Block::new, paper().mapColor(MapColor.COLOR_BROWN).strength(0.5F));
    public static final Block TALL_PAGE_GRASS = ModBlocks.register("tall_page_grass", DoublePlantBlock::new, plant().replaceable().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block RUBRIC_FERN = ModBlocks.register("rubric_fern", PaperPlantBlock::new, plant().replaceable().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block PAGE_LILY = ModBlocks.register("page_lily", PaperPlantBlock::new, plant().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block GILT_BELL = ModBlocks.register("gilt_bell", PaperPlantBlock::new, plant().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block BOOKMARK_RIBBON = ModBlocks.register("bookmark_ribbon", BookmarkRibbonBlock::new, plant().sound(BlockSoundSets.WOOL));
    public static final Block LOOSE_PAGES = ModBlocks.register("loose_pages", LeafLitterBlock::new, plant().replaceable());
    public static final Block RUBRIC_LITTER = ModBlocks.register("rubric_litter", LeafLitterBlock::new, plant().replaceable());
    public static final Block GILT_LITTER = ModBlocks.register("gilt_litter", LeafLitterBlock::new, plant().replaceable());

    public static final Block RUNESILVER_ORE = ModBlocks.register("runesilver_ore", p -> new DropExperienceBlock(UniformInt.of(3, 7), p),
        BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).requiresCorrectToolForDrops().strength(4.0F, 6.0F).sound(BlockSoundSets.WOOD));
    public static final Block RUNESILVER_BLOCK = ModBlocks.register("runesilver_block", Block::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).requiresCorrectToolForDrops().strength(10.0F, 600.0F).sound(BlockSoundSets.METAL));

    /** The upright page you step through. It has no item: it only appears between two bookshelves, or in the wild. */
    public static final Block DOORWAY = ModBlocks.register("doorway", DoorwayBlock::new, BlockBehaviour.Properties.of()
        .mapColor(MapColor.SNOW).noCollision().strength(-1.0F, 3600000.0F).noLootTable().sound(BlockSoundSets.CHERRY_LEAVES)
        .lightLevel(state -> 9).pushReaction(PushReaction.IMMOVEABLE));

    /** Blocks that have an item, in the order of the creative tab. */
    static final List<Block> WITH_ITEMS = Stream.concat(BOOKS.stream(), Stream.of(
        SHELF_PLANKS, SHELF_STAIRS, PAGE_BLOCK, PRESSED_PAPER, PAPER_SOIL, PAPER_TURF, PAPER_LOG, PAGE_LEAVES,
        PAPER_SAPLING, PAGE_GRASS, WAX_BLOOM, INKCAP, QUILL_REED, RUNESILVER_ORE, RUNESILVER_BLOCK)).toList();

    /** Ink, still or flowing. */
    public static final TagKey<Fluid> INK_TAG = TagKey.create(Registries.FLUID, Spellbeasts.id("ink"));

    private BookwildBlocks() {
    }

    /** Does nothing itself: calling it loads this class, and that registers the fields above. */
    static void register() {
    }

    private static Block book(String colour, MapColor mapColor) {
        return ModBlocks.register(colour + "_book", BookBlock::new, BlockBehaviour.Properties.of()
            .mapColor(mapColor).strength(1.0F).sound(BlockSoundSets.CHISELED_BOOKSHELF).ignitedByLava());
    }

    private static Block leaves(String name, MapColor colour) {
        return ModBlocks.register(name, p -> new UntintedParticleLeavesBlock(0.01F, BookwildModule.PAGE_SCRAP, Optional.empty(), p),
            paper().mapColor(colour).strength(0.2F).randomTicks().sound(BlockSoundSets.CHERRY_LEAVES).noOcclusion()
                .isSuffocating((state, level, pos) -> false).isRedstoneConductor((state, level, pos) -> false).pushReaction(PushReaction.POPPED));
    }

    private static BlockBehaviour.Properties wood() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(2.0F, 3.0F).sound(BlockSoundSets.WOOD).ignitedByLava();
    }

    private static BlockBehaviour.Properties paper() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).sound(BlockSoundSets.WOOL).ignitedByLava();
    }

    private static BlockBehaviour.Properties plant() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).noCollision().instabreak().sound(BlockSoundSets.GRASS)
            .ignitedByLava().pushReaction(PushReaction.POPPED);
    }

    private static ResourceKey<Feature> tree(String name) {
        return ResourceKey.create(Registries.FEATURE, Spellbeasts.id(name));
    }
}

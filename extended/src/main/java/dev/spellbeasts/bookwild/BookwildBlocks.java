package dev.spellbeasts.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.util.ModBlocks;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ColorParticleOption;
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

    private static final TreeGrower CRIMSON_TREE = new TreeGrower(
        WeightedList.<ResourceKey<Feature>>builder().add(tree("crimson_tree"), 2).add(tree("crimson_tree_small"), 1).build(), WeightedList.of(), WeightedList.of(), tree("crimson_tree_small"));
    private static final TreeGrower GOLDEN_TREE = new TreeGrower(
        WeightedList.<ResourceKey<Feature>>builder().add(tree("golden_tree_flat"), 1).build(), WeightedList.of(), WeightedList.of(), tree("golden_tree_flat"));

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

    // The land's own trees and plants. They have nothing to do with books.
    public static final Block BLACK_LOG = ModBlocks.register("black_log", RotatedPillarBlock::new, paper().mapColor(MapColor.COLOR_BLACK).strength(1.5F).sound(BlockSoundSets.CHERRY_WOOD));
    /** The wood of the golden trees, bleached by the sun. */
    public static final Block GOLDEN_LOG = ModBlocks.register("golden_log", RotatedPillarBlock::new, paper().mapColor(MapColor.WOOD).strength(1.5F).sound(BlockSoundSets.CHERRY_WOOD));
    /** From the thorn trees: small thorns all over its bark. */
    public static final Block THORNY_GOLDEN_LOG = ModBlocks.register("thorny_golden_log", RotatedPillarBlock::new, paper().mapColor(MapColor.WOOD).strength(1.5F).sound(BlockSoundSets.CHERRY_WOOD));
    public static final Block CRIMSON_LEAVES = leaves("crimson_leaves", MapColor.COLOR_RED, 0xFFB5302B);
    public static final Block GOLDEN_LEAVES = leaves("golden_leaves", MapColor.GOLD, 0xFFE8B068);
    public static final Block CRIMSON_MOSS = ModBlocks.register("crimson_moss", Block::new, paper().mapColor(MapColor.CRIMSON_NYLIUM).strength(0.5F));
    public static final Block TALL_GOLDEN_GRASS = ModBlocks.register("tall_golden_grass", DoublePlantBlock::new, plant().replaceable().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block CRIMSON_GRASS = ModBlocks.register("crimson_grass", PaperPlantBlock::new, plant().replaceable().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block CRIMSON_FERN = ModBlocks.register("crimson_fern", PaperPlantBlock::new, plant().replaceable().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block WHITE_LILY = ModBlocks.register("white_lily", PaperPlantBlock::new, plant().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block GOLDEN_BELL = ModBlocks.register("golden_bell", PaperPlantBlock::new, plant().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block CRIMSON_LITTER = ModBlocks.register("crimson_litter", LeafLitterBlock::new, plant().replaceable());

    public static final Block TALL_CRIMSON_FERN = ModBlocks.register("tall_crimson_fern", DoublePlantBlock::new, plant().replaceable().offsetType(BlockBehaviour.OffsetType.XZ));
    // Glows between the spires, and burns whoever touches it.
    public static final Block EMBER_BLOOM = ModBlocks.register("ember_bloom", p -> new HarmfulPlantBlock(HarmfulPlantBlock.Harm.FIRE, p), plant().lightLevel(state -> 9).offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block BRAMBLE = ModBlocks.register("bramble", BrambleBlock::new, plant().sound(BlockSoundSets.SWEET_BERRY_BUSH));
    public static final Block POISON_CAP = ModBlocks.register("poison_cap", p -> new HarmfulPlantBlock(HarmfulPlantBlock.Harm.POISON, p), plant().lightLevel(state -> 5).offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block RED_LILY_PAD = ModBlocks.register("red_lily_pad", RedLilyPadBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.CRIMSON_NYLIUM).instabreak().sound(BlockSoundSets.LILY_PAD).noOcclusion().pushReaction(PushReaction.POPPED));
    public static final Block CRIMSON_STRANDS = ModBlocks.register("crimson_strands", StrandsBlock::new, plant());
    public static final Block WHITE_STRANDS = ModBlocks.register("white_strands", StrandsBlock::new, plant());
    public static final Block GOLDEN_STRANDS = ModBlocks.register("golden_strands", StrandsBlock::new, plant());
    public static final Block CRIMSON_SAPLING = ModBlocks.register("crimson_sapling", p -> new SaplingBlock(CRIMSON_TREE, p), plant().randomTicks());
    public static final Block GOLDEN_SAPLING = ModBlocks.register("golden_sapling", p -> new SaplingBlock(GOLDEN_TREE, p), plant().randomTicks());

    /** The ice of the white grove. As slippery as the game's own, but it isn't blue and never melts. */
    public static final Block WHITE_ICE = ModBlocks.register("white_ice", Block::new, whiteIce().strength(0.5F).friction(0.98F));
    public static final Block WHITE_ICE_SPIKE = ModBlocks.register("white_ice_spike", SpikeBlock::new, whiteIce().strength(0.3F).noOcclusion().dynamicShape().pushReaction(PushReaction.POPPED));

    /** Only in the walls of the caves, and as hard as obsidian: every piece costs time in the spores. */
    public static final Block RUNESILVER_ORE = ModBlocks.register("runesilver_ore", p -> new DropExperienceBlock(UniformInt.of(3, 7), p),
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().strength(50.0F, 1200.0F).lightLevel(state -> 5).sound(BlockSoundSets.DEEPSLATE));
    public static final Block RUNESILVER_BLOCK = ModBlocks.register("runesilver_block", Block::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).requiresCorrectToolForDrops().strength(10.0F, 600.0F).sound(BlockSoundSets.METAL));

    /** The upright page you step through. It has no item: it only appears between two bookshelves, or in the wild. */
    public static final Block DOORWAY = ModBlocks.register("doorway", DoorwayBlock::new, BlockBehaviour.Properties.of()
        .mapColor(MapColor.SNOW).noCollision().strength(-1.0F, 3600000.0F).noLootTable().sound(BlockSoundSets.CHERRY_LEAVES)
        .lightLevel(state -> 9).pushReaction(PushReaction.IMMOVEABLE));

    /** Blocks that have an item, in the order of the creative tab. */
    static final List<Block> WITH_ITEMS = List.of(
        SHELF_PLANKS, SHELF_STAIRS, PAGE_BLOCK, PRESSED_PAPER, PAPER_SOIL, PAPER_TURF, PAPER_LOG, PAGE_LEAVES,
        PAPER_SAPLING, PAGE_GRASS, WAX_BLOOM, INKCAP, QUILL_REED,
        CRIMSON_MOSS, BLACK_LOG, GOLDEN_LOG, THORNY_GOLDEN_LOG, CRIMSON_LEAVES, GOLDEN_LEAVES, CRIMSON_SAPLING, GOLDEN_SAPLING, CRIMSON_STRANDS, WHITE_STRANDS, GOLDEN_STRANDS,
        TALL_GOLDEN_GRASS, CRIMSON_GRASS, CRIMSON_FERN, TALL_CRIMSON_FERN, WHITE_LILY, GOLDEN_BELL, EMBER_BLOOM, BRAMBLE, POISON_CAP, RED_LILY_PAD, CRIMSON_LITTER, WHITE_ICE, WHITE_ICE_SPIKE,
        CaveBlocks.RED_WAX, CaveBlocks.RED_SPIKE, CaveBlocks.BLACK_SPIKE, CaveBlocks.CRIMSON_VINE,
        RUNESILVER_ORE, RUNESILVER_BLOCK);

    /** Ink, still or flowing. */
    public static final TagKey<Fluid> INK_TAG = TagKey.create(Registries.FLUID, Spellbeasts.id("ink"));

    private BookwildBlocks() {
    }

    /** Does nothing itself: calling it loads this class, and that registers the fields above. */
    static void register() {
    }

    private static Block leaves(String name, MapColor colour, int falling) {
        return ModBlocks.register(name, p -> new UntintedParticleLeavesBlock(0.02F, ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, falling), Optional.empty(), p),
            paper().mapColor(colour).strength(0.2F).randomTicks().sound(BlockSoundSets.CHERRY_LEAVES).noOcclusion()
                .isSuffocating((state, level, pos) -> false).isRedstoneConductor((state, level, pos) -> false).pushReaction(PushReaction.POPPED));
    }

    private static BlockBehaviour.Properties whiteIce() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).sound(BlockSoundSets.GLASS);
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

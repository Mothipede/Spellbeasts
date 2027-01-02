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
            // The client makes this fog black for the oil.
            .fogType(FogType.WATER)
            .useCameraPositionForFogDetection()
            .fallDistanceMultiplier(0.0F)
            .pathfindable()));

    public static final Block INK = ModBlocks.register("ink", p -> new LiquidBlock(INK_FLUID, p), BlockBehaviour.Properties.of()
        .mapColor(MapColor.COLOR_BLACK).replaceable().noCollision().strength(100.0F)
        .pushReaction(PushReaction.POPPED).noLootTable().liquid().noSound());

    public static final Block SHELF_PLANKS = ModBlocks.register("shelf_planks", Block::new, wood());
    public static final Block SHELF_STAIRS = ModBlocks.register("shelf_stairs", p -> new StairBlock(SHELF_PLANKS.defaultBlockState(), p), wood());

    public static final Block PRESSED_PAPER = ModBlocks.register("pressed_paper", Block::new, RuinBlocks.rock());
    public static final Block PAPER_SOIL = ModBlocks.register("paper_soil", Block::new, paper().strength(0.5F).sound(BlockSoundSets.GRAVEL));
    public static final Block PAPER_TURF = ModBlocks.register("paper_turf", WildTurfBlock::new, paper().strength(0.5F).sound(BlockSoundSets.GRASS).randomTicks());

    public static final Block PAPER_LOG = ModBlocks.register("paper_log", RotatedPillarBlock::new, paper().strength(1.5F).sound(BlockSoundSets.WOOD));
    public static final Block PAGE_LEAVES = ModBlocks.register("page_leaves",
        p -> new UntintedParticleLeavesBlock(0.03F, BookwildModule.PAGE_SCRAP, Optional.empty(), p),
        paper().strength(0.2F).randomTicks().sound(BlockSoundSets.CHERRY_LEAVES).noOcclusion()
            .isSuffocating((state, level, pos) -> false).isRedstoneConductor((state, level, pos) -> false)
            .pushReaction(PushReaction.POPPED));
    public static final Block PAPER_SAPLING = ModBlocks.register("paper_sapling", p -> new SaplingBlock(PAPER_TREE, p), plant().randomTicks());

    public static final Block PAGE_GRASS = ModBlocks.register("page_grass", PaperPlantBlock::new, plant().replaceable().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block WAX_BLOOM = ModBlocks.register("wax_bloom", PaperPlantBlock::new, plant().offsetType(BlockBehaviour.OffsetType.XZ));
    /** A mushroom of the red forest that drips magma. It sets whoever touches it on fire. */
    public static final Block FIRECAP = ModBlocks.register("firecap", p -> new HarmfulPlantBlock(HarmfulPlantBlock.Harm.FIRE, p), plant().lightLevel(state -> 9).offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block QUILL_REED = ModBlocks.register("quill_reed", DoublePlantBlock::new, plant().offsetType(BlockBehaviour.OffsetType.XZ));

    // The land's own trees and plants. They have nothing to do with books.
    public static final Block BLACK_LOG = ModBlocks.register("black_log", RotatedPillarBlock::new, paper().mapColor(MapColor.COLOR_BLACK).strength(1.5F).sound(BlockSoundSets.WOOD));
    /** The wood of the golden trees, bleached by the sun. */
    public static final Block BLEACHED_LOG = ModBlocks.register("bleached_log", RotatedPillarBlock::new, paper().mapColor(MapColor.WOOD).strength(1.5F).sound(BlockSoundSets.WOOD));
    /** From the thorn trees: small thorns all over its bark. */
    public static final Block THORNY_BLEACHED_LOG = ModBlocks.register("thorny_bleached_log", RotatedPillarBlock::new, paper().mapColor(MapColor.WOOD).strength(1.5F).sound(BlockSoundSets.WOOD));
    public static final Block CRIMSON_LEAVES = leaves("crimson_leaves", MapColor.COLOR_RED, 0xFFB5302B);
    public static final Block GOLDEN_LEAVES = leaves("golden_leaves", MapColor.GOLD, 0xFFD0A044);
    public static final Block CRIMSON_MOSS = ModBlocks.register("crimson_moss", WildTurfBlock::new, paper().mapColor(MapColor.CRIMSON_NYLIUM).strength(0.5F).sound(BlockSoundSets.MOSS).randomTicks());
    public static final Block TALL_GOLDEN_GRASS = ModBlocks.register("tall_golden_grass", DoublePlantBlock::new, plant().replaceable().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block CRIMSON_GRASS = ModBlocks.register("crimson_grass", PaperPlantBlock::new, plant().replaceable().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block CRIMSON_FERN = ModBlocks.register("crimson_fern", PaperPlantBlock::new, plant().replaceable().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block WHITE_LILY = ModBlocks.register("white_lily", p -> new HarmfulPlantBlock(HarmfulPlantBlock.Harm.FROST, p), plant().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block GOLDEN_BELL = ModBlocks.register("golden_bell", PaperPlantBlock::new, plant().offsetType(BlockBehaviour.OffsetType.XZ));
    // The game's own leaf litter in the colours of our leaves. The client gives them their colours.
    public static final Block CRIMSON_LITTER = ModBlocks.register("crimson_litter", LeafLitterBlock::new, plant().replaceable());
    public static final Block WHITE_LITTER = ModBlocks.register("white_litter", LeafLitterBlock::new, plant().replaceable());
    public static final Block GOLDEN_LITTER = ModBlocks.register("golden_litter", LeafLitterBlock::new, plant().replaceable());

    public static final Block TALL_CRIMSON_FERN = ModBlocks.register("tall_crimson_fern", DoublePlantBlock::new, plant().replaceable().offsetType(BlockBehaviour.OffsetType.XZ));
    // Glows between the spires, and burns whoever touches it.
    public static final Block EMBER_BLOOM = ModBlocks.register("ember_bloom", p -> new HarmfulPlantBlock(HarmfulPlantBlock.Harm.FIRE, p), plant().lightLevel(state -> 9).offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block BRAMBLE = ModBlocks.register("bramble", BrambleBlock::new, plant().sound(BlockSoundSets.SWEET_BERRY_BUSH));
    /** Only in the caves. */
    public static final PoisonCapBlock POISON_CAP = ModBlocks.register("poison_cap", PoisonCapBlock::new, plant().lightLevel(state -> 5).offsetType(BlockBehaviour.OffsetType.XZ));
    /** In the snow of the white grove. */
    public static final Block SNOW_PUFF = ModBlocks.register("snow_puff", SnowPuffBlock::new, plant().sound(BlockSoundSets.SNOW).randomTicks());
    /** In the grass of the golden plains. */
    public static final Block RATTLE_POD = ModBlocks.register("rattle_pod", RattlePodBlock::new, plant().offsetType(BlockBehaviour.OffsetType.XZ));
    public static final Block RED_LILY_PAD = ModBlocks.register("red_lily_pad", RedLilyPadBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.CRIMSON_NYLIUM).instabreak().sound(BlockSoundSets.LILY_PAD).noOcclusion().pushReaction(PushReaction.POPPED));
    public static final Block CRIMSON_STRANDS = ModBlocks.register("crimson_strands", StrandsBlock::new, plant());
    public static final Block WHITE_STRANDS = ModBlocks.register("white_strands", StrandsBlock::new, plant());
    public static final Block GOLDEN_STRANDS = ModBlocks.register("golden_strands", StrandsBlock::new, plant());
    public static final Block CRIMSON_SAPLING = ModBlocks.register("crimson_sapling", p -> new SaplingBlock(CRIMSON_TREE, p), plant().randomTicks());
    public static final Block GOLDEN_SAPLING = ModBlocks.register("golden_sapling", p -> new SaplingBlock(GOLDEN_TREE, p), plant().randomTicks());

    /** The ice of the white grove. As slippery as blue ice, and like that it never melts, not even beside lava. */
    public static final Block WHITE_ICE = ModBlocks.register("white_ice", Block::new, whiteIce().strength(0.5F).friction(0.989F));
    public static final Block WHITE_ICE_SPIKE = ModBlocks.register("white_ice_spike", SpikeBlock::new, whiteIce().strength(0.3F).noOcclusion().dynamicShape().pushReaction(PushReaction.POPPED));

    /** Only in the walls of the caves, and as hard as obsidian: every piece costs time in the spores. */
    public static final Block RUNESILVER_ORE = ModBlocks.register("runesilver_ore", p -> new DropExperienceBlock(UniformInt.of(3, 7), p),
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().strength(50.0F, 1200.0F).lightLevel(state -> 5).sound(BlockSoundSets.DEEPSLATE));
    public static final Block RUNESILVER_BLOCK = ModBlocks.register("runesilver_block", Block::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).requiresCorrectToolForDrops().strength(10.0F, 600.0F).sound(BlockSoundSets.METAL));

    /** Blocks that have an item, in the order of the creative tab. What is made of wood is in {@link WoodSet}. */
    static final List<Block> WITH_ITEMS = List.of(
        PRESSED_PAPER, PAPER_SOIL, PAPER_TURF, PAGE_LEAVES,
        PAPER_SAPLING, PAGE_GRASS, WAX_BLOOM, FIRECAP, QUILL_REED,
        CRIMSON_MOSS, CRIMSON_LEAVES, GOLDEN_LEAVES, CRIMSON_SAPLING, GOLDEN_SAPLING, CRIMSON_STRANDS, WHITE_STRANDS, GOLDEN_STRANDS,
        TALL_GOLDEN_GRASS, CRIMSON_GRASS, CRIMSON_FERN, TALL_CRIMSON_FERN, WHITE_LILY, GOLDEN_BELL, EMBER_BLOOM, BRAMBLE, POISON_CAP, SNOW_PUFF, RATTLE_POD, RED_LILY_PAD, CRIMSON_LITTER, WHITE_LITTER, GOLDEN_LITTER, WHITE_ICE, WHITE_ICE_SPIKE,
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
        return BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).ignitedByLava();
    }

    private static BlockBehaviour.Properties plant() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).noCollision().instabreak().sound(BlockSoundSets.GRASS)
            .ignitedByLava().pushReaction(PushReaction.POPPED);
    }

    private static ResourceKey<Feature> tree(String name) {
        return ResourceKey.create(Registries.FEATURE, Spellbeasts.id(name));
    }
}

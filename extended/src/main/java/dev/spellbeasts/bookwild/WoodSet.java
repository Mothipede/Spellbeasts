package dev.spellbeasts.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.util.ModBlocks;
import dev.spellbeasts.util.ModEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.object.builder.v1.block.type.WoodTypeBuilder;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.entity.vehicle.boat.ChestBoat;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Everything that the game makes out of one of its woods, for one of ours. All of it behaves like the game's own pale oak.
 * {@code art/bookwild/woods.py} makes the pictures and files that belong to it.
 */
public final class WoodSet {
    /** From the crimson trees. Its planks and stairs are older than the rest and keep their names in the files. */
    public static final WoodSet DUSKWOOD = new WoodSet("duskwood", BookwildBlocks.BLACK_LOG, MapColor.COLOR_BROWN, BookwildBlocks.SHELF_PLANKS, BookwildBlocks.SHELF_STAIRS);
    /** From the white trees. */
    public static final WoodSet WHITEWOOD = new WoodSet("whitewood", BookwildBlocks.PAPER_LOG, MapColor.TERRACOTTA_WHITE, null, null);
    /** From the golden trees. */
    public static final WoodSet BLEACHED = new WoodSet("bleached", BookwildBlocks.BLEACHED_LOG, MapColor.WOOD, null, null);
    public static final List<WoodSet> ALL = List.of(DUSKWOOD, WHITEWOOD, BLEACHED);

    public final String name;
    public final Block log;
    public final Block planks;
    public final Block strippedLog;
    public final Block wood;
    public final Block strippedWood;
    public final Block shelf;
    public final Block sign;
    public final Block wallSign;
    public final Block hangingSign;
    public final Block wallHangingSign;
    public final Block door;
    public final Block trapdoor;
    public final EntityType<Boat> boat;
    public final EntityType<ChestBoat> chestBoat;
    /** All whose item is an ordinary one, in the order of the creative tab. */
    private final List<Block> plain = new ArrayList<>();
    private final MapColor colour;
    private Item boatItem;
    private Item chestBoatItem;

    private WoodSet(String name, Block log, MapColor colour, Block oldPlanks, Block oldStairs) {
        this.name = name;
        this.log = log;
        this.colour = colour;
        BlockSetType set = BlockSetType.DEFAULT_WOOD;
        WoodType type = WoodTypeBuilder.copyOf(WoodType.PALE_OAK).build(Spellbeasts.id(name), set);

        plain(log);
        if (log == BookwildBlocks.BLEACHED_LOG) {
            plain(BookwildBlocks.THORNY_BLEACHED_LOG);
        }
        wood = add("wood", RotatedPillarBlock::new, Blocks.PALE_OAK_WOOD);
        strippedLog = plain(register("stripped_" + name + "_log", RotatedPillarBlock::new, Blocks.STRIPPED_PALE_OAK_LOG));
        strippedWood = plain(register("stripped_" + name + "_wood", RotatedPillarBlock::new, Blocks.STRIPPED_PALE_OAK_WOOD));
        planks = oldPlanks != null ? plain(oldPlanks) : add("planks", Block::new, Blocks.PALE_OAK_PLANKS);
        if (oldStairs != null) {
            plain(oldStairs);
        } else {
            add("stairs", p -> new StairBlock(planks.defaultBlockState(), p), Blocks.PALE_OAK_STAIRS);
        }
        add("slab", SlabBlock::new, Blocks.PALE_OAK_SLAB);
        add("fence", FenceBlock::new, Blocks.PALE_OAK_FENCE);
        add("fence_gate", p -> new FenceGateBlock(type, p), Blocks.PALE_OAK_FENCE_GATE);
        door = register(name + "_door", p -> new DoorBlock(set, p), Blocks.PALE_OAK_DOOR);
        trapdoor = add("trapdoor", p -> new TrapDoorBlock(set, p), Blocks.PALE_OAK_TRAPDOOR);
        add("pressure_plate", p -> new PressurePlateBlock(set, p), Blocks.PALE_OAK_PRESSURE_PLATE);
        add("button", p -> new ButtonBlock(set, 30, p), Blocks.PALE_OAK_BUTTON);
        shelf = register(name + "_shelf", ShelfBlock::new, Blocks.PALE_OAK_SHELF);
        sign = register(name + "_sign", p -> new StandingSignBlock(type, p), Blocks.PALE_OAK_SIGN);
        wallSign = register(name + "_wall_sign", p -> new WallSignBlock(type, like(sign, p)), Blocks.PALE_OAK_WALL_SIGN);
        hangingSign = register(name + "_hanging_sign", p -> new CeilingHangingSignBlock(type, p), Blocks.PALE_OAK_HANGING_SIGN);
        wallHangingSign = register(name + "_wall_hanging_sign", p -> new WallHangingSignBlock(type, like(hangingSign, p)), Blocks.PALE_OAK_WALL_HANGING_SIGN);

        Supplier<Item> dropsBoat = () -> boatItem, dropsChestBoat = () -> chestBoatItem;
        boat = ModEntities.register(Spellbeasts.id(name + "_boat"), floating((kind, level) -> new Boat(kind, level, dropsBoat)));
        chestBoat = ModEntities.register(Spellbeasts.id(name + "_chest_boat"), floating((kind, level) -> new ChestBoat(kind, level, dropsChestBoat)));
    }

    private static <T extends Entity> EntityType.Builder<T> floating(EntityType.EntityFactory<T> factory) {
        return EntityType.Builder.of(factory, MobCategory.MISC).noLootTable().sized(1.375F, 0.5625F).eyeHeight(0.5625F).clientTrackingRange(10);
    }

    /** On a wall it drops and is called the same as on the ground. */
    private static BlockBehaviour.Properties like(Block standing, BlockBehaviour.Properties properties) {
        return properties.overrideLootTable(standing.getLootTable()).overrideDescription(standing.getDescriptionId());
    }

    private Block add(String what, Function<BlockBehaviour.Properties, Block> factory, Block model) {
        return plain(register(name + "_" + what, factory, model));
    }

    private Block plain(Block block) {
        plain.add(block);
        return block;
    }

    private Block register(String path, Function<BlockBehaviour.Properties, Block> factory, Block model) {
        return ModBlocks.register(path, factory, BlockBehaviour.Properties.ofFullCopy(model).mapColor(colour));
    }

    /** What has to be told to the game once all blocks are there. */
    static void register() {
        FlammableBlockRegistry fire = FlammableBlockRegistry.getDefaultInstance();
        for (WoodSet set : ALL) {
            BlockEntityTypes.SIGN.addValidBlock(set.sign);
            BlockEntityTypes.SIGN.addValidBlock(set.wallSign);
            BlockEntityTypes.HANGING_SIGN.addValidBlock(set.hangingSign);
            BlockEntityTypes.HANGING_SIGN.addValidBlock(set.wallHangingSign);
            BlockEntityTypes.SHELF.addValidBlock(set.shelf);
            List.of(set.log, set.wood, set.strippedLog, set.strippedWood).forEach(block -> fire.add(block, 5, 5));
            fire.add(set.planks, 5, 20);
            fire.add(set.shelf, 30, 20);
            set.plain.stream().filter(block -> block instanceof SlabBlock || block instanceof StairBlock || block instanceof FenceBlock || block instanceof FenceGateBlock)
                .forEach(block -> fire.add(block, 5, 20));
        }
        fire.add(BookwildBlocks.THORNY_BLEACHED_LOG, 5, 5);
        UseBlockCallback.EVENT.register(WoodSet::strip);
    }

    /** The items, in the order of the creative tab. */
    void registerItems() {
        for (Block block : plain) {
            BookwildItems.register(path(block), p -> new BlockItem(block, p), named().cookingFuel(burns(block)));
        }
        BookwildItems.register(name + "_door", p -> new DoubleHighBlockItem(door, p), named().cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE));
        BookwildItems.register(name + "_shelf", p -> new BlockItem(shelf, p), named().cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_BLOCKS)
            .component(DataComponents.CONTAINER, ItemContainerContents.EMPTY));
        BookwildItems.register(name + "_sign", p -> new StandingAndWallBlockItem(sign, wallSign, Direction.DOWN, p),
            named().cookingFuel(ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE).stacksTo(16).signText());
        BookwildItems.register(name + "_hanging_sign", p -> new HangingSignItem(hangingSign, wallHangingSign, p),
            named().cookingFuel(ContextIntProviders.COOKING_TIME_HANGING_SIGNS).stacksTo(16).signText());
        boatItem = BookwildItems.register(name + "_boat", BoatItem::new, boat(boat));
        chestBoatItem = BookwildItems.register(name + "_chest_boat", BoatItem::new, boat(chestBoat));
    }

    private static Item.Properties named() {
        return new Item.Properties().useBlockDescriptionPrefix();
    }

    private static Item.Properties boat(EntityType<?> type) {
        return new Item.Properties().cookingFuel(ContextIntProviders.COOKING_TIME_BOATS).stacksTo(1).spawns(type).dispensed(DispenseBehaviorIds.BOAT);
    }

    private static ResourceKey<ContextIntProvider> burns(Block block) {
        return block instanceof ButtonBlock ? ContextIntProviders.COOKING_TIME_WOOD_ITEMS_SMALL
            : block instanceof SlabBlock ? ContextIntProviders.COOKING_TIME_WOOD_SLABS : ContextIntProviders.COOKING_TIME_WOOD_BLOCKS;
    }

    static String path(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }

    /** What is left of a log or its bark once an axe has peeled it, or null for any other block. */
    private static BlockState stripped(BlockState state) {
        for (WoodSet set : ALL) {
            Block bare = state.is(set.log) || set == BLEACHED && state.is(BookwildBlocks.THORNY_BLEACHED_LOG) ? set.strippedLog : state.is(set.wood) ? set.strippedWood : null;
            if (bare != null) {
                return bare.defaultBlockState().setValue(RotatedPillarBlock.AXIS, state.getValue(RotatedPillarBlock.AXIS));
            }
        }
        return null;
    }

    /** The game lists what its axes can peel in one file, which every mod would have to replace. So ours are peeled here. */
    private static InteractionResult strip(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        ItemStack axe = player.getItemInHand(hand);
        BlockPos pos = hit.getBlockPos();
        BlockState bare = axe.is(ItemTags.AXES) ? stripped(level.getBlockState(pos)) : null;
        if (bare == null || player.isSpectator() || !player.mayUseItemAt(pos, hit.getDirection(), axe) || !level.mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }
        // As with the game's own logs, a shield in the other hand goes first.
        if (hand == InteractionHand.MAIN_HAND && player.getOffhandItem().has(DataComponents.BLOCKS_ATTACKS) && !player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        level.playSound(player, pos, SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 1, 1);
        if (!level.isClientSide()) {
            level.setBlock(pos, bare, Block.UPDATE_ALL_IMMEDIATE);
            level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, bare));
            axe.hurtAndBreak(1, player, hand.asEquipmentSlot());
        }
        return InteractionResult.SUCCESS;
    }
}

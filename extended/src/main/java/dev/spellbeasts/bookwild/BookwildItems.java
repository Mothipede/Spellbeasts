package dev.spellbeasts.bookwild;

import com.google.common.collect.Iterables;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.runesilver.RunesilverTridentItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.PlaceOnFluidBlockItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** The Bookwild's items: runesilver and its gear, the ink bucket and an item for each block. */
public final class BookwildItems {
    /** Runesilver ingots, for repairs. */
    private static final TagKey<Item> RUNESILVER_REPAIRS = TagKey.create(Registries.ITEM, Spellbeasts.id("runesilver_repairs"));

    /** Runesilver mines all that netherite does, its own ore too. */
    private static final TagKey<Block> INCORRECT_FOR_RUNESILVER = TagKey.create(Registries.BLOCK, Spellbeasts.id("incorrect_for_runesilver_tool"));

    // The metal is exactly as strong as diamond, so weaker than netherite. What makes it the best are its enchantments: see Runesilver.
    private static final ToolMaterial TOOLS = new ToolMaterial(INCORRECT_FOR_RUNESILVER, ToolMaterial.DIAMOND.durability(),
        ToolMaterial.DIAMOND.speed(), ToolMaterial.DIAMOND.attackDamageBonus(), 18, RUNESILVER_REPAIRS);
    private static final ArmorMaterial ARMOUR = new ArmorMaterial(ArmorMaterials.DIAMOND.durability(), ArmorMaterials.DIAMOND.defense(),
        18, SoundEvents.ARMOR_EQUIP_DIAMOND, ArmorMaterials.DIAMOND.toughness(), ArmorMaterials.DIAMOND.knockbackResistance(), RUNESILVER_REPAIRS,
        ResourceKey.create(EquipmentAssets.ROOT_ID, Spellbeasts.id("runesilver")));

    /** A bucket of ink. Vanilla asks for water itself before it lets a bucket boil away, so where it is too hot this acts like one of water. */
    private static final class InkBucket extends BucketItem {
        InkBucket(Item.Properties properties) {
            super(BookwildBlocks.INK_FLUID, properties);
        }

        @Override
        public boolean emptyContents(@Nullable LivingEntity user, Level level, BlockPos pos, @Nullable BlockHitResult hit) {
            return level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, pos)
                ? ((BucketItem) Items.WATER_BUCKET).emptyContents(user, level, pos, hit)
                : super.emptyContents(user, level, pos, hit);
        }
    }

    /** Everything below in the order of the creative tab. Filled while the fields register, so it has to come first. */
    private static final List<Item> TAB = new ArrayList<>();

    static {
        WoodSet.ALL.forEach(WoodSet::registerItems);
        for (Block block : Iterables.concat(BookwildBlocks.WITH_ITEMS, RuinBlocks.WITH_ITEMS)) {
            Function<Item.Properties, Item> factory = block instanceof DoublePlantBlock
                ? p -> new DoubleHighBlockItem(block, p)
                : block == BookwildBlocks.RED_LILY_PAD ? p -> new PlaceOnFluidBlockItem(block, p)
                : p -> new BlockItem(block, p);
            register(BuiltInRegistries.BLOCK.getKey(block).getPath(), factory, new Item.Properties().useBlockDescriptionPrefix());
        }
    }

    public static final Item INK_BUCKET = register("ink_bucket", InkBucket::new,
        new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1).dispensed(DispenseBehaviorIds.FILLED_BUCKET));
    public static final Item RAW_RUNESILVER = register("raw_runesilver", Item::new, new Item.Properties());
    public static final Item RUNESILVER_INGOT = register("runesilver_ingot", Item::new, new Item.Properties());

    /** Turns diamond gear into runesilver at a smithing table. Lies in the dungeons below the ruins of the Bookwild. */
    /** Not one of the game's smithing templates, because those explain themselves. */
    public static final Item RUNESILVER_UPGRADE = register("runesilver_upgrade", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));

    // Same attack numbers as the diamond tools; the material adds the rest.
    public static final Item RUNESILVER_SWORD = register("runesilver_sword", Item::new, new Item.Properties().sword(TOOLS, 3.0F, -2.4F));
    public static final Item RUNESILVER_SPEAR = register("runesilver_spear", Item::new,
        new Item.Properties().spear(TOOLS, 1.05F, 1.075F, 0.5F, 3.0F, 10.0F, 6.5F, 5.1F, 10.0F, 4.6F));
    public static final Item RUNESILVER_AXE = register("runesilver_axe", Item::new, new Item.Properties().axe(TOOLS, 5.0F, -3.0F));
    public static final Item RUNESILVER_PICKAXE = register("runesilver_pickaxe", Item::new, new Item.Properties().pickaxe(TOOLS, 1.0F, -2.8F));
    public static final Item RUNESILVER_SHOVEL = register("runesilver_shovel", Item::new, new Item.Properties().shovel(TOOLS, 1.5F, -3.0F));
    public static final Item RUNESILVER_HOE = register("runesilver_hoe", Item::new, new Item.Properties().hoe(TOOLS, -3.0F, 0.0F));

    // As strong as the game's own, like the rest. Runeroot takes the place of the ingot for what is made of wood.
    public static final Item RUNESILVER_TRIDENT = register("runesilver_trident", RunesilverTridentItem::new, new Item.Properties().rarity(Rarity.RARE).durability(250)
        .attributes(TridentItem.createAttributes()).component(DataComponents.TOOL, TridentItem.createToolProperties()).component(DataComponents.WEAPON, new Weapon(1))
        .enchantable(18).repairable(RUNESILVER_REPAIRS));
    public static final Item RUNESILVER_MACE = register("runesilver_mace", MaceItem::new, new Item.Properties().rarity(Rarity.EPIC).durability(500)
        .attributes(MaceItem.createAttributes()).component(DataComponents.TOOL, MaceItem.createToolProperties()).component(DataComponents.WEAPON, new Weapon(1))
        .enchantable(18).repairable(RUNESILVER_REPAIRS));
    public static final Item RUNEROOT_BOW = register("runeroot_bow", BowItem::new, new Item.Properties().durability(384).enchantable(18).repairable(CaveBlocks.RUNEROOT.asItem()));
    public static final Item RUNEROOT_CROSSBOW = register("runeroot_crossbow", CrossbowItem::new, new Item.Properties().durability(465)
        .component(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY).enchantable(18).repairable(CaveBlocks.RUNEROOT.asItem()));

    /** Blocks as the game's own shield does. It can't carry a banner, because it has its own picture. */
    public static final Item RUNESILVER_SHIELD = register("runesilver_shield", ShieldItem::new, new Item.Properties().durability(336).enchantable(18)
        .repairable(CaveBlocks.RUNEROOT.asItem()).equippableUnswappable(EquipmentSlot.OFFHAND).dispensed(DispenseBehaviorIds.EQUIPMENT)
        .delayedComponent(DataComponents.BLOCKS_ATTACKS, lookup -> new BlocksAttacks(0.25F, 1, List.of(new BlocksAttacks.DamageReduction(90, Optional.empty(), 0, 1)),
            new BlocksAttacks.ItemDamageFunction(3, 1, 1), Optional.of(lookup.getOrThrow(DamageTypeTags.BYPASSES_SHIELD)),
            Optional.of(SoundEvents.SHIELD_BLOCK), Optional.of(SoundEvents.SHIELD_BREAK)))
        .component(DataComponents.BREAK_SOUND, SoundEvents.SHIELD_BREAK));

    public static final Item RUNESILVER_HELMET = armour("helmet", ArmorType.HELMET);
    public static final Item RUNESILVER_CHESTPLATE = armour("chestplate", ArmorType.CHESTPLATE);
    public static final Item RUNESILVER_LEGGINGS = armour("leggings", ArmorType.LEGGINGS);
    public static final Item RUNESILVER_BOOTS = armour("boots", ArmorType.BOOTS);

    private BookwildItems() {
    }

    /** Adds everything to the mod's creative tab. Calling it also loads this class, which registers the items above. */
    static void register() {
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> TAB.forEach(output::accept));
    }

    private static Item armour(String piece, ArmorType type) {
        return register("runesilver_" + piece, Item::new, new Item.Properties().humanoidArmor(ARMOUR, type));
    }

    static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Spellbeasts.id(name));
        Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
        TAB.add(item);
        return item;
    }
}

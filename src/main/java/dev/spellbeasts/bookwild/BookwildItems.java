package dev.spellbeasts.bookwild;

import dev.spellbeasts.Spellbeasts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.block.Block;

/** The Bookwild's items: runesilver and its gear, the page glider, the ink bucket and an item for each block. */
public final class BookwildItems {
    /** Runesilver ingots, for repairs. */
    private static final TagKey<Item> RUNESILVER_REPAIRS = TagKey.create(Registries.ITEM, Spellbeasts.id("runesilver_repairs"));

    // Between diamond (1561, 8, 3, 10) and netherite (2031, 9, 4, 15), but takes enchanting better than both.
    private static final ToolMaterial TOOLS = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1800, 8.5F, 3.5F, 18, RUNESILVER_REPAIRS);

    // Diamond's protection, with toughness and knockback resistance half way to netherite's.
    private static final ArmorMaterial ARMOUR = new ArmorMaterial(35,
        Map.of(ArmorType.HELMET, 3, ArmorType.CHESTPLATE, 8, ArmorType.LEGGINGS, 6, ArmorType.BOOTS, 3, ArmorType.BODY, 14),
        18, SoundEvents.ARMOR_EQUIP_DIAMOND, 2.5F, 0.05F, RUNESILVER_REPAIRS,
        ResourceKey.create(EquipmentAssets.ROOT_ID, Spellbeasts.id("runesilver")));

    /** Everything below in the order of the creative tab. Filled while the fields register, so it has to come first. */
    private static final List<Item> TAB = new ArrayList<>();

    static {
        for (Block block : BookwildBlocks.WITH_ITEMS) {
            Function<Item.Properties, Item> factory = block == BookwildBlocks.QUILL_REED
                ? p -> new DoubleHighBlockItem(block, p)
                : p -> new BlockItem(block, p);
            register(BuiltInRegistries.BLOCK.getKey(block).getPath(), factory, new Item.Properties().useBlockDescriptionPrefix());
        }
    }

    public static final Item INK_BUCKET = register("ink_bucket", p -> new BucketItem(BookwildBlocks.INK_FLUID, p),
        new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1).dispensed(DispenseBehaviorIds.FILLED_BUCKET));
    public static final Item RAW_RUNESILVER = register("raw_runesilver", Item::new, new Item.Properties());
    public static final Item RUNESILVER_INGOT = register("runesilver_ingot", Item::new, new Item.Properties());

    // Same attack numbers as the diamond tools; the material adds the rest.
    public static final Item RUNESILVER_SWORD = register("runesilver_sword", Item::new, new Item.Properties().sword(TOOLS, 3.0F, -2.4F));
    public static final Item RUNESILVER_SPEAR = register("runesilver_spear", Item::new,
        new Item.Properties().spear(TOOLS, 1.1F, 1.1375F, 0.45F, 2.75F, 9.5F, 6.0F, 5.1F, 9.375F, 4.6F));
    public static final Item RUNESILVER_AXE = register("runesilver_axe", Item::new, new Item.Properties().axe(TOOLS, 5.0F, -3.0F));
    public static final Item RUNESILVER_PICKAXE = register("runesilver_pickaxe", Item::new, new Item.Properties().pickaxe(TOOLS, 1.0F, -2.8F));
    public static final Item RUNESILVER_SHOVEL = register("runesilver_shovel", Item::new, new Item.Properties().shovel(TOOLS, 1.5F, -3.0F));
    public static final Item RUNESILVER_HOE = register("runesilver_hoe", Item::new, new Item.Properties().hoe(TOOLS, -3.0F, 0.0F));
    public static final Item RUNESILVER_HELMET = armour("helmet", ArmorType.HELMET);
    public static final Item RUNESILVER_CHESTPLATE = armour("chestplate", ArmorType.CHESTPLATE);
    public static final Item RUNESILVER_LEGGINGS = armour("leggings", ArmorType.LEGGINGS);
    public static final Item RUNESILVER_BOOTS = armour("boots", ArmorType.BOOTS);

    /** Folded from page leaves. The use effect keeps you at full speed while you hold it. */
    public static final Item PAGE_GLIDER = register("page_glider", PageGliderItem::new,
        new Item.Properties().durability(PageGliderItem.SECONDS).component(DataComponents.USE_EFFECTS, new UseEffects(true, true, 1.0F)));

    private BookwildItems() {
    }

    /** Registers the creative tab. Calling it also loads this class, which registers the items above. */
    static void register() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Spellbeasts.id("bookwild"), FabricCreativeModeTab.builder()
            .title(Component.translatable("itemGroup.spellbeasts.bookwild"))
            .icon(() -> BookwildBlocks.CRIMSON_BOOK.asItem().getDefaultInstance())
            .displayItems((parameters, output) -> TAB.forEach(output::accept))
            .build());
    }

    private static Item armour(String piece, ArmorType type) {
        return register("runesilver_" + piece, Item::new, new Item.Properties().humanoidArmor(ARMOUR, type));
    }

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Spellbeasts.id(name));
        Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
        TAB.add(item);
        return item;
    }
}
package dev.spellbeasts.item;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.rune.RuneItems;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.CustomModelData;

/** The shared items and the creative tab. Spawn eggs are made by whoever owns the creature. */
public final class ModItems {
    public static final Item BEAST_ESSENCE = register("beast_essence", Essence::new, new Item.Properties());
    public static final Item BEAST_BOOK = register("beast_book", BeastBook::new, new Item.Properties().stacksTo(1));
    public static final Item CHAINED_BOOK = register("chained_book", ChainedBook::new, new Item.Properties().stacksTo(16));

    /** Modules add their own items to it with {@code CreativeModeTabEvents.modifyOutputEvent}. */
    public static final ResourceKey<CreativeModeTab> TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Spellbeasts.id("spellbeasts"));

    public static <T extends Item> T register(String path, Function<Item.Properties, T> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Spellbeasts.id(path));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
    }

    /**
     * Registers {@code <path>_spawn_egg}. All eggs share one model, tinted by the colour, and one name, so none needs its own
     * files.
     *
     * @param color as {@code 0xRRGGBB}
     */
    public static Item spawnEgg(String path, EntityType<? extends Mob> entity, int color) {
        Item egg = register(path + "_spawn_egg", SpawnEggItem::new, new Item.Properties().spawns(entity)
                .component(DataComponents.CUSTOM_MODEL_DATA, tint(color)));
        // Not in the properties, because the game puts the item's own name and model over those.
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.add(egg.builtInRegistryHolder().key(), (components, context, key) -> components
                .set(DataComponents.ITEM_NAME, Component.translatable("item.spellbeasts.spawn_egg", entity.getDescription()))
                .set(DataComponents.ITEM_MODEL, Spellbeasts.id("spawn_egg")));
        return egg;
    }

    /** What the item models read to colour their grey parts. */
    public static CustomModelData tint(int color) {
        return new CustomModelData(List.of(), List.of(), List.of(), List.of(color));
    }

    public static void register() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB, FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.spellbeasts"))
                .icon(RuneItems.RUNE::getDefaultInstance)
                .displayItems((parameters, output) -> {
                    BeastTypes.inPlay().forEach(type -> output.accept(type.spawnEgg()));
                    if (!SpellbeastsConfig.isExtended()) {
                        return;
                    }
                    output.accept(CHAINED_BOOK);
                    BeastTypes.all().forEach(type -> output.accept(BeastBook.of(new BoundBeast(type, 3))));
                    BeastTypes.all().forEach(type -> output.accept(Essence.of(type, 1)));
                })
                .build());
    }

    private ModItems() {
    }
}

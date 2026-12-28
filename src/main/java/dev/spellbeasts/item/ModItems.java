package dev.spellbeasts.item;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;

/** The shared items and the creative tab. Spawn eggs are made by {@link BeastType}. */
public final class ModItems {
    public static final Item BEAST_ESSENCE = register("beast_essence", Essence::new, new Item.Properties());
    public static final Item BEAST_BOOK = register("beast_book", BeastBook::new, new Item.Properties().stacksTo(1));

    /** Modules add their own items to it with {@code CreativeModeTabEvents.modifyOutputEvent}. */
    public static final ResourceKey<CreativeModeTab> TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Spellbeasts.id("spellbeasts"));

    public static <T extends Item> T register(String path, Function<Item.Properties, T> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Spellbeasts.id(path));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
    }

    public static void register() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB, FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.spellbeasts"))
                .icon(BEAST_BOOK::getDefaultInstance)
                .displayItems((parameters, output) -> {
                    BeastTypes.all().forEach(type -> output.accept(type.spawnEgg()));
                    BeastTypes.all().forEach(type -> output.accept(BeastBook.of(new BoundBeast(type, 3))));
                    BeastTypes.all().forEach(type -> output.accept(Essence.of(type, 1)));
                })
                .build());
    }

    private ModItems() {
    }
}

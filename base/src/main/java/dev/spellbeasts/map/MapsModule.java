package dev.spellbeasts.map;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.util.ModSounds;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** Maps to lairs: the enchanting table that makes them, and the trail they show. */
public final class MapsModule {
    /** Whose lairs a map leads to. */
    static final DataComponentType<BeastGroup> GROUP = component("map_group", BeastGroup.CODEC);
    /** Its level, see {@link MapLevels}. Maps that weren't made at a table have none. */
    static final DataComponentType<Integer> LEVEL = component("map_level", Codec.intRange(0, MapItemSavedData.MAX_SCALE));
    /** The one lair. A map from a chest has none until somebody holds it for the first time. */
    static final DataComponentType<LairTarget> TARGET = component("map_target", LairTarget.CODEC);

    public static final Item LAIR_MAP = ModItems.register("lair_map", LairMapItem::new, new Item.Properties().stacksTo(1).component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));
    public static final MenuType<MapTableMenu> MAP_TABLE = Registry.register(BuiltInRegistries.MENU, Spellbeasts.id("map_table"),
            new MenuType<>(MapTableMenu::new, FeatureFlags.VANILLA_SET));

    static final SoundEvent NEAR_SOUND = ModSounds.register("map.near");
    /** When a map has led to its lair and becomes a normal one. */
    static final SoundEvent FADE_SOUND = ModSounds.register("map.fade");

    private static <T> DataComponentType<T> component(String path, Codec<T> codec) {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Spellbeasts.id(path), DataComponentType.<T>builder().persistent(codec).build());
    }

    public static void register() {
        Registry.register(BuiltInRegistries.TICKET_TYPE, Spellbeasts.id("lair_search"), LairSearch.TICKET);
        Pawprints.register();
        MapTrail.register();
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> {
            for (BeastGroup group : BeastGroup.values()) {
                output.accept(LairMapItem.of(group));
            }
        });
    }

    private MapsModule() {
    }
}

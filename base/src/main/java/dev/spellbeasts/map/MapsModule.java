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
import net.minecraft.util.Unit;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;

/** Maps to lairs: the enchanting table that makes them, and the trail they show. */
public final class MapsModule {
    /** Whose lairs a map leads to. */
    static final DataComponentType<BeastGroup> GROUP = component("map_group", BeastGroup.CODEC);
    /** How far it looks. Maps that weren't made at a table have none and look as far as the best. */
    static final DataComponentType<MapStrength> STRENGTH = component("map_strength", MapStrength.CODEC);
    /** The one lair, from the moment somebody holds the map for the first time. */
    static final DataComponentType<LairTarget> TARGET = component("map_target", LairTarget.CODEC);

    /** On one of the game's own maps with a red cross: it shows a {@link PlaceTrail} to the cross. */
    static final DataComponentType<Unit> LEADS_TO_PLACE = component("leads_to_place", Unit.CODEC);

    public static final Item LAIR_MAP = ModItems.register("lair_map", LairMapItem::new, new Item.Properties().stacksTo(1).component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));
    public static final MenuType<MapTableMenu> MAP_TABLE = Registry.register(BuiltInRegistries.MENU, Spellbeasts.id("map_table"),
            new MenuType<>(MapTableMenu::new, FeatureFlags.VANILLA_SET));

    static final SoundEvent TRAIL_SOUND = ModSounds.register("map.trail");
    static final SoundEvent NEAR_SOUND = ModSounds.register("map.near");
    static final SoundEvent ARRIVE_SOUND = ModSounds.register("map.arrive");

    private static <T> DataComponentType<T> component(String path, Codec<T> codec) {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Spellbeasts.id(path), DataComponentType.<T>builder().persistent(codec).build());
    }

    public static void register() {
        Registry.register(BuiltInRegistries.TICKET_TYPE, Spellbeasts.id("lair_search"), LairSearch.TICKET);
        Pawprints.register();
        TrailRunes.register();
        MapTrail.register();
        PlaceTrail.register();
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> {
            for (BeastGroup group : BeastGroup.values()) {
                output.accept(LairMapItem.of(group));
            }
        });
    }

    private MapsModule() {
    }
}

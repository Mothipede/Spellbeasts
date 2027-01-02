package dev.spellbeasts.client.map;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.map.LairMapItem;
import dev.spellbeasts.map.MapLevels;
import dev.spellbeasts.map.MapTableMenu;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** The screen of the enchanting table that makes maps. */
public final class MapsClientModule {
    public static void register() {
        // The type is needed here, or Java can't tell which menu the screen is for.
        MenuScreens.ScreenConstructor<MapTableMenu, MapTableScreen> screen = MapTableScreen::new;
        Registry.register(BuiltInClientRegistries.MENU_SCREEN, Spellbeasts.id("map_table"), screen);
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            // So that one knows which table a drawn map needs. The game itself only tells with its extra information (F3 + H).
            MapId map = stack.get(DataComponents.MAP_ID);
            MapItemSavedData land = map == null || flag.isAdvanced() ? null : context.mapData(map);
            if (land != null && SpellbeastsConfig.get().beastMaps && LairMapItem.canEnchant(stack)) {
                lines.add(1, MapLevels.name(land.scale).copy().withStyle(ChatFormatting.GRAY));
            }
        });
    }

    private MapsClientModule() {
    }
}

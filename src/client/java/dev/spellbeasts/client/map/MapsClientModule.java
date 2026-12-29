package dev.spellbeasts.client.map;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.map.MapTableMenu;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.Registry;

/** The screen of the enchanting table that makes maps. */
public final class MapsClientModule {
    public static void register() {
        // The type is needed here, or Java can't tell which menu the screen is for.
        MenuScreens.ScreenConstructor<MapTableMenu, MapTableScreen> screen = MapTableScreen::new;
        Registry.register(BuiltInClientRegistries.MENU_SCREEN, Spellbeasts.id("map_table"), screen);
    }

    private MapsClientModule() {
    }
}

package dev.spellbeasts.client;

import net.fabricmc.api.ClientModInitializer;

/** Where the client half of the mod starts. */
public final class SpellbeastsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BeastTooltips.register();
        ClientModules.registerAll();
    }
}

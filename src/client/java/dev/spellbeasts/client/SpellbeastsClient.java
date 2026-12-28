package dev.spellbeasts.client;

import net.fabricmc.api.ClientModInitializer;

public final class SpellbeastsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        dev.spellbeasts.client.bookwild.BookwildClientModule.register();
    }
}
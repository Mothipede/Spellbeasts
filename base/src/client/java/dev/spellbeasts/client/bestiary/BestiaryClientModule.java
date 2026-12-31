package dev.spellbeasts.client.bestiary;

import dev.spellbeasts.bestiary.BestiaryItem;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;

/** Opens the bestiary when its book is used. */
public final class BestiaryClientModule {
    public static void register() {
        UseItemCallback.EVENT.register((player, level, hand) -> {
            // In singleplayer the server calls this too.
            if (level.isClientSide() && !player.isSpectator() && player.getItemInHand(hand).is(BestiaryItem.ITEM)) {
                Minecraft.getInstance().gui.setScreen(new BestiaryScreen(player));
            }
            return InteractionResult.PASS;
        });
    }

    private BestiaryClientModule() {
    }
}
